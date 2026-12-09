package com.nexo.community

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoAccessibilityContrastTest {

    private fun linearChannel(value: Float): Double {
        val channel = value.toDouble()
        return if (channel <= 0.04045) {
            channel / 12.92
        } else {
            Math.pow((channel + 0.055) / 1.055, 2.4)
        }
    }

    private fun luminance(color: Color): Double =
        0.2126 * linearChannel(color.red) +
            0.7152 * linearChannel(color.green) +
            0.0722 * linearChannel(color.blue)

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val first = luminance(foreground)
        val second = luminance(background)
        val lighter = maxOf(first, second)
        val darker = minOf(first, second)
        return (lighter + 0.05) / (darker + 0.05)
    }

    @Test
    fun lightThemeBodyAndSecondaryTextMeetNormalTextContrast() {
        val backgrounds = listOf(
            NexoColors.LightSurface,
            NexoColors.LightCanvas,
            Color(0xFFE4E6EB)
        )
        val foregrounds = listOf(
            NexoColors.LightText,
            NexoColors.SecondaryText
        )

        foregrounds.forEach { foreground ->
            backgrounds.forEach { background ->
                val ratio = contrastRatio(foreground, background)
                assertTrue(
                    "Light theme text contrast was $ratio for $foreground on $background; expected at least 4.5:1",
                    ratio >= 4.5
                )
            }
        }
    }

    @Test
    fun darkThemeBodyAndSecondaryTextMeetNormalTextContrast() {
        val backgrounds = listOf(
            NexoColors.DarkCanvas,
            NexoColors.DarkSurface,
            NexoColors.DarkSurfaceVariant
        )
        val foregrounds = listOf(
            NexoColors.DarkText,
            NexoColors.DarkSecondaryText
        )

        foregrounds.forEach { foreground ->
            backgrounds.forEach { background ->
                val ratio = contrastRatio(foreground, background)
                assertTrue(
                    "Dark theme text contrast was $ratio for $foreground on $background; expected at least 4.5:1",
                    ratio >= 4.5
                )
            }
        }
    }

    @Test
    fun brandPrimaryColorsMeetNormalTextContrastOnTheirMainSurfaces() {
        assertTrue(
            "Light brand blue must be readable on white surface.",
            contrastRatio(NexoColors.BrandBlue, NexoColors.LightSurface) >= 4.5
        )
        assertTrue(
            "Dark brand blue must be readable on dark surface.",
            contrastRatio(NexoColors.BrandBlueDark, NexoColors.DarkSurface) >= 4.5
        )
    }

    @Test
    fun messageActionTealMeetsNormalTextContrastWithWhiteLabels() {
        assertTrue(
            "White Message labels must remain readable on the action teal.",
            contrastRatio(Color.White, NexoColors.TealAction) >= 4.5
        )
    }

    @Test
    fun outgoingChatBubblePalettesMeetWhiteBodyTextContrast() {
        val outgoingBubbleColors = listOf(
            NexoColors.ChatOutgoingDefault,
            NexoColors.ChatOutgoingOcean,
            NexoColors.ChatOutgoingForest,
            NexoColors.ChatOutgoingSunset,
            NexoColors.ChatOutgoingLavender,
            NexoColors.ChatOutgoingMidnight
        )

        outgoingBubbleColors.forEach { background ->
            val ratio = contrastRatio(NexoColors.ChatOutgoingText, background)
            assertTrue(
                "Outgoing chat text contrast was $ratio on $background; expected at least 4.5:1.",
                ratio >= 4.5
            )
        }
    }

    @Test
    fun chatReadReceiptMeetsNormalTextContrastAcrossOutgoingBubblePalettes() {
        val outgoingBubbleColors = listOf(
            NexoColors.ChatOutgoingDefault,
            NexoColors.ChatOutgoingOcean,
            NexoColors.ChatOutgoingForest,
            NexoColors.ChatOutgoingSunset,
            NexoColors.ChatOutgoingLavender,
            NexoColors.ChatOutgoingMidnight
        )

        outgoingBubbleColors.forEach { background ->
            val ratio = contrastRatio(NexoColors.ChatReadReceipt, background)
            assertTrue(
                "Read-receipt contrast was $ratio on $background; expected at least 4.5:1.",
                ratio >= 4.5
            )
        }
    }
}
