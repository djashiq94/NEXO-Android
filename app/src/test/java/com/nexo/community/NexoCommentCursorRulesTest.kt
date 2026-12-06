package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class NexoCommentCursorRulesTest {
    @Test
    fun firstPageUsesNoAfterCursor() {
        assertNull(resolveNexoCommentCursor(null, null))
    }

    @Test
    fun requestCursorPreservesTheExactTimestampAndCommentIdPair() {
        val cursor = resolveNexoCommentCursor(
            createdAt = "2026-12-05T10:00:00Z",
            commentId = "comment-42"
        )

        assertEquals(
            NexoCommentCursor(
                createdAt = "2026-12-05T10:00:00Z",
                commentId = "comment-42"
            ),
            cursor
        )
    }

    @Test
    fun requestCursorRejectsTimestampWithoutCommentId() {
        assertThrows(IllegalArgumentException::class.java) {
            resolveNexoCommentCursor(
                createdAt = "2026-12-05T10:00:00Z",
                commentId = null
            )
        }
    }

    @Test
    fun requestCursorRejectsCommentIdWithoutTimestamp() {
        assertThrows(IllegalArgumentException::class.java) {
            resolveNexoCommentCursor(
                createdAt = null,
                commentId = "comment-42"
            )
        }
    }

    @Test
    fun requestCursorRejectsBlankTupleMembers() {
        assertThrows(IllegalArgumentException::class.java) {
            resolveNexoCommentCursor(
                createdAt = " ",
                commentId = "comment-42"
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            resolveNexoCommentCursor(
                createdAt = "2026-12-05T10:00:00Z",
                commentId = ""
            )
        }
    }

    @Test
    fun pageWithMoreResultsRequiresACompleteNextCursor() {
        assertThrows(IllegalArgumentException::class.java) {
            resolveNexoCommentPageCursor(
                hasMore = true,
                nextCreatedAt = null,
                nextCommentId = null
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            resolveNexoCommentPageCursor(
                hasMore = true,
                nextCreatedAt = "2026-12-05T10:00:00Z",
                nextCommentId = null
            )
        }
    }

    @Test
    fun pageWithMoreResultsReturnsTheExactNextCursorTuple() {
        assertEquals(
            NexoCommentCursor("2026-12-05T10:00:00Z", "comment-42"),
            resolveNexoCommentPageCursor(
                hasMore = true,
                nextCreatedAt = "2026-12-05T10:00:00Z",
                nextCommentId = "comment-42"
            )
        )
    }

    @Test
    fun finalPageMayReturnNoCursorOrItsLastRowCursor() {
        assertNull(
            resolveNexoCommentPageCursor(
                hasMore = false,
                nextCreatedAt = null,
                nextCommentId = null
            )
        )
        assertEquals(
            NexoCommentCursor("2026-12-05T10:00:00Z", "comment-42"),
            resolveNexoCommentPageCursor(
                hasMore = false,
                nextCreatedAt = "2026-12-05T10:00:00Z",
                nextCommentId = "comment-42"
            )
        )
    }

    @Test
    fun finalPageStillRejectsAnIncompleteOptionalTuple() {
        assertThrows(IllegalArgumentException::class.java) {
            resolveNexoCommentPageCursor(
                hasMore = false,
                nextCreatedAt = null,
                nextCommentId = "comment-42"
            )
        }
    }
}
