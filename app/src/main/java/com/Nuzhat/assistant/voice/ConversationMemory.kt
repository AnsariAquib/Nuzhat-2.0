package com.Nuzhat.assistant.voice

/**
 * A rolling, in-memory window of the recent conversation. It is used to build a short
 * recap that is injected into the system prompt when a session is resumed/reconnected,
 * so the assistant can continue naturally without greeting again.
 *
 * Not persisted: the window is cleared when the voice session stops.
 */
class ConversationMemory(private val maxTurns: Int = 12) {

    enum class Role { USER, ASSISTANT }

    data class Turn(val role: Role, val text: String)

    private val lock = Any()
    private val turns: ArrayDeque<Turn> = ArrayDeque()

    fun append(role: Role, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        synchronized(lock) {
            turns.addLast(Turn(role, clean))
            while (turns.size > maxTurns) turns.removeFirst()
        }
    }

    fun clear() {
        synchronized(lock) { turns.clear() }
    }

    fun isEmpty(): Boolean = synchronized(lock) { turns.isEmpty() }

    /** Render the window as "User: ... / You: ..." lines, capped to the last [maxChars] chars. */
    fun recap(maxChars: Int = 1600): String? {
        val snapshot = synchronized(lock) { turns.toList() }
        if (snapshot.isEmpty()) return null
        val lines = snapshot.map { turn ->
            val who = if (turn.role == Role.USER) "User" else "You"
            "$who: ${turn.text}"
        }
        val joined = lines.joinToString("\n")
        return if (joined.length <= maxChars) joined else joined.takeLast(maxChars)
    }
}
