package com.Nuzhat.assistant.voice

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Direct-build tool declarations: includes screen control and social-agent tools.
 * Every param is STRING (Gemini Live rule).
 */
object NuzhatToolCatalog {

    fun declarations(): JSONArray = JSONArray().apply {
        put(fn("open_app", "Open an installed app by name.", mapOf("app_name" to "App name to open"), listOf("app_name")))
        put(fn("call_contact", "Call a contact by name or phone number.", mapOf("name" to "Contact name or phone number"), listOf("name")))
        put(fn("message_contact", "Message a contact (SMS or WhatsApp).", mapOf(
            "name" to "Contact name or phone number",
            "message" to "Message text",
            "app" to "sms or whatsapp (optional)"
        ), listOf("name", "message")))
        put(fn("read_screen", "Read what is currently on screen (requires Accessibility).", emptyMap(), emptyList()))
        put(fn("tap_text", "Tap an on-screen element by its visible text.", mapOf("text" to "Visible text to tap"), listOf("text")))
        put(fn("type_text", "Type text into the focused field.", mapOf("text" to "Text to type"), listOf("text")))
        put(fn("scroll_screen", "Scroll the screen.", mapOf("direction" to "up or down"), listOf("direction")))
        put(fn("go_back", "Press back.", emptyMap(), emptyList()))
        put(fn("go_home", "Go to home screen.", emptyMap(), emptyList()))
        put(fn("build_website", "Build a website the user described. Opens the live Website Forge.", mapOf(
            "prompt" to "What website to build, in the user's words"
        ), listOf("prompt")))
    }

    private fun fn(name: String, description: String, props: Map<String, String>, required: List<String>): JSONObject {
        val properties = JSONObject()
        for ((k, v) in props) {
            properties.put(k, JSONObject().put("type", "STRING").put("description", v))
        }
        return JSONObject().apply {
            put("name", name)
            put("description", description)
            put("parameters", JSONObject().apply {
                put("type", "OBJECT")
                put("properties", properties)
                put("required", JSONArray(required))
            })
        }
    }
}
