package com.Nuzhat.assistant.voice

import android.content.Context
import android.util.Log
import com.Nuzhat.assistant.action.ActionExecutor
import com.Nuzhat.assistant.action.InstalledAppLabelCache
import com.Nuzhat.assistant.data.AssistantBrand
import com.Nuzhat.assistant.data.PersonalityRepository
import com.Nuzhat.assistant.ui.orb.NovaOrbState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicInteger

/**
 * The one long-lived voice conversation. It survives screen changes (the UI only
 * observes its [state]) and reconnects on its own with a recap so the user never has
 * to re-greet Nuzhat after a brief network drop.
 */
object VoiceSessionManager {

    private const val TAG = "VoiceSession"
    private const val MAX_RECONNECTS = 5
    private const val RECONNECT_DELAY_MS = 1200L
    private const val PLAYBACK_SILENCE_END_MS = 300L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectMutex = Mutex()

    private val _state = MutableStateFlow(NovaOrbState.IDLE)
    val state: StateFlow<NovaOrbState> = _state.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _muted = MutableStateFlow(false)
    val muted: StateFlow<Boolean> = _muted.asStateFlow()

    private val _statusText = MutableStateFlow("Tap to talk")
    val statusText: StateFlow<String> = _statusText.asStateFlow()

    private val _isActive = MutableStateFlow(false)
    val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _detectedLanguage = MutableStateFlow(DetectedLanguage.UNKNOWN)
    val detectedLanguage: StateFlow<DetectedLanguage> = _detectedLanguage.asStateFlow()

    private val sessionEpoch = AtomicInteger(0)
    @Volatile private var client: GeminiLiveClient? = null
    @Volatile private var audio: LiveAudioIO? = null
    @Volatile private var micStarted = false
    @Volatile private var appContext: Context? = null

    private var reconnectJob: Job? = null
    private var playbackEndJob: Job? = null
    private var reconnectCount = 0
    // Live model fallback: index into GeminiLiveClient.MODEL_CANDIDATES (sticky once connected).
    private var modelIndex = 0
    @Volatile private var setupDone = false

    private val memory = ConversationMemory()

    fun start(context: Context) {
        if (_isActive.value) return
        val ctx = context.applicationContext
        appContext = ctx
        _isActive.value = true
        _lastError.value = null
        _muted.value = false
        _detectedLanguage.value = DetectedLanguage.UNKNOWN
        reconnectCount = 0
        memory.clear()
        VoiceLatencyTracker.reset()
        EchoGuard.reset()
        stopAudioInternal()
        audio = LiveAudioIO(
            onMicChunk = { chunk -> forwardMic(chunk) },
            onMicAmplitude = { amp -> if (!_muted.value && !EchoGuard.isMicMuted()) _amplitude.value = amp }
        )
        // Prewarm app cache (real impl in Part 07) - fire and forget.
        scope.launch { runCatching { InstalledAppLabelCache.prewarm(ctx) } }
        scope.launch { connectSession(isResuming = false) }
    }

    fun stop() {
        _isActive.value = false
        sessionEpoch.incrementAndGet()
        reconnectJob?.cancel(); reconnectJob = null
        playbackEndJob?.cancel(); playbackEndJob = null
        client?.disconnect(); client = null
        stopAudioInternal()
        EchoGuard.reset()
        memory.clear()
        _state.value = NovaOrbState.IDLE
        _statusText.value = "Tap to talk"
        _amplitude.value = 0f
        _muted.value = false
        micStarted = false
    }

    fun toggleMute() {
        val now = !_muted.value
        _muted.value = now
        _statusText.value = if (now) "Muted" else when (_state.value) {
            NovaOrbState.SPEAKING -> "${nameNow()} is speaking"
            else -> "Listening..."
        }
    }

    /** Reconnect with the current settings (used when personality/language/name changes). */
    fun refreshInstructions(context: Context) {
        if (!_isActive.value) return
        appContext = context.applicationContext
        scope.launch { connectSession(isResuming = true) }
    }

    private suspend fun connectSession(isResuming: Boolean) {
        connectMutex.withLock {
            val ctx = appContext ?: return
            if (!_isActive.value) return
            val epoch = sessionEpoch.incrementAndGet()
            // Tear down previous client.
            client?.disconnect(); client = null
            micStarted = false
            setupDone = false
            _state.value = NovaOrbState.CONNECTING
            _statusText.value = if (isResuming) "Reconnecting..." else "Connecting..."

            val key = com.Nuzhat.assistant.data.ApiKeyStore.getKey(ctx)
            if (key.isNullOrBlank()) {
                _state.value = NovaOrbState.ERROR
                _statusText.value = "Add your Gemini API key in Settings"
                _lastError.value = "no_api_key"
                _isActive.value = false
                return
            }

            val personality = PersonalityRepository.getPersonality(ctx)
            val language = PersonalityRepository.getLanguage(ctx)
            val assistantName = PersonalityRepository.getAssistantName(ctx)
            val voiceName = mapVoiceName(PersonalityRepository.getVoiceName(ctx))
            val recap = if (isResuming) memory.recap() else null
            val prompt = PersonalityPromptBuilder.build(
                personality = personality,
                language = language,
                detectedLanguage = _detectedLanguage.value,
                recap = recap,
                assistantName = assistantName,
            )

            var modelAdvanced = false
            val newClient = GeminiLiveClient(
                key,
                object : GeminiLiveClient.Listener {
                override fun onSetupComplete() {
                    if (epoch != sessionEpoch.get()) return
                    setupDone = true
                    reconnectCount = 0
                    _state.value = NovaOrbState.LISTENING
                    _statusText.value = "Listening..."
                    startMicOnce()
                }

                override fun onAudioChunk(pcm: ByteArray) {
                    if (epoch != sessionEpoch.get()) return
                    onPlaybackChunk(pcm)
                }

                override fun onInputTranscript(text: String) {
                    if (epoch != sessionEpoch.get()) return
                    memory.append(ConversationMemory.Role.USER, text)
                    _detectedLanguage.value = LanguageDetector.detect(text)
                    VoiceLatencyTracker.markUserSpeechEnd()
                }

                override fun onOutputTranscript(text: String) {
                    if (epoch != sessionEpoch.get()) return
                    memory.append(ConversationMemory.Role.ASSISTANT, text)
                }

                override fun onToolCall(id: String, name: String, args: JSONObject) {
                    if (epoch != sessionEpoch.get()) return
                    handleToolCall(epoch, name, id, args)
                }

                override fun onTurnComplete() {
                    if (epoch != sessionEpoch.get()) return
                    endPlaybackTurn()
                }

                override fun onInterrupted() {
                    if (epoch != sessionEpoch.get()) return
                    audio?.flushPlayback()
                    endPlaybackTurn()
                }

                override fun onError(message: String) {
                    if (epoch != sessionEpoch.get()) return
                    if (_isActive.value) scheduleReconnect("error")
                }

                override fun onServerError(message: String) {
                    if (epoch != sessionEpoch.get()) return
                    // Model/setup rejected before we ever connected: try the next candidate.
                    if (!setupDone && !modelAdvanced &&
                        modelIndex < GeminiLiveClient.MODEL_CANDIDATES.lastIndex
                    ) {
                        modelAdvanced = true
                        modelIndex += 1
                        Log.w(TAG, "live model rejected ($message); trying ${GeminiLiveClient.MODEL_CANDIDATES[modelIndex]}")
                        scope.launch { connectSession(isResuming = true) }
                        return
                    }
                    if (_isActive.value) scheduleReconnect("server_error")
                }

                override fun onClosed() {
                    if (epoch != sessionEpoch.get()) return
                    if (_isActive.value) scheduleReconnect("closed")
                }
            },
                GeminiLiveClient.MODEL_CANDIDATES[modelIndex]
            )

            client = newClient
            try {
                newClient.connect(prompt, voiceName)
            } catch (e: Exception) {
                if (epoch == sessionEpoch.get() && _isActive.value) {
                    scheduleReconnect("connect_failed")
                }
            }
        }
    }

    private fun startMicOnce() {
        if (micStarted) return
        micStarted = true
        try { audio?.startMic() } catch (_: Exception) {}
    }

    private fun forwardMic(chunk: ByteArray) {
        if (!_isActive.value) return
        if (_muted.value) return
        if (EchoGuard.isMicMuted()) return
        try { client?.sendAudio(chunk) } catch (_: Exception) {}
    }

    private fun onPlaybackChunk(pcm: ByteArray) {
        if (_state.value != NovaOrbState.SPEAKING) {
            EchoGuard.notifyPlaybackStarted()
            _state.value = NovaOrbState.SPEAKING
            _statusText.value = "${nameNow()} is speaking"
            VoiceLatencyTracker.markFirstAudio()
        }
        val amp = audio?.playChunk(pcm) ?: 0f
        _amplitude.value = amp
        // Re-arm the silence watchdog: end the turn if no more chunks arrive soon.
        playbackEndJob?.cancel()
        playbackEndJob = scope.launch {
            delay(PLAYBACK_SILENCE_END_MS)
            if (sessionEpoch.get() == sessionEpoch.get()) endPlaybackTurn()
        }
    }

    private fun endPlaybackTurn() {
        if (_state.value == NovaOrbState.SPEAKING || _state.value == NovaOrbState.THINKING) {
            playbackEndJob?.cancel(); playbackEndJob = null
            EchoGuard.notifyPlaybackStopped()
            if (_isActive.value) {
                _state.value = NovaOrbState.LISTENING
                _statusText.value = "Listening..."
            }
            _amplitude.value = 0f
        }
    }

    private fun handleToolCall(epoch: Int, name: String, id: String, args: JSONObject) {
        if (name == "build_website") {
            val prompt = args.optString("prompt", args.optString("description", ""))
            scope.launch {
                val ctx = appContext
                val result = if (ctx != null) {
                    runCatching {
                        com.Nuzhat.assistant.forge.ForgeController.start(ctx, prompt)
                        JSONObject().put("result", "forge_started").put("prompt", prompt)
                    }.getOrElse { JSONObject().put("error", it.message ?: "forge_failed") }
                } else JSONObject().put("error", "no_context")
                if (epoch == sessionEpoch.get()) client?.sendToolResponse(id, name, result)
            }
            return
        }
        _state.value = NovaOrbState.THINKING
        _statusText.value = "Working..."
        scope.launch {
            val ctx = appContext
            val result = if (ctx != null) {
                runCatching { ActionExecutor.execute(ctx, name, args) }
                    .getOrElse { JSONObject().put("error", it.message ?: "tool_failed") }
            } else JSONObject().put("error", "no_context")
            if (epoch == sessionEpoch.get()) {
                try { client?.sendToolResponse(id, name, result) } catch (_: Exception) {}
                if (_isActive.value && _state.value == NovaOrbState.THINKING) {
                    _state.value = NovaOrbState.LISTENING
                    _statusText.value = "Listening..."
                }
            }
        }
    }

    private fun scheduleReconnect(reason: String) {
        if (!_isActive.value) return
        if (reconnectJob?.isActive == true) return
        reconnectJob = scope.launch {
            reconnectCount += 1
            VoiceLatencyTracker.bumpReconnect()
            if (reconnectCount > MAX_RECONNECTS) {
                _state.value = NovaOrbState.ERROR
                _statusText.value = "Connection lost - tap Stop and reopen Voice Mode"
                _lastError.value = reason
                _isActive.value = false
                stopAudioInternal()
                return@launch
            }
            _state.value = NovaOrbState.CONNECTING
            _statusText.value = "Reconnecting..."
            delay(RECONNECT_DELAY_MS)
            if (_isActive.value) connectSession(isResuming = true)
        }
    }

    private fun stopAudioInternal() {
        try { audio?.release() } catch (_: Exception) {}
        audio = null
        micStarted = false
    }

    private fun mapVoiceName(uiName: String): String = when (uiName.trim().lowercase()) {
        "aoede" -> "Aoede"
        "kore" -> "Kore"
        "puck" -> "Puck"
        "charon" -> "Charon"
        "fenrir" -> "Fenrir"
        "leda" -> "Leda"
        "orus" -> "Orus"
        "zephyr" -> "Zephyr"
        else -> "Aoede"
    }

    private fun nameNow(): String =
        appContext?.let { NovaName.current(it) } ?: AssistantBrand.NAME
}

/** Small helper to read the current assistant name without a suspend. */
private object NovaName {
    fun current(context: Context): String =
        com.Nuzhat.assistant.data.NovaPreferences
            .getString(context, com.Nuzhat.assistant.data.NovaPreferences.Keys.ASSISTANT_NAME, AssistantBrand.NAME)
            .ifBlank { AssistantBrand.NAME }
}


