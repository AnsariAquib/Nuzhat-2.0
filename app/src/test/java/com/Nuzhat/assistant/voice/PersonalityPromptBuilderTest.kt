package com.Nuzhat.assistant.voice

import com.Nuzhat.assistant.data.LanguagePreference
import com.Nuzhat.assistant.data.Personality
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalityPromptBuilderTest {

    @Test
    fun buildsForEveryPersonalityAndLanguageCombination() {
        for (p in Personality.entries) {
            for (l in LanguagePreference.entries) {
                val prompt = PersonalityPromptBuilder.build(
                    personality = p,
                    language = l,
                    detectedLanguage = DetectedLanguage.HINGLISH,
                    recap = null,
                    assistantName = "Nuzhat",
                )
                assertTrue("name missing for $p/$l", prompt.contains("You are Nuzhat"))
                assertTrue("personality missing for $p/$l", prompt.contains("Personality: ${p.displayName}"))
                assertTrue("safety missing for $p/$l", prompt.contains("never claim to be human"))
            }
        }
    }

    @Test
    fun recapSectionAppearsOnlyWhenRecapPresent() {
        val noRecap = PersonalityPromptBuilder.build(
            personality = Personality.NORMAL,
            language = LanguagePreference.AUTO,
            recap = null,
        )
        assertFalse(noRecap.contains("continuing conversation"))

        val withRecap = PersonalityPromptBuilder.build(
            personality = Personality.NORMAL,
            language = LanguagePreference.AUTO,
            recap = "User: hi\nYou: hello",
        )
        assertTrue(withRecap.contains("continuing conversation"))
        assertTrue(withRecap.contains("User: hi"))
    }

    @Test
    fun autoLanguageMentionsTurnByTurnMatching() {
        val prompt = PersonalityPromptBuilder.build(
            personality = Personality.FRIENDLY,
            language = LanguagePreference.AUTO,
            detectedLanguage = DetectedLanguage.HINGLISH,
        )
        assertTrue(prompt.contains("turn by turn"))
        assertTrue(prompt.contains("Hinglish"))
    }
}
