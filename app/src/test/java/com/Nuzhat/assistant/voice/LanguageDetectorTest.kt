package com.Nuzhat.assistant.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageDetectorTest {

    @Test
    fun detectsDevanagariAsHindi() {
        assertEquals(DetectedLanguage.HINDI, LanguageDetector.detect("नमस्ते, आप कैसे हैं?"))
    }

    @Test
    fun detectsHinglishShortPhrase() {
        assertEquals(DetectedLanguage.HINGLISH, LanguageDetector.detect("kya haal hai yaar"))
    }

    @Test
    fun detectsEnglish() {
        assertEquals(DetectedLanguage.ENGLISH, LanguageDetector.detect("what's the weather like today"))
    }

    @Test
    fun blankIsUnknown() {
        assertEquals(DetectedLanguage.UNKNOWN, LanguageDetector.detect(""))
        assertEquals(DetectedLanguage.UNKNOWN, LanguageDetector.detect("   "))
        assertEquals(DetectedLanguage.UNKNOWN, LanguageDetector.detect(null))
    }

    @Test
    fun singleHinglishMarkerInShortSentence() {
        // <= 4 words: 1 marker is enough
        assertEquals(DetectedLanguage.HINGLISH, LanguageDetector.detect("hello yaar"))
    }
}
