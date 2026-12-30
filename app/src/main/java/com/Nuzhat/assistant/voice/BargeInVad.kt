package com.Nuzhat.assistant.voice

import kotlin.math.sqrt

/**
 * Client-side voice-activity detector used for barge-in: decides whether the user
 * has been speaking long enough *over the assistant's TTS* to abort the reply.
 *
 * Echo robustness: while the assistant talks, the mic hears that TTS through the
 * speaker (AGC even boosts the residual), so a fixed RMS threshold self-triggers.
 * The detector therefore tracks the *echo floor* — an EMA of mic RMS over the
 * speaking window — and only counts audio above [gate] = max(absThreshold,
 * floor * ECHO_MULT). Steady echo sits at the floor and is ignored; real user
 * speech jumps well above it. The first [echoGuardMs] of playback measure the
 * echo (fast EMA) while the VAD stays disarmed.
 *
 * [gate] also gates the mic uplink during playback (see VoiceSessionManager) so
 * the server never hears its own voice as "user speech" and interrupts itself.
 *
 * Pure Kotlin (no Android imports) so the interruption window logic is unit-testable.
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
    /** EMA of mic RMS while the assistant talks — the echo/noise level to beat. */
    private var echoFloor = 0f

    /** Feed one mic chunk. Returns true exactly once, when sustained speech
     *  (>= [minSpeechMs] above the echo gate) has been detected. */
    fun onChunk(rms: Float, nowMs: Long, assistantSpeaking: Boolean, hasAec: Boolean): Boolean {
        if (!assistantSpeaking) {
            reset()
            return false
        }
        val armed = armedAtMs
        if (armed == null) {
            armedAtMs = nowMs
            speechMs = 0
            echoFloor = updateFloor(rms, fast = true)
            return false
        }
        val inGuard = nowMs - armed < echoGuardMs
        echoFloor = updateFloor(rms, fast = inGuard)
        if (inGuard) return false // playback echo transient — not user speech yet

        speechMs = if (rms >= gate(hasAec)) speechMs + chunkMs else 0
        if (speechMs >= minSpeechMs) {
            speechMs = 0
            return true
        }
        return false
    }

    /**
     * Level a mic chunk must reach to count as user speech over the TTS echo.
     * Shared by the VAD and the uplink gate so both always agree: every chunk
     * that counts toward barge-in was also sent to the server, which therefore
     * receives the same evidence and aborts its own turn too.
     */
    fun gate(hasAec: Boolean): Float {
        val abs = if (hasAec) rmsThreshold else rmsThresholdNoAec
        return maxOf(abs, echoFloor * ECHO_MULT)
    }

    /** True during the playback echo transient right after TTS starts. */
    fun inEchoGuard(nowMs: Long): Boolean =
        armedAtMs?.let { nowMs - it < echoGuardMs } ?: false

    /** Fast EMA while measuring the echo (guard), slow EMA afterwards so a
     *  brief loud user utterance doesn't inflate the floor for the whole turn. */
    private fun updateFloor(rms: Float, fast: Boolean): Float {
        val alpha = if (fast) GUARD_ALPHA else SUSTAINED_ALPHA
        return echoFloor + (rms - echoFloor) * alpha
    }

    fun reset() {
        speechMs = 0
        armedAtMs = null
        echoFloor = 0f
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
        /** RMS (0..1) a chunk must reach to count as voiced speech — floor when echo is tiny. */
        const val RMS_THRESHOLD = 0.08f
        /** Higher floor on devices without AEC so the TTS echo can't self-trigger. */
        const val RMS_THRESHOLD_NO_AEC = 0.14f
        /** ~180ms of sustained speech (inside the 150-250ms window) aborts playback. */
        const val MIN_SPEECH_MS = 180
        /** Ignore the first 300ms after playback starts — that is the echo transient. */
        const val ECHO_GUARD_MS = 300
        /** Duration of one mic chunk (1024 bytes @16kHz/16bit mono) — integration step. */
        const val CHUNK_MS = 32
        /** User speech must exceed the tracked echo floor by this factor. */
        const val ECHO_MULT = 1.5f
        private const val GUARD_ALPHA = 0.25f
        private const val SUSTAINED_ALPHA = 0.03f

        fun default(): BargeInVad =
            BargeInVad(RMS_THRESHOLD, RMS_THRESHOLD_NO_AEC, MIN_SPEECH_MS, ECHO_GUARD_MS, CHUNK_MS)
    }
}
