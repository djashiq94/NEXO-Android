package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Test

class NexoFoldableSupportTest {
    @Test
    fun nonSeparatingFoldUsesStandardLayout() {
        assertEquals(
            NexoFoldPosture.FLAT,
            resolveNexoFoldPosture(
                isSeparating = false,
                isHalfOpened = true,
                isVertical = true
            )
        )
    }

    @Test
    fun verticalSeparatingHingeUsesBookPosture() {
        assertEquals(
            NexoFoldPosture.BOOK,
            resolveNexoFoldPosture(
                isSeparating = true,
                isHalfOpened = true,
                isVertical = true
            )
        )
    }

    @Test
    fun horizontalHalfOpenedHingeUsesTabletopPosture() {
        assertEquals(
            NexoFoldPosture.TABLETOP,
            resolveNexoFoldPosture(
                isSeparating = true,
                isHalfOpened = true,
                isVertical = false
            )
        )
    }

    @Test
    fun horizontalFlatDualScreenDoesNotAssumeTabletop() {
        assertEquals(
            NexoFoldPosture.FLAT,
            resolveNexoFoldPosture(
                isSeparating = true,
                isHalfOpened = false,
                isVertical = false
            )
        )
    }
}
