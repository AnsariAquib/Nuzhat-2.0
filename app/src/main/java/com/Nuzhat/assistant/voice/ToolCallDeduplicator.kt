package com.Nuzhat.assistant.voice

import android.os.Handler
import android.os.Looper
import java.util.Collections
import java.util.LinkedHashSet

/**
 * Drops duplicate tool-call ids. Gemini Live may redeliver a tool call; taps/typing
 * are NOT idempotent so a duplicate must never execute twice.
 *
 * Bounded so it cannot grow forever over a long session.
 */
class ToolCallDeduplicator(private val maxSize: Int = 256) {

    private val seen: MutableSet<String> =
        Collections.synchronizedSet(object : LinkedHashSet<String>() {
            override fun add(element: String): Boolean {
                val added = super.add(element)
                if (size > maxSize) {
                    val it = iterator()
                    if (it.hasNext()) {
                        it.next()
                        it.remove()
                    }
                }
                return added
            }
        })

    /** @return true if this id was not seen before (and is now recorded). */
    fun markSeen(id: String): Boolean {
        if (id.isBlank()) return true // no id to dedupe on
        return seen.add(id)
    }

    fun clear() = seen.clear()

    fun size(): Int = seen.size
}
