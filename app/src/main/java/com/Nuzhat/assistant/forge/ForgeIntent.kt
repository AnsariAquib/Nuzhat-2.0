package com.Nuzhat.assistant.forge

/**
 * Detects when a typed chat message is asking to build/make a website.
 * Avoids false positives on questions like "how do I build a website?".
 */
object ForgeIntent {

    private val BUILD_VERBS = listOf(
        "build", "create", "make", "generate", "design", "craft",
        "bana", "banao", "banado", "bana do", "banwa", "banvao", "bnao", "bna"
    )

    private val WEBSITE_WORDS = listOf(
        "website", "web site", "webpage", "web page", "landing page", "site", "page"
    )

    private val QUESTION_START = listOf("how", "what", "why", "when", "who", "can you explain", "kya hota", "kaise", "kyun")

    fun extract(text: String?): String? {
        val raw = text?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val lower = raw.lowercase()
        val isQuestion = QUESTION_START.any { lower.startsWith(it) } && !BUILD_VERBS.any { lower.contains(it) }
        if (isQuestion && !lower.contains("banao") && !lower.contains("bana do")) return null
        val hasBuild = BUILD_VERBS.any { lower.contains(it) }
        val hasSite = WEBSITE_WORDS.any { lower.contains(it) }
        if (hasBuild && hasSite) return raw
        // Hinglish common form: "ek cafe ki website banao" / "mere liye portfolio website bana do"
        if ((lower.contains("banao") || lower.contains("bana do") || lower.contains("banado")) && hasSite) return raw
        return null
    }
}
