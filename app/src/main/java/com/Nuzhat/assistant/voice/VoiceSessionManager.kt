package com.Nuzhat.assistant.voice

import android.content.Context

/**
 * The process-wide voice session. Created in Part 06; only the settings-refresh hook
 * exists from Part 02 so that [com.Nuzhat.assistant.data.PersonalityRepository] can
 * push live setting changes into an active session.
 */
object VoiceSessionManager {

    /** Re-reads personality/language/name and reconnects a live session with them. */
    @Suppress("UNUSED_PARAMETER")
    fun refreshInstructions(context: Context) {
        // Fully implemented in Part 06 (Voice Session, Auto-Reconnect & Background Service).
    }
}
