package com.Nuzhat.assistant.action

import android.content.Context
import org.json.JSONObject

/**
 * Direct-flavor action executor stub. Full implementation arrives in Part 07.
 */
object ActionExecutor {

    fun execute(context: Context, name: String, args: JSONObject): JSONObject {
        return JSONObject().put("error", "Tool '$name' is not available yet on this build.")
    }
}
