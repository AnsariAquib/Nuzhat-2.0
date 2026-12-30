package com.Nuzhat.assistant.forge

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

enum class ForgePhase { IDLE, BUILDING, DONE, FAILED, CANCELLED }

data class ForgeUiState(
    val phase: ForgePhase = ForgePhase.IDLE,
    val prompt: String = "",
    val isEdit: Boolean = false,
    val stage: String = "dreaming",
    val progress: Int = 0,
    val chars: Int = 0,
    val sections: Int = 0,
    val elapsedSec: Int = 0,
    val tokensPerSec: Int = 0,
    val log: List<String> = emptyList(),
    val logSeq: Int = 0,
    val buildId: Long = 0L,
    val file: File? = null,
    val error: String? = null,
)

sealed class ForgeStartResult(val message: String) {
    class Started(msg: String = "Opening the Forge...") : ForgeStartResult(msg)
    class MissingKey(msg: String = "Add your Gemini API key in Settings first.") : ForgeStartResult(msg)
    class Offline(msg: String = "You're offline. Connect to the internet and try again.") : ForgeStartResult(msg)
    class Busy(msg: String = "A website is already being built.") : ForgeStartResult(msg)
    class NothingToEdit(msg: String = "There is no website to edit yet.") : ForgeStartResult(msg)
}

/**
 * Process-wide Website Forge controller. Real implementation comes in Part 14.
 * This stub keeps the voice/chat pipeline compiling until then.
 */
object ForgeController {

    private val _state = MutableStateFlow(ForgeUiState())
    val state: StateFlow<ForgeUiState> = _state.asStateFlow()

    private val _pendingOpen = MutableStateFlow(false)
    val pendingOpen: StateFlow<Boolean> = _pendingOpen.asStateFlow()

    fun consumePendingOpen(): Boolean {
        val v = _pendingOpen.value
        _pendingOpen.value = false
        return v
    }

    fun requestOpen() { _pendingOpen.value = true }

    fun start(@Suppress("UNUSED_PARAMETER") context: Context, prompt: String): ForgeStartResult {
        val p = prompt.trim()
        if (p.isEmpty()) return ForgeStartResult.MissingKey("Tell me what website to build.")
        _state.value = ForgeUiState(phase = ForgePhase.BUILDING, prompt = p, stage = "dreaming", progress = 1)
        _pendingOpen.value = true
        // Real streaming build lands in Part 14.
        return ForgeStartResult.Started()
    }

    fun edit(@Suppress("UNUSED_PARAMETER") context: Context, @Suppress("UNUSED_PARAMETER") change: String): ForgeStartResult =
        ForgeStartResult.NothingToEdit()

    fun retry(@Suppress("UNUSED_PARAMETER") context: Context) {}
    fun cancel() { _state.value = _state.value.copy(phase = ForgePhase.CANCELLED) }
    fun reset() { _state.value = ForgeUiState() }
    fun openSaved(file: File) { _state.value = ForgeUiState(phase = ForgePhase.DONE, file = file, progress = 100) }
    fun partialHtml(): String? = null
}
