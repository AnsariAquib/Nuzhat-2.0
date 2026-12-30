package com.Nuzhat.assistant.data

/**
 * The one place that owns every user-visible name of the assistant.
 * Nothing else in the app may hardcode the assistant's name.
 */
object AssistantBrand {
    const val NAME = "Nuzhat"
    const val FULL_NAME = "Nuzhat AI"
    const val TAGLINE = "Your Intelligent AI Companion"

    /** The wake word the user can say to get the assistant's attention. */
    const val WAKE_WORD = "Hey Nuzhat"
}
