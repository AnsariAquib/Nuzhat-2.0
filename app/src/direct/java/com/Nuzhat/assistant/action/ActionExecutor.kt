package com.Nuzhat.assistant.action

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import org.json.JSONObject

/**
 * Direct-flavor executor: full power (screen tools added; Accessibility impl in Part 12).
 * message_contact opens composer and (when accessibility is wired) may auto-tap Send.
 */
object ActionExecutor {

    fun execute(context: Context, name: String, args: JSONObject): JSONObject = try {
        when (name) {
            "open_app" -> openApp(context, args)
            "call_contact" -> callContact(context, args)
            "message_contact" -> messageContact(context, args)
            "read_screen" -> JSONObject().put("error", "accessibility_not_enabled").put("message", "Screen reading is not enabled in this build yet.")
            "tap_text" -> JSONObject().put("error", "accessibility_not_enabled").put("message", "Screen control is not enabled in this build yet.")
            "type_text" -> JSONObject().put("error", "accessibility_not_enabled").put("message", "Screen control is not enabled in this build yet.")
            "scroll_screen" -> JSONObject().put("error", "accessibility_not_enabled").put("message", "Screen control is not enabled in this build yet.")
            "go_back" -> JSONObject().put("error", "accessibility_not_enabled")
            "go_home" -> JSONObject().put("error", "accessibility_not_enabled")
            "build_website" -> JSONObject().put("result", "handled_by_session")
            else -> JSONObject().put("error", "Unknown tool: $name")
        }
    } catch (e: SecurityException) {
        JSONObject().put("error", "permission_denied").put("message", e.message ?: "Permission denied")
    } catch (e: Exception) {
        JSONObject().put("error", "failed").put("message", e.message ?: "Failed")
    }

    private fun openApp(context: Context, args: JSONObject): JSONObject {
        val app = args.optString("app_name", args.optString("name", "")).trim()
        if (app.isEmpty()) return JSONObject().put("error", "missing_app_name")
        val r = kotlinx.coroutines.runBlocking { AppLauncher.launch(context, app) }
        return r.fold(
            onSuccess = { JSONObject().put("result", "opened").put("app", app).put("message", it) },
            onFailure = { JSONObject().put("error", "not_found").put("message", it.message ?: "App not found") }
        )
    }

    private fun callContact(context: Context, args: JSONObject): JSONObject {
        val name = args.optString("name", args.optString("contact", "")).trim()
        if (name.isEmpty()) return JSONObject().put("error", "missing_name")
        return when (val r = ContactResolver.lookup(context, name)) {
            is ContactResult.NoPermission -> JSONObject().put("error", "contacts_permission_missing").put("message", "Contacts permission is not granted.")
            is ContactResult.NotFound -> JSONObject().put("error", "contact_not_found").put("message", "I couldn't find $name in contacts.")
            is ContactResult.Found -> {
                val hasCall = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
                val intent = if (hasCall) CommIntents.callIntent(r.number) else CommIntents.dialIntent(r.number)
                context.startActivity(intent)
                JSONObject().put("result", if (hasCall) "calling" else "dialer_opened_no_permission")
                    .put("contact", r.displayName).put("number", r.number)
            }
        }
    }

    private fun messageContact(context: Context, args: JSONObject): JSONObject {
        val name = args.optString("name", args.optString("contact", "")).trim()
        val message = args.optString("message", args.optString("text", "")).trim()
        val app = args.optString("app", "sms").trim().lowercase()
        if (name.isEmpty()) return JSONObject().put("error", "missing_name")
        if (message.isEmpty()) return JSONObject().put("error", "missing_message")
        return when (val r = ContactResolver.lookup(context, name)) {
            is ContactResult.NoPermission -> JSONObject().put("error", "contacts_permission_missing").put("message", "Contacts permission is not granted.")
            is ContactResult.NotFound -> JSONObject().put("error", "contact_not_found").put("message", "I couldn't find $name in contacts.")
            is ContactResult.Found -> {
                val intent = if (app.contains("whats")) {
                    val digits = CommIntents.digitsOnly(r.number)
                    CommIntents.whatsappIntent(digits, message)
                } else {
                    CommIntents.smsIntent(r.number, message)
                }
                context.startActivity(intent)
                JSONObject().put("result", "composer_opened")
                    .put("contact", r.displayName)
                    .put("app", if (app.contains("whats")) "whatsapp" else "sms")
                    .put("message", "Composer opened. Review and tap Send.")
            }
        }
    }
}
