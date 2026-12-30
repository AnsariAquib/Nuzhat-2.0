package com.Nuzhat.assistant.action

import com.Nuzhat.assistant.data.AssistantBrand

/**
 * Flavor-provided description of what the assistant can and cannot do on this build.
 * The play flavor removes the screen-control / social-agent claims at compile time.
 */
object NuzhatCapabilityPrompts {

    fun toolInstruction(assistantName: String = AssistantBrand.NAME): String = """
        You can use tools on the user's device when it helps. Available actions:
        - open_app: open an installed app by name.
        - call_contact: call a contact by name (or a phone number).
        - message_contact: prepare a message to a contact (opens the composer; the user sends it).
        - build_website: build a website the user asked for.
        Tell the user in one short line what you are about to do before calling a tool.
        You cannot read or control the screen, you cannot tap or type on behalf of the user,
        and you cannot post to social apps on this build. If asked, explain that plainly.
    """.trimIndent()
}
