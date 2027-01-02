package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoMessengerParityComponentsTest {

    @Test
    fun `resolveNexoMessengerTheme resolves known themes and defaults safely`() {
        assertEquals("default", resolveNexoMessengerTheme(null).key)
        assertEquals("default", resolveNexoMessengerTheme("unknown").key)
        assertEquals("ocean", resolveNexoMessengerTheme(" OCEAN ").key)
        assertEquals("sunset", resolveNexoMessengerTheme("sunset").key)
        assertEquals("midnight", resolveNexoMessengerTheme("midnight").key)
        NEXO_MESSENGER_THEMES.forEach { theme ->
            assertTrue("Theme ${theme.key} must have at least 2 gradient stops", theme.gradientColors.size >= 2)
        }
    }

    @Test
    fun `sanitizeNexoQuickEmoji and double-tap resolution follow Messenger conventions`() {
        assertEquals("👍", sanitizeNexoQuickEmoji(null))
        assertEquals("👍", sanitizeNexoQuickEmoji("not-an-emoji"))
        assertEquals("🔥", sanitizeNexoQuickEmoji(" 🔥 "))
        // Classic Messenger: default thumbs-up quick button still double-taps to ❤️
        assertEquals("❤️", resolveDoubleTapReactionEmoji("👍"))
        // Custom quick emoji is honored on double-tap
        assertEquals("🔥", resolveDoubleTapReactionEmoji("🔥"))
        assertEquals("😂", resolveDoubleTapReactionEmoji("😂"))
    }

    @Test
    fun `generateNexoVoiceWaveformBars is deterministic and bounded`() {
        val barsA = generateNexoVoiceWaveformBars("attachment-123", barCount = 24)
        val barsB = generateNexoVoiceWaveformBars("attachment-123", barCount = 24)
        assertEquals(24, barsA.size)
        assertEquals(barsA, barsB)
        barsA.forEach { h ->
            assertTrue("Waveform height $h out of range", h in 0.22f..1.0f)
        }
        assertEquals(8, generateNexoVoiceWaveformBars("x", barCount = 2).size)
        assertEquals(48, generateNexoVoiceWaveformBars("x", barCount = 99).size)
    }

    @Test
    fun `computeVoiceSeekPositionMs clamps safely`() {
        assertEquals(0, computeVoiceSeekPositionMs(0.5f, 0))
        assertEquals(0, computeVoiceSeekPositionMs(-0.2f, 10_000))
        assertEquals(5_000, computeVoiceSeekPositionMs(0.5f, 10_000))
        assertEquals(10_000, computeVoiceSeekPositionMs(1.4f, 10_000))
    }
}
