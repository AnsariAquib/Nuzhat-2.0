package com.Nuzhat.assistant.voice

import com.Nuzhat.assistant.data.ApiKeyStore
import com.Nuzhat.assistant.data.AssistantBrand
import com.Nuzhat.assistant.data.LanguagePreference
import com.Nuzhat.assistant.data.Personality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ChatTurn(val isUser: Boolean, val text: String)

sealed class ChatReplyResult {
    data class Success(val text: String) : ChatReplyResult()
    data class Error(val message: String) : ChatReplyResult()
}

/**
 * Text chat via Gemini generateContent REST. Reuses a single OkHttp client and a
 * once-per-process resolved model name (no hardcoded model id).
 */
object GeminiTextClient {

    private val JSON = "application/json; charset=utf-8".toMediaType()

    internal val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    @Volatile private var cachedModel: String? = null
    private const val DEFAULT_MODEL = "gemini-3.8-flash"

    private fun apiBase() = "https://generativelanguage.googleapis.com/v1beta"

    /**
     * Fast path: return cached model, else default immediately.
     * Model listing is avoided on the hot path to keep replies snappy.
     */
    suspend fun resolveModel(apiKey: String): String = withContext(Dispatchers.IO) {
        cachedModel?.let { return@withContext it }
        // Try to resolve, but don't fail slow — fall back to a known fast model.
        val name = try {
            val req = Request.Builder()
                .url("${apiBase()}/models?key=$apiKey")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                val root = JSONObject(body)
                val models = root.optJSONArray("models") ?: JSONArray()
                pickModel(models)
            }
        } catch (_: Exception) {
            null
        }
        val chosen = name ?: DEFAULT_MODEL
        cachedModel = chosen
        chosen
    }

    internal fun pickModel(models: JSONArray): String? {
        var firstGen: String? = null
        for (i in 0 until models.length()) {
            val m = models.optJSONObject(i) ?: continue
            val name = m.optString("name", "").removePrefix("models/")
            val methods = m.optJSONArray("supportedGenerationMethods") ?: JSONArray()
            val supports = (0 until methods.length()).any { methods.optString(it) == "generateContent" }
            if (!supports || name.isBlank()) continue
            if (firstGen == null) firstGen = name
            val lower = name.lowercase()
            val isFlash = lower.contains("flash")
            val bad = lower.contains("live") || lower.contains("image") || lower.contains("tts")
            if (isFlash && !bad) return name
        }
        return firstGen
    }

    /** Extracts all suggested model names from a "no longer available" error message. */
    private fun suggestedModels(message: String): List<String> {
        return Regex("""models/([A-Za-z0-9][A-Za-z0-9._-]*)""")
            .findAll(message)
            .map { it.groupValues[1] }
            .distinct()
            .toList()
    }

    private fun generateOnce(
        apiKey: String,
        model: String,
        body: JSONObject,
    ): Pair<ChatReplyResult, String?> {
        // Returns (result, errorMessageIfRetired) — error message lets caller retry on a new model.
        val req = Request.Builder()
            .url("${apiBase()}/models/$model:generateContent?key=$apiKey")
            .post(body.toString().toRequestBody(JSON))
            .build()
        return try {
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val reason = runCatching { JSONObject(raw).optJSONObject("error")?.optString("message") }
                        .getOrNull() ?: "Gemini error (${resp.code})."
                    return Pair(ChatReplyResult.Error(reason.take(160)), reason)
                }
                val root = JSONObject(raw)
                val text = root.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text", "")
                    ?.trim()
                    .orEmpty()
                if (text.isBlank()) {
                    Pair(ChatReplyResult.Error("Gemini returned an empty reply."), null)
                } else {
                    Pair(ChatReplyResult.Success(text), null)
                }
            }
        } catch (_: java.io.IOException) {
            Pair(ChatReplyResult.Error("Couldn't reach Gemini. Check your internet and try again."), null)
        } catch (_: Exception) {
            Pair(ChatReplyResult.Error("Something went wrong while talking to Gemini."), null)
        }
    }

    suspend fun reply(
        apiKey: String,
        systemInstruction: String,
        history: List<ChatTurn>,
    ): ChatReplyResult = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext ChatReplyResult.Error("Add your Gemini API key in Settings.")
        if (history.isEmpty()) return@withContext ChatReplyResult.Error("Nothing to send.")

        // Fast path: use default immediately to avoid an extra model-list round trip.
        var model = cachedModel ?: DEFAULT_MODEL.also { cachedModel = DEFAULT_MODEL }
        val contents = JSONArray()
        for (turn in history) {
            contents.put(JSONObject().apply {
                put("role", if (turn.isUser) "user" else "model")
                put("parts", JSONArray().put(JSONObject().put("text", turn.text)))
            })
        }
        val body = JSONObject().apply {
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
            })
            put("contents", contents)
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.8)
                put("maxOutputTokens", 1024)
            })
        }

        val (first, errMsg) = generateOnce(apiKey, model, body)

        // Auto-recovery: if the model was retired, parse Google's suggested model and retry once.
        if (first is ChatReplyResult.Error && errMsg != null &&
            (errMsg.contains("no longer available", ignoreCase = true) ||
                errMsg.contains("not found", ignoreCase = true) ||
                errMsg.contains("has been retired", ignoreCase = true))
        ) {
            val suggested = suggestedModels(errMsg).firstOrNull { it != model }
            if (suggested != null) {
                model = suggested
                cachedModel = suggested
                val (second, _) = generateOnce(apiKey, model, body)
                return@withContext second
            }
        }
        first
    }
}

object ChatPromptBuilder {
    fun build(
        personality: Personality,
        language: LanguagePreference,
        assistantName: String = AssistantBrand.NAME,
    ): String {
        val name = assistantName.ifBlank { AssistantBrand.NAME }
        return buildString {
            append("You are $name, a helpful personal assistant on the user's phone. ")
            append("This is a typed chat (not voice) - never mention tapping, listening, speaking, or microphones. ")
            append("Keep replies clear and conversational.\n\n")
            append(personality.systemInstruction)
            append("\n\n")
            append(
                when (language) {
                    LanguagePreference.AUTO -> "Language: match the user's language (Hindi/Hinglish/English) turn by turn. Never translate what the user said."
                    LanguagePreference.HINDI -> "Language: always reply in Hindi (Devanagari script)."
                    LanguagePreference.HINGLISH -> "Language: always reply in Hinglish (Hindi in Latin letters)."
                    LanguagePreference.ENGLISH -> "Language: always reply in English."
                }
            )
            append("\n\nSafety: never claim to be human or to have a body. No sexually explicit content. Respect requests to change tone or topic. Vary your phrasing.")
        }
    }
}
