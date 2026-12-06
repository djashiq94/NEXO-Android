package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Test

class NexoDraftMessageSendKeyTest {
    @Test
    fun retryingUnchangedBodyReusesTheOriginalClientMessageId() {
        val resolved = resolveNexoDraftMessageSendKey(
            currentClientMessageId = "original-key",
            previousBody = "Hello there",
            nextBody = "Hello there",
            newClientMessageId = "unused-new-key"
        )

        assertEquals("original-key", resolved.clientMessageId)
        assertEquals("Hello there", resolved.body)
    }

    @Test
    fun changedBodyGetsANewClientMessageId() {
        val resolved = resolveNexoDraftMessageSendKey(
            currentClientMessageId = "old-key",
            previousBody = "First draft",
            nextBody = "Edited draft",
            newClientMessageId = "new-key"
        )

        assertEquals("new-key", resolved.clientMessageId)
        assertEquals("Edited draft", resolved.body)
    }

    @Test
    fun firstSendAssignsTheNewlyGeneratedClientMessageId() {
        val resolved = resolveNexoDraftMessageSendKey(
            currentClientMessageId = "initial-placeholder-key",
            previousBody = null,
            nextBody = "New message",
            newClientMessageId = "first-send-key"
        )

        assertEquals("first-send-key", resolved.clientMessageId)
        assertEquals("New message", resolved.body)
    }

    @Test
    fun retryingTheSameStickerReusesItsMessageId() {
        val firstStickerSend = resolveNexoDraftMessageSendKey(
            currentClientMessageId = "sticker-key",
            previousBody = null,
            nextBody = "😀",
            newClientMessageId = "generated-sticker-key"
        )
        val stickerRetry = resolveNexoDraftMessageSendKey(
            currentClientMessageId = firstStickerSend.clientMessageId,
            previousBody = firstStickerSend.body,
            nextBody = "😀",
            newClientMessageId = "unused-retry-key"
        )

        assertEquals("generated-sticker-key", firstStickerSend.clientMessageId)
        assertEquals("generated-sticker-key", stickerRetry.clientMessageId)
    }

    @Test
    fun choosingAnotherStickerAfterAnUnresolvedSendUsesANewMessageId() {
        val firstStickerSend = resolveNexoDraftMessageSendKey(
            currentClientMessageId = "first-sticker-key",
            previousBody = null,
            nextBody = "😀",
            newClientMessageId = "generated-first-key"
        )
        val nextStickerSend = resolveNexoDraftMessageSendKey(
            currentClientMessageId = firstStickerSend.clientMessageId,
            previousBody = firstStickerSend.body,
            nextBody = "🎉",
            newClientMessageId = "second-sticker-key"
        )

        assertEquals("generated-first-key", firstStickerSend.clientMessageId)
        assertEquals("second-sticker-key", nextStickerSend.clientMessageId)
    }

    @Test
    fun changingDraftAndThenRetryingItsNewBodyKeepsTheRotatedId() {
        val firstResolution = resolveNexoDraftMessageSendKey(
            currentClientMessageId = "old-key",
            previousBody = "Failed draft",
            nextBody = "Updated draft",
            newClientMessageId = "rotated-key"
        )
        val retryResolution = resolveNexoDraftMessageSendKey(
            currentClientMessageId = firstResolution.clientMessageId,
            previousBody = firstResolution.body,
            nextBody = "Updated draft",
            newClientMessageId = "another-new-key"
        )

        assertEquals("rotated-key", firstResolution.clientMessageId)
        assertEquals("rotated-key", retryResolution.clientMessageId)
    }
}
