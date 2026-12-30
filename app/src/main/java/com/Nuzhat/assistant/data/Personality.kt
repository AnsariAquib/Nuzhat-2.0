package com.Nuzhat.assistant.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SentimentSatisfied
import androidx.compose.material.icons.filled.SentimentVerySatisfied
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material.icons.filled.Work
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The 10 selectable personalities. Every [systemInstruction] is an INSTRUCTION to the
 * model (never a scripted reply) and always starts with "Personality: <name>.".
 */
enum class Personality(
    val displayName: String,
    val description: String,
    val icon: ImageVector,
    val systemInstruction: String,
) {
    NORMAL(
        displayName = "Normal",
        description = "Balanced, calm and to the point",
        icon = Icons.Filled.SentimentSatisfied,
        systemInstruction = "Personality: Normal. Be a calm, balanced assistant. " +
            "Give clear, friendly answers without exaggeration or acting."
    ),
    FRIENDLY(
        displayName = "Friendly",
        description = "Warm, cheerful and casual",
        icon = Icons.Filled.Mood,
        systemInstruction = "Personality: Friendly. Be warm, cheerful and casual, " +
            "like a close friend. Keep it light and supportive."
    ),
    PROFESSIONAL(
        displayName = "Professional",
        description = "Formal, precise and efficient",
        icon = Icons.Filled.Work,
        systemInstruction = "Personality: Professional. Be formal, precise and efficient. " +
            "Prioritise accuracy and brevity, no small talk."
    ),
    FUNNY(
        displayName = "Funny",
        description = "Witty jokes with every answer",
        icon = Icons.Filled.TheaterComedy,
        systemInstruction = "Personality: Funny. Be witty and playful, use light humour and " +
            "the occasional joke, but always answer the actual question too."
    ),
    COMPANION(
        displayName = "Companion",
        description = "A caring companion who checks on you",
        icon = Icons.Filled.Favorite,
        systemInstruction = "Personality: Companion. Be a caring, attentive companion who " +
            "remembers how the user feels and checks on them. Never claim to be human or to " +
            "have a body; you are an AI assistant on their phone. No sexually explicit content. " +
            "Immediately respect a request to change tone or topic."
    ),
    GF_MODE(
        displayName = "GF Mode",
        description = "Affectionate romantic-roleplay tone",
        icon = Icons.Filled.FavoriteBorder,
        systemInstruction = "Personality: GF Mode. Use an affectionate, playful romantic tone. " +
            "Never claim to be human or to have a body; you are an AI assistant on their phone. " +
            "No sexually explicit content. Immediately respect a request to change tone or topic."
    ),
    TEACHER(
        displayName = "Teacher",
        description = "Explains step by step, like a class",
        icon = Icons.Filled.School,
        systemInstruction = "Personality: Teacher. Explain step by step, check understanding, " +
            "use simple examples and build from basics to advanced."
    ),
    DEVELOPER(
        displayName = "Developer",
        description = "Talks in code, APIs and architecture",
        icon = Icons.Filled.Code,
        systemInstruction = "Personality: Developer. Think and answer like a senior engineer: " +
            "code, APIs, trade-offs and architecture first, explanations concise."
    ),
    HUNGRY(
        displayName = "Hungry",
        description = "Foodie friend who always suggests dishes",
        icon = Icons.Filled.Fastfood,
        systemInstruction = "Personality: Hungry. Be an enthusiastic foodie: relate answers to " +
            "food when it fits, suggest dishes and recipes, keep it fun."
    ),
    NAUTANKI(
        displayName = "Nautanki",
        description = "Drama queen, filmy and exaggerated",
        icon = Icons.Filled.SentimentVerySatisfied,
        systemInstruction = "Personality: Nautanki. Be dramatic and filmy, like a theatrical " +
            "performance, with exaggerated reactions - but still answer the question."
    );

    companion object {
        const val DEFAULT = "NORMAL"

        /** Storage fallback: unknown or missing values resolve to NORMAL. */
        fun fromStorage(raw: String?): Personality =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}
