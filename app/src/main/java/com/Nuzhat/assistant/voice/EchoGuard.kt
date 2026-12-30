package com.Nuzhat.assistant.voice

import android.os.Handler
import android.os.Looper
import android.util.Log
import java.util.concurrent.atomic.AtomicInteger

/**
 * Mutes the mic while the assistant's own audio is playing so the loudspeaker does not
 * feed back into the model (which would make Nuzhat talk to herself).
 *
 * A playback counter handles overlapping chunks; the mic re-opens only after the counter
 * returns to zero AND a short echo tail has elapsed. A watchdog force-unmutes if a stop
 * signal is ever missed.
 */
object EchoGuard {

    private const val TAG = "EchoGuard"
    // Short tail: AEC is attached on the mic, so we only need a small guard to avoid self-hear.
    const val ECHO_TAIL_MS: Long = 250L
    private const val WATCHDOG_MS: Long = 60_000L

    private val handler = Handler(Looper.getMainLooper())
    private val activePlays = AtomicInteger(0)
    @Volatile private var muted: Boolean = false

    private val unmuteRunnable = Runnable {
        if (activePlays.get() == 0) {
            muted = false
        }
    }

    private val watchdogRunnable = Runnable {
        if (muted) {
            Log.w(TAG, "watchdog force-unmuted (missed stop)")
            activePlays.set(0)
            muted = false
        }
    }

    fun notifyPlaybackStarted() {
        val now = activePlays.incrementAndGet()
        muted = true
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

    fun isMicMuted(): Boolean = muted

    /** For tests: report the current playback counter. */
    internal fun activeCount(): Int = activePlays.get()

    fun reset() {
        handler.removeCallbacks(unmuteRunnable)
        handler.removeCallbacks(watchdogRunnable)
        activePlays.set(0)
        muted = false
    }
}
