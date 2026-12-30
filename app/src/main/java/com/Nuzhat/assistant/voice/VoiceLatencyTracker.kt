package com.Nuzhat.assistant.voice

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max

/**
 * Lightweight per-turn latency markers (feeds the Debug screen only, never gates audio).
 * All times are System.nanoTime() deltas converted to ms at read time.
 */
object VoiceLatencyTracker {

    data class Turn(
        var speechEndNs: Long = 0L,
        var firstResponseNs: Long = 0L,
        var firstAudioNs: Long = 0L,
        var playbackStartNs: Long = 0L,
    ) {
        fun speechEndToFirstAudioMs(): Long? {
            if (speechEndNs == 0L || firstAudioNs == 0L) return null
            val d = firstAudioNs - speechEndNs
            return if (d < 0) null else d / 1_000_000L
        }
    }

    private val _lastTurn = MutableStateFlow<Turn?>(null)
    val lastTurn: StateFlow<Turn?> = _lastTurn.asStateFlow()

    private val _reconnectCount = MutableStateFlow(0)
    val reconnectCount: StateFlow<Int> = _reconnectCount.asStateFlow()

    @Volatile private var current = Turn()

    fun reset() {
        current = Turn()
        _lastTurn.value = null
        _reconnectCount.value = 0
    }

    fun markUserSpeechEnd() {
        // Start a fresh turn on new user speech.
        current = Turn(speechEndNs = System.nanoTime())
        _lastTurn.value = current.copy()
    }

    fun markFirstAudio() {
        val t = current
        if (t.firstAudioNs == 0L) {
            t.firstAudioNs = System.nanoTime()
            if (t.playbackStartNs == 0L) t.playbackStartNs = t.firstAudioNs
            _lastTurn.value = t.copy()
        }
    }

    fun markPlaybackStart() {
        val t = current
        if (t.playbackStartNs == 0L) {
            t.playbackStartNs = System.nanoTime()
            _lastTurn.value = t.copy()
        }
    }

    fun bumpReconnect() {
        _reconnectCount.value = _reconnectCount.value + 1
    }
}
