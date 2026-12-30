package com.Nuzhat.assistant.voice

import kotlin.math.sqrt

/**
 * Client-side voice-activity detector used for barge-in: decides whether the user
 * has been speaking long enough *over the assistant's TTS* to abort the reply.
 *
 * Pure Kotlin (no Android imports) so the interruption window logic is unit-testable.
 * Thresholds depend on whether an Acoustic Echo Canceler is attached to the mic:
 * with AEC the speaker echo is removed from the capture path, so a lower RMS
 * floor is safe; without it a higher floor prevents self-interruption.
 */
class BargeInVad(
    private val rmsThreshold: Float,
    private val rmsThresholdNoAec: Float,
    private val minSpeechMs: Int,
    private val echoGuardMs: Int,
    private val chunkMs: Int,
) {

    private var speechMs = 0
    private var armedAtMs: Long? = null

    /**
     * Feed one mic chunk. Returns true exactly once, when sustained speech
     * (>= [minSpeechMs] inside the speaking window) has been detected.
     */
    fun onChunk(rms: Float, nowMs: Long, assistantSpeaking: Boolean, hasAec: Boolean): Boolean {
        if (!assistantSpeaking) {
            reset()
            return false
        }
        val armed = armedAtMs
        if (armed == null) {
            armedAtMs = nowMs
            speechMs = 0
            return false
        }
        // Skip the playback echo transient right after TTS starts.
        if (nowMs - armed < echoGuardMs) return false

        val threshold = if (hasAec) rmsThreshold else rmsThresholdNoAec
        speechMs = if (rms >= threshold) speechMs + chunkMs else 0
        if (speechMs >= minSpeechMs) {
            speechMs = 0
            return true
        }
        return false
    }

    fun reset() {
        speechMs = 0
        armedAtMs = null
    }

    /** RMS (0..1) of a 16-bit little-endian PCM16 mono chunk. */
    fun rms(chunk: ByteArray): Float {
        if (chunk.size < 2) return 0f
        var sum = 0.0
        var samples = 0
        var i = 0
        while (i + 1 < chunk.size) {
            val s = ((chunk[i + 1].toInt() shl 8) or (chunk[i].toInt() and 0xFF)).toShort()
            val v = s / 32768.0
            sum += v * v
            samples++
            i += 2
        }
        if (samples == 0) return 0f
        return sqrt(sum / samples).toFloat()
    }

    companion object {
        /** RMS (0..1) a mic chunk must reach to count as voiced speech — with AEC attached. */
        const val RMS_THRESHOLD = 0.06f
        /** Higher floor on devices without AEC so the TTS echo can't self-trigger. */
        const val RMS_THRESHOLD_NO_AEC = 0.12f
        /** ~180ms of sustained speech (inside the 150-250ms window) aborts playback. */
        const val MIN_SPEECH_MS = 180
        /** Ignore the first 300ms after playback starts — that is the echo transient. */
        const val ECHO_GUARD_MS = 300
        /** Duration of one mic chunk (1024 bytes @16kHz/16bit mono) — integration step. */
        const val CHUNK_MS = 32

        fun default(): BargeInVad =
            BargeInVad(RMS_THRESHOLD, RMS_THRESHOLD_NO_AEC, MIN_SPEECH_MS, ECHO_GUARD_MS, CHUNK_MS)
    }
}
