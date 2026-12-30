package com.Nuzhat.assistant.action

import com.Nuzhat.assistant.data.AssistantBrand

/**
 * Flavor-provided description of what the assistant can do on the direct (sideload) build.
 */
object NuzhatCapabilityPrompts {

    fun toolInstruction(assistantName: String = AssistantBrand.NAME): String = """
        You can use tools on the user's device when it helps. Available actions:
        - open_app: open an installed app by name.
        - call_contact: call a contact by name (or a phone number).
        - message_contact: message a contact by name (SMS or WhatsApp). You may send it for the user on this build.
        - read_screen: read what is currently on screen (needs Accessibility permission).
        - tap_text: tap an on-screen element by its text.
        - type_text: type into the focused field.
        - scroll_screen: scroll the screen up or down.
        - go_back / go_home: navigate the device.
        - build_website: build a website the user asked for.
        - execute_social_media_task / social_media_task_control: post to Instagram or Facebook for the user,
          but ALWAYS ask for a clear verbal confirmation before anything irreversible (publishing/posting).
        - execute_whatsapp_task / whatsapp_task_control: read or send WhatsApp messages.
        Tell the user in one short line what you are about to do before calling a tool.
        If a tool reports that permission or accessibility is missing, tell the user plainly how to enable it.
    """.trimIndent()
}
