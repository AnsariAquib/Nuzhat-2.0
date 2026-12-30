package com.Nuzhat.assistant.voice

import android.os.Handler
import android.os.Looper
import android.util.Log
import java.util.concurrent.atomic.AtomicInteger

/**
 * Tracks the "assistant is speaking" window (playback counter + a short echo tail).
 *
 * The mic keeps streaming to the server during this window: AEC/NS/AGC on the capture
 * path stop the speaker feed from reaching the model, so the barge-in VAD inside
 * [VoiceSessionManager] can hear the user over the assistant's own voice.
 * [isAssistantSpeaking] arms that VAD and gates the local amplitude display.
 * A watchdog force-clears the window if a stop signal is ever missed.
 */
object EchoGuard {

    private const val TAG = "EchoGuard"
    // Short tail: AEC is attached on the mic, so we only need a small guard to avoid self-hear.
    const val ECHO_TAIL_MS: Long = 250L
    private const val WATCHDOG_MS: Long = 60_000L

    private val handler = Handler(Looper.getMainLooper())
    private val activePlays = AtomicInteger(0)
    @Volatile private var speaking: Boolean = false

    private val unmuteRunnable = Runnable {
        if (activePlays.get() == 0) {
            speaking = false
        }
    }

    private val watchdogRunnable = Runnable {
        if (speaking) {
            Log.w(TAG, "watchdog force-stopped (missed stop)")
            activePlays.set(0)
            speaking = false
        }
    }

    fun notifyPlaybackStarted() {
        val now = activePlays.incrementAndGet()
        speaking = true
        handler.removeCallbacks(unmuteRunnable)
        handler.removeCallbacks(watchdogRunnable)
        handler.postDelayed(watchdogRunnable, WATCHDOG_MS)
        if (now < 0) { // defensive; should never happen
            activePlays.set(1)
        }
    }

    fun notifyPlaybackStopped() {
        val left = activePlays.decrementAndGet()
        if (left <= 0) {
            activePlays.set(0)
            handler.removeCallbacks(watchdogRunnable)
            handler.removeCallbacks(unmuteRunnable)
            handler.postDelayed(unmuteRunnable, ECHO_TAIL_MS)
        }
    }

    /** True while TTS is playing (plus the short echo tail) — i.e. the barge-in VAD window. */
    fun isAssistantSpeaking(): Boolean = speaking

    /** For tests: report the current playback counter. */
    internal fun activeCount(): Int = activePlays.get()

    fun reset() {
        handler.removeCallbacks(unmuteRunnable)
        handler.removeCallbacks(watchdogRunnable)
        activePlays.set(0)
        speaking = false
    }
}
