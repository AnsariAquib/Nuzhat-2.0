package com.Nuzhat.assistant.voice

/** Result of a quick script/language guess on one user turn. */
enum class DetectedLanguage { HINDI, HINGLISH, ENGLISH, UNKNOWN }

/**
 * Heuristic language detector (no ML, no network).
 *
 * - Any Devanagari character (U+0900..U+097F) -> HINDI.
 * - Else count Hinglish marker words (Romanised Hindi) in the lowercased text.
 *   - <= 4 words: 1 marker is enough -> HINGLISH.
 *   - longer: >= 2 markers OR marker ratio >= 0.15 -> HINGLISH.
 * - Else ENGLISH. Blank/whitespace -> UNKNOWN.
 */
object LanguageDetector {

    private val DEVANAGARI = Regex("[\\u0900-\\u097F]")

    // Common Romanised-Hindi markers. Kept small and high-signal on purpose.
    // (Ambiguous English words like "the/to/me/do/are/sun" are intentionally excluded.)
    private val HINGLISH_MARKERS = setOf(
        "hai", "hain", "ho", "hun", "hu", "tha", "thi", "thi",
        "kya", "kyu", "kyun", "kaise", "kaisa", "kaisi", "kab", "kahan", "kidhar",
        "nahi", "nahin", "naa", "na", "haan", "ha", "han",
        "mujhe", "mujhko", "tumhe", "tumko", "aap", "aapko",
        "mera", "meri", "mere", "tera", "teri", "tere", "tumhara", "tumhari", "apna", "apni",
        "yaar", "bhai", "dost", "accha", "acha", "achha", "theek", "thik",
        "matlab", "bas", "bhi", "aur", "toh",
        "karna", "karo", "kar", "karke",
        "raha", "rahi", "rahe", "gaya", "gayi", "gaye",
        "chahiye", "de", "do", "lo", "le",
        "batao", "bata", "bolo", "bol", "suno", "sunao", "dekho", "dekh",
        "abhi", "phir", "fir", "lekin", "par", "magar",
        "bahut", "bohot", "thoda", "thodi", "zyada", "jyada",
        "kuch", "sab", "koi", "wala", "wali", "wale",
        "samajh", "samjha", "pata", "chal", "chalo", "arre", "arey",
        "isko", "usko", "yeh", "woh", "wo", "ka", "ke", "ki", "se", "pe", "mein",
    )

    private val WORD_SPLIT = Regex("[^a-zA-Z']+")

    fun detect(text: String?): DetectedLanguage {
        val raw = text?.trim().orEmpty()
        if (raw.isEmpty()) return DetectedLanguage.UNKNOWN
        if (DEVANAGARI.containsMatchIn(raw)) return DetectedLanguage.HINDI

        val words = raw.lowercase().split(WORD_SPLIT).filter { it.isNotBlank() }
        if (words.isEmpty()) return DetectedLanguage.UNKNOWN

        val hits = words.count { it in HINGLISH_MARKERS }
        val isHinglish = if (words.size <= 4) {
            hits >= 1
        } else {
            hits >= 2 || (hits.toDouble() / words.size.toDouble()) >= 0.15
        }
        return if (isHinglish) DetectedLanguage.HINGLISH else DetectedLanguage.ENGLISH
    }
}
