package com.Nuzhat.assistant.ui.orb

/** The live state of the assistant orb / voice session. */
enum class NovaOrbState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    CONNECTING,
    ERROR
}
