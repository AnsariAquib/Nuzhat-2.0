package com.Nuzhat.assistant.voice

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import kotlin.math.sqrt

/**
 * Mic capture (16 kHz mono PCM16) and speaker playback (24 kHz mono PCM16).
 * Captured audio is forwarded as raw PCM bytes; playback accepts raw PCM bytes from
 * Gemini Live. No files, no MediaCodec - just the two low-latency Audio* primitives.
 */
class LiveAudioIO(
    private val onMicChunk: (ByteArray) -> Unit,
    private val onMicAmplitude: (Float) -> Unit,
) {

    companion object {
        const val MIC_SAMPLE_RATE = 16_000
        const val SPEAKER_SAMPLE_RATE = 24_000
        private const val CHANNEL_IN = AudioFormat.CHANNEL_IN_MONO
        private const val CHANNEL_OUT = AudioFormat.CHANNEL_OUT_MONO
        private const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
        private const val CHUNK_BYTES = 2048
    }

    @Volatile private var running = false
    private var recordThread: Thread? = null
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null

    private var aec: AcousticEchoCanceler? = null
    private var ns: NoiseSuppressor? = null
    private var agc: AutomaticGainControl? = null

    @Volatile private var volume: Float = 1.0f

    fun setVolume(value: Float) {
        volume = value.coerceIn(0f, 1f)
        try { audioTrack?.setVolume(volume) } catch (_: Exception) {}
    }

    @SuppressLint("MissingPermission")
    fun startMic() {
        if (running) return
        val minBuf = AudioRecord.getMinBufferSize(MIC_SAMPLE_RATE, CHANNEL_IN, ENCODING)
        val bufferSize = maxOf(minBuf, 4096)
        val rec = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                MIC_SAMPLE_RATE,
                CHANNEL_IN,
                ENCODING,
                bufferSize
            )
        } catch (_: Exception) {
            return
        }
        if (rec.state != AudioRecord.STATE_INITIALIZED) {
            rec.release()
            return
        }
        attachEffects(rec.audioSessionId)
        audioRecord = rec
        running = true
        try { rec.startRecording() } catch (_: Exception) { running = false; rec.release(); return }
        recordThread = Thread({
            val buf = ByteArray(CHUNK_BYTES)
            while (running) {
                val n = try { rec.read(buf, 0, buf.size) } catch (_: Exception) { -1 }
                if (n > 0) {
                    val chunk = buf.copyOf(n)
                    onMicChunk(chunk)
                    onMicAmplitude(rms(chunk))
                }
            }
        }, "nuzhat-mic").also { it.isDaemon = true; it.start() }
    }

    private fun attachEffects(sessionId: Int) {
        try { if (AcousticEchoCanceler.isAvailable()) { aec = AcousticEchoCanceler.create(sessionId)?.also { it.enabled = true } } } catch (_: Exception) {}
        try { if (NoiseSuppressor.isAvailable()) { ns = NoiseSuppressor.create(sessionId)?.also { it.enabled = true } } } catch (_: Exception) {}
        try { if (AutomaticGainControl.isAvailable()) { agc = AutomaticGainControl.create(sessionId)?.also { it.enabled = true } } } catch (_: Exception) {}
    }

    /** Lazily create the speaker track on the first chunk (keeps latency low but avoids idle allocation). */
    private fun ensureTrack(): AudioTrack? {
        audioTrack?.let { return it }
        val minBuf = AudioTrack.getMinBufferSize(SPEAKER_SAMPLE_RATE, CHANNEL_OUT, ENCODING)
        val bufferSize = maxOf(minBuf * 4, CHUNK_BYTES * 4)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val format = AudioFormat.Builder()
            .setSampleRate(SPEAKER_SAMPLE_RATE)
            .setEncoding(ENCODING)
            .setChannelMask(CHANNEL_OUT)
            .build()
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Exception) {
            return null
        }
        try { track.setVolume(volume) } catch (_: Exception) {}
        try { track.play() } catch (_: Exception) { track.release(); return null }
        audioTrack = track
        return track
    }

    /** Play a PCM16 chunk and return its RMS amplitude (0..1). */
    fun playChunk(bytes: ByteArray): Float {
        val track = ensureTrack() ?: return 0f
        try { track.write(bytes, 0, bytes.size) } catch (_: Exception) {}
        return rms(bytes)
    }

    /** Barge-in: drop queued audio so the user can interrupt. */
    fun flushPlayback() {
        val track = audioTrack ?: return
        try {
            track.pause()
            track.flush()
            track.play()
        } catch (_: Exception) {}
    }

    fun stopMic() {
        running = false
        try { audioRecord?.stop() } catch (_: Exception) {}
        try { recordThread?.join(500) } catch (_: Exception) {}
        recordThread = null
        try { audioRecord?.release() } catch (_: Exception) {}
        audioRecord = null
        releaseEffects()
    }

    private fun releaseEffects() {
        try { aec?.release() } catch (_: Exception) {}; aec = null
        try { ns?.release() } catch (_: Exception) {}; ns = null
        try { agc?.release() } catch (_: Exception) {}; agc = null
    }

    fun release() {
        stopMic()
        val track = audioTrack ?: return
        audioTrack = null
        try { track.pause() } catch (_: Exception) {}
        try { track.flush() } catch (_: Exception) {}
        try { track.release() } catch (_: Exception) {}
    }

    /** Little-endian PCM16 RMS, normalised to 0..1. */
    fun rms(pcm: ByteArray): Float {
        if (pcm.size < 2) return 0f
        var sum = 0.0
        var count = 0
        var i = 0
        while (i + 1 < pcm.size) {
            val lo = pcm[i].toInt() and 0xff
            val hi = pcm[i + 1].toInt()
            val sample = (hi shl 8) or lo
            val s = if (sample >= 32768) sample - 65536 else sample
            sum += (s * s).toDouble()
            count++
            i += 2
        }
        if (count == 0) return 0f
        val v = sqrt(sum / count) / 32768.0
        return v.toFloat().coerceIn(0f, 1f)
    }
}
