package com.Nuzhat.assistant.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BargeInVadTest {

    private val vad = BargeInVad.default()

    @Test
    fun sustainedSpeechTriggersInside150To250msWindow() {
        // Arm the detector while the assistant speaks.
        vad.onChunk(0.01f, nowMs = 0L, assistantSpeaking = true, hasAec = true)
        // Echo transient passes (first 300ms ignored).
        vad.onChunk(0.01f, nowMs = 320L, assistantSpeaking = true, hasAec = true)
        // 6 voiced chunks x 32ms = 192ms of speech -> trigger on the 6th.
        var triggeredAt: Long? = null
        for (i in 0 until 6) {
            val now = 320L + (i + 1) * 32L
            if (vad.onChunk(0.20f, now, assistantSpeaking = true, hasAec = true)) {
                triggeredAt = now
                break
            }
        }
        val t = triggeredAt ?: throw AssertionError("barge-in never triggered")
        // Trigger happens 192ms after speech onset (inside the 150-250ms window).
        assertEquals(192L, t - 320L)
    }

    @Test
    fun silenceBetweenSpeechResetsAccumulator() {
        vad.onChunk(0.01f, 0L, assistantSpeaking = true, hasAec = true)
        vad.onChunk(0.01f, 320L, assistantSpeaking = true, hasAec = true)
        // 5 voiced chunks then a silent one -> accumulator cleared.
        for (i in 0 until 5) {
            assertFalse(vad.onChunk(0.20f, 352L + i * 32L, assistantSpeaking = true, hasAec = true))
        }
        assertFalse(vad.onChunk(0.01f, 512L, assistantSpeaking = true, hasAec = true))
        // New speech must start the count over: 5 more voiced chunks don't trigger.
        for (i in 0 until 5) {
            assertFalse(vad.onChunk(0.20f, 544L + i * 32L, assistantSpeaking = true, hasAec = true))
        }
        // ...but the 6th does (192ms of continuous speech).
        assertTrue(vad.onChunk(0.20f, 704L, assistantSpeaking = true, hasAec = true))
    }

    @Test
    fun noTriggerWhenAssistantIsNotSpeaking() {
        vad.onChunk(0.5f, 0L, assistantSpeaking = false, hasAec = true)
        assertFalse(vad.onChunk(0.5f, 1_000L, assistantSpeaking = false, hasAec = true))
        assertFalse(vad.onChunk(0.5f, 2_000L, assistantSpeaking = false, hasAec = true))
    }

    @Test
    fun loudEchoRaisesGateButRealSpeechStillTriggers() {
        // Arm + loud TTS echo during the guard window (the floor learns it).
        vad.onChunk(0.01f, 0L, assistantSpeaking = true, hasAec = true)
        for (i in 0 until 8) {
            vad.onChunk(0.5f, 10L + i * 32L, assistantSpeaking = true, hasAec = true)
        }
        vad.onChunk(0.01f, 320L, assistantSpeaking = true, hasAec = true)
        // Post-guard audio above the old absolute threshold but below echo*1.5:
        // it is echo, so it must NOT count toward barge-in.
        for (i in 0 until 10) {
            assertFalse(
                "audio at echo level must not count",
                vad.onChunk(0.20f, 352L + i * 32L, assistantSpeaking = true, hasAec = true)
            )
        }
        // Speech clearly above the learned echo level still triggers.
        var triggered = false
        for (i in 0 until 8) {
            if (vad.onChunk(0.9f, 700L + i * 32L, assistantSpeaking = true, hasAec = true)) {
                triggered = true
                break
            }
        }
        assertTrue(triggered)
    }

    @Test
    fun gateTracksEchoFloorAndIsUsableForUplink() {
        // Quiet playback -> gate stays at the absolute threshold (0.08).
        vad.onChunk(0.01f, 0L, assistantSpeaking = true, hasAec = true)
        vad.onChunk(0.01f, 320L, assistantSpeaking = true, hasAec = true)
        assertEquals(0.08f, vad.gate(hasAec = true), 0.001f)
        // Loud echo -> gate rises to echo*1.5 so the uplink can drop it.
        vad.reset()
        vad.onChunk(0.01f, 0L, assistantSpeaking = true, hasAec = true)
        for (i in 0 until 8) vad.onChunk(0.4f, 10L + i * 32L, assistantSpeaking = true, hasAec = true)
        val gate = vad.gate(hasAec = true)
        assertTrue("gate must exceed the echo level, was $gate", gate > 0.4f)
        // Without AEC the absolute floor is higher (0.14).
        vad.reset()
        vad.onChunk(0.01f, 0L, assistantSpeaking = true, hasAec = false)
        vad.onChunk(0.01f, 320L, assistantSpeaking = true, hasAec = false)
        assertEquals(0.14f, vad.gate(hasAec = false), 0.001f)
        // Outside playback the gate reports the plain threshold (floor reset).
        vad.reset()
        assertEquals(0.08f, vad.gate(hasAec = true), 0.001f)
        assertFalse(vad.inEchoGuard(System.currentTimeMillis()))
    }

    @Test
    fun withoutAecHigherThresholdBlocksQuietEcho() {
        vad.onChunk(0.01f, 0L, assistantSpeaking = true, hasAec = false)
        vad.onChunk(0.01f, 320L, assistantSpeaking = true, hasAec = false)
        // 0.08 RMS: above the AEC threshold (0.06) but below the no-AEC floor (0.12).
        for (i in 0 until 10) {
            assertFalse(vad.onChunk(0.08f, 352L + i * 32L, assistantSpeaking = true, hasAec = false))
        }
        // Real loud speech still triggers without AEC.
        var triggered = false
        for (i in 0 until 6) {
            if (vad.onChunk(0.20f, 700L + i * 32L, assistantSpeaking = true, hasAec = false)) {
                triggered = true
                break
            }
        }
        assertTrue(triggered)
    }

    @Test
    fun rmsComputesPcm16Amplitude() {
        val vadRms = BargeInVad.default()
        // Silence -> 0.
        assertEquals(0f, vadRms.rms(ByteArray(64)), 0.0001f)
        // Full-scale square wave (+/-32767) -> ~1.0.
        val loud = ByteArray(64)
        for (i in loud.indices step 2) {
            loud[i] = 0xFF.toByte()
            loud[i + 1] = 0x7F.toByte()
        }
        assertEquals(1f, vadRms.rms(loud), 0.01f)
    }

    @Test
    fun resetClearsArmingAndCounters() {
        vad.onChunk(0.01f, 0L, assistantSpeaking = true, hasAec = true)
        vad.onChunk(0.01f, 320L, assistantSpeaking = true, hasAec = true)
        vad.reset()
        // After reset the echo guard applies again: immediate loud audio won't trigger.
        for (i in 0 until 4) {
            assertFalse(vad.onChunk(0.5f, 352L + i * 32L, assistantSpeaking = true, hasAec = true))
        }
    }
}
