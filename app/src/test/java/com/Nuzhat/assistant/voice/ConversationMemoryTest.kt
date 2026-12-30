package com.Nuzhat.assistant.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationMemoryTest {

    @Test
    fun recapIsNullWhenEmpty() {
        val mem = ConversationMemory()
        assertNull(mem.recap())
        assertTrue(mem.isEmpty())
    }

    @Test
    fun recapRendersUserAndAssistantLines() {
        val mem = ConversationMemory()
        mem.append(ConversationMemory.Role.USER, "kya haal hai")
        mem.append(ConversationMemory.Role.ASSISTANT, "Main theek hoon")
        val recap = mem.recap()!!
        assertTrue(recap.contains("User: kya haal hai"))
        assertTrue(recap.contains("You: Main theek hoon"))
    }

    @Test
    fun windowIsCapped() {
        val mem = ConversationMemory(maxTurns = 3)
        mem.append(ConversationMemory.Role.USER, "one")
        mem.append(ConversationMemory.Role.USER, "two")
        mem.append(ConversationMemory.Role.USER, "three")
        mem.append(ConversationMemory.Role.USER, "four")
        val recap = mem.recap()!!
        // "one" was evicted
        assertTrue(!recap.contains("User: one"))
        assertTrue(recap.contains("User: four"))
    }

    @Test
    fun recapIsCappedToMaxChars() {
        val mem = ConversationMemory(maxTurns = 20)
        repeat(20) { i -> mem.append(ConversationMemory.Role.USER, "message number $i " + "x".repeat(100)) }
        val recap = mem.recap(maxChars = 200)!!
        assertTrue(recap.length <= 200)
    }
}
