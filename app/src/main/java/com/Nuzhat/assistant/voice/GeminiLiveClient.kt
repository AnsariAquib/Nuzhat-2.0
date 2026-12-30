package com.Nuzhat.assistant.voice

import android.util.Base64
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Real-time, full-duplex Gemini Live (BidiGenerateContent) client over WebSocket.
 *
 * - Audio up: 16 kHz mono PCM16 base64 chunks.
 * - Audio down: 24 kHz mono PCM16 chunks.
 * - Tool calls are surfaced to the listener and replies are sent back by [sendToolResponse].
 *
 * The API key is passed in the query string; it is never logged.
 */
class GeminiLiveClient(
    private val apiKey: String,
    private val listener: Listener,
    private val model: String = MODEL,
) {

    companion object {
        /**
         * Ordered candidates, fastest first. gemini-4-live has ~3x faster time-to-first-audio
         * than the older previews and works on both Free and Paid tier keys; the others are
         * fallbacks for keys/accounts where the first is unavailable.
         */
        val MODEL_CANDIDATES: List<String> = listOf(
            "models/gemini-4-live",
            "models/gemini-live-1",
            "models/gemini-3.8-live",
            "models/gemini-2.5-flash-native-audio-preview-12-2025",
        )

        /** Keep the Live model name in ONE place (primary). */
        const val MODEL: String = "models/gemini-4-live"

        private const val WS_BASE =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"

        private fun wsUrl(key: String): String = "$WS_BASE?key=$key"
    }

    interface Listener {
        fun onSetupComplete()
        fun onAudioChunk(pcm: ByteArray)
        fun onInputTranscript(text: String)
        fun onOutputTranscript(text: String)
        fun onToolCall(id: String, name: String, args: JSONObject)
        fun onTurnComplete()
        fun onInterrupted()
        fun onError(message: String)
        /** Server rejected the session (bad model/key/setup) — distinct from transport failures. */
        fun onServerError(message: String) { onError(message) }
        fun onClosed()
    }

    private val http: OkHttpClient = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS) // long-lived WS
        .connectTimeout(20, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    @Volatile private var webSocket: WebSocket? = null
    @Volatile private var setupComplete = false
    /** Barge-in: set when the local turn is aborted — model audio is dropped until the server acks. */
    @Volatile private var turnAborted = false
    @Volatile private var turnAbortedAt = 0L
    /** Abort window: if the server never acks, resume audio on the next reply anyway. */
    private val TURN_ABORT_TIMEOUT_MS = 1_500L
    private val dedup = ToolCallDeduplicator()

    val isConnected: Boolean get() = webSocket != null

    fun connect(systemInstruction: String, voiceName: String = "Aoede") {
        dedup.clear()
        setupComplete = false
        turnAborted = false
        val request = Request.Builder().url(wsUrl(apiKey)).build()
        webSocket = http.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                sendSetup(webSocket, systemInstruction, voiceName)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleMessage(text)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                // Server sometimes sends JSON as a binary frame.
                handleMessage(bytes.utf8())
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, reason)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                this@GeminiLiveClient.webSocket = null
                if (code == 1000) {
                    listener.onClosed()
                } else if (!setupComplete) {
                    listener.onServerError("closed:$code ${reason.orEmpty()}".trim())
                } else {
                    listener.onError("closed:$code")
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                this@GeminiLiveClient.webSocket = null
                val msg = (t.message ?: "connection failed").take(200)
                if (response != null && !setupComplete) {
                    // Rejected during handshake/setup (e.g. model not allowed for this key).
                    val body = try { response.peekBody(2000).string() } catch (_: Exception) { "" }
                    listener.onServerError("$msg ${response.code} $body".trim().take(300))
                } else {
                    listener.onError(msg)
                }
            }
        })
    }

    private fun sendSetup(ws: WebSocket, systemInstruction: String, voiceName: String) {
        val setup = JSONObject().apply {
            put("model", model)
            put("generationConfig", JSONObject().apply {
                put("responseModalities", JSONArray().put("AUDIO"))
                put("speechConfig", JSONObject().apply {
                    put("voiceConfig", JSONObject().apply {
                        put("prebuiltVoiceConfig", JSONObject().apply {
                            put("voiceName", voiceName)
                        })
                    })
                })
            })
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
            })
            // Transcripts for both sides.
            put("inputAudioTranscription", JSONObject())
            put("outputAudioTranscription", JSONObject())
            // Tools (flavor-specific catalog). No AAD override: server default is best.
            put("tools", JSONArray().put(JSONObject().apply {
                put("functionDeclarations", NuzhatToolCatalog.declarations())
            }))
        }
        val root = JSONObject().put("setup", setup)
        ws.send(root.toString())
    }

    /** Send a 16 kHz PCM16 mic chunk. */
    fun sendAudio(pcmBytes: ByteArray) {
        val ws = webSocket ?: return
        if (pcmBytes.isEmpty()) return
        val b64 = Base64.encodeToString(pcmBytes, Base64.NO_WRAP)
        val msg = JSONObject().apply {
            put("realtimeInput", JSONObject().apply {
                put("audio", JSONObject().apply {
                    put("mimeType", "audio/pcm;rate=16000")
                    put("data", b64)
                })
            })
        }
        try { ws.send(msg.toString()) } catch (_: Exception) {}
    }

    /** Send the result of a tool call back to the model. */
    fun sendToolResponse(id: String, name: String, resultJson: JSONObject) {
        val ws = webSocket ?: return
        val msg = JSONObject().apply {
            put("toolResponse", JSONObject().apply {
                put("functionResponses", JSONArray().put(JSONObject().apply {
                    put("id", id)
                    put("name", name)
                    put("response", resultJson)
                }))
            })
        }
        try { ws.send(msg.toString()) } catch (_: Exception) {}
    }

    /**
     * Barge-in / interruption: abort the current model turn. From here on, incoming
     * TTS frames are dropped locally until the server confirms with `interrupted`
     * or `turnComplete`. Mic audio keeps streaming — that is what makes the server
     * stop generating (the Live API's own barge-in signal).
     */
    fun interrupt() {
        turnAborted = true
        turnAbortedAt = System.currentTimeMillis()
    }

    fun disconnect() {
        val ws = webSocket
        webSocket = null
        try { ws?.close(1000, "done") } catch (_: Exception) { try { ws?.cancel() } catch (_: Exception) {} }
    }

    // ---------------- message parsing ----------------

    private fun handleMessage(text: String) {
        val root = try { JSONObject(text) } catch (_: Exception) { return }

        // Server-side error frame (bad model, bad key, invalid setup...).
        val err = root.optJSONObject("error")
        if (err != null) {
            val msg = err.optString("message", "").ifBlank { err.toString() }
            listener.onError(msg.take(300))
            return
        }

        // Setup complete.
        if (root.has("setupComplete")) {
            setupComplete = true
            listener.onSetupComplete()
            // don't return: (unlikely) other fields could co-exist
        }

        // Tool calls.
        val toolCall = root.optJSONObject("toolCall")
        if (toolCall != null) {
            val calls = toolCall.optJSONArray("functionCalls") ?: JSONArray()
            for (i in 0 until calls.length()) {
                val fc = calls.optJSONObject(i) ?: continue
                val id = fc.optString("id", "")
                val name = fc.optString("name", "")
                val args = fc.optJSONObject("args") ?: JSONObject()
                if (name.isBlank()) continue
                if (!dedup.markSeen(id)) continue // duplicate delivery
                try {
                    listener.onToolCall(id, name, args)
                } catch (_: Exception) {
                    // Never let a tool crash kill the socket.
                }
            }
        }

        val sc = root.optJSONObject("serverContent") ?: return

        // Auto-recover: a missed ack must never swallow the next reply's audio.
        if (turnAborted && System.currentTimeMillis() - turnAbortedAt > TURN_ABORT_TIMEOUT_MS) {
            turnAborted = false
        }

        // Model turn (audio + maybe text parts).
        val modelTurn = sc.optJSONObject("modelTurn")
        if (modelTurn != null && !turnAborted) {
            val parts = modelTurn.optJSONArray("parts") ?: JSONArray()
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                val inline = part.optJSONObject("inlineData")
                if (inline != null) {
                    val mime = inline.optString("mimeType", "")
                    if (mime.startsWith("audio/pcm")) {
                        val data = inline.optString("data", "")
                        if (data.isNotEmpty()) {
                            val pcm = try { Base64.decode(data, Base64.DEFAULT) } catch (_: Exception) { null }
                            if (pcm != null && pcm.isNotEmpty()) listener.onAudioChunk(pcm)
                        }
                    }
                }
                // (text parts in modelTurn are rare for AUDIO modality; transcripts come below)
            }
        }

        // Transcripts.
        val inputTr = sc.optJSONObject("inputTranscription")
        val inText = inputTr?.optString("text", null)
        if (!inText.isNullOrBlank()) listener.onInputTranscript(inText)

        val outTr = sc.optJSONObject("outputTranscription")
        val outText = outTr?.optString("text", null)
        if (!outText.isNullOrBlank()) listener.onOutputTranscript(outText)

        // Control flags.
        if (sc.optBoolean("interrupted", false)) {
            turnAborted = false // server acked the barge-in
            listener.onInterrupted()
        }
        if (sc.optBoolean("turnComplete", false)) {
            turnAborted = false
            listener.onTurnComplete()
        }

        // sessionResumptionUpdate / goAway are intentionally ignored.
    }
}
