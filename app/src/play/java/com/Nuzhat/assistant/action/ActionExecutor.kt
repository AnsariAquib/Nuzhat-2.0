package com.Nuzhat.assistant.action

import android.content.Context
import org.json.JSONObject

/**
 * Play-flavor action executor. Only safe actions that do not control the screen.
 * Real implementations land in Part 07; this stub keeps earlier parts compiling.
 */
object ActionExecutor {

    fun execute(context: Context, name: String, args: JSONObject): JSONObject {
        return JSONObject().put("error", "Tool '$name' is not available yet on this build.")
    }
}
