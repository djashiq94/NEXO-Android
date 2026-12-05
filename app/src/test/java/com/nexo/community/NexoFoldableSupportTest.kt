package com.nexo.community

import androidx.compose.ui.unit.dp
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
    @Test
    fun bookPostureLowersProfileTwoPaneBreakpoint() {
        assertEquals(
            560.dp,
            resolveNexoTwoPaneBreakpoint(
                defaultBreakpoint = 840.dp,
                foldLayout = NexoFoldLayoutInfo(
                    posture = NexoFoldPosture.BOOK,
                    isSeparating = true,
                    hingeWidth = 18.dp
                )
            )
        )
    }

    @Test
    fun flatLayoutKeepsDefaultTwoPaneBreakpoint() {
        assertEquals(
            840.dp,
            resolveNexoTwoPaneBreakpoint(
                defaultBreakpoint = 840.dp,
                foldLayout = NexoFoldLayoutInfo()
            )
        )
    }

    @Test
    fun bookPostureReservesAtLeastTheHingeWidth() {
        assertEquals(
            28.dp,
            resolveNexoTwoPaneGap(
                defaultGap = 24.dp,
                foldLayout = NexoFoldLayoutInfo(
                    posture = NexoFoldPosture.BOOK,
                    isSeparating = true,
                    hingeWidth = 28.dp
                )
            )
        )
    }

    @Test
    fun bookPostureKeepsMinimumGapWhenHingeIsNarrow() {
        assertEquals(
            24.dp,
            resolveNexoTwoPaneGap(
                defaultGap = 24.dp,
                foldLayout = NexoFoldLayoutInfo(
                    posture = NexoFoldPosture.BOOK,
                    isSeparating = true,
                    hingeWidth = 8.dp
                )
            )
        )
    }


    @Test
    fun bookPostureUsesExactInclusiveHingeBreakpoint() {
        val fold = NexoFoldLayoutInfo(
            posture = NexoFoldPosture.BOOK,
            isSeparating = true,
            hingeWidth = 18.dp
        )
        assertEquals(false, shouldUseNexoTwoPane(559.dp, 840.dp, fold))
        assertEquals(true, shouldUseNexoTwoPane(560.dp, 840.dp, fold))
        assertEquals(true, shouldUseNexoTwoPane(561.dp, 840.dp, fold))
    }

    @Test
    fun flatPostureUsesExactDefaultBreakpoint() {
        val fold = NexoFoldLayoutInfo()
        assertEquals(false, shouldUseNexoTwoPane(839.dp, 840.dp, fold))
        assertEquals(true, shouldUseNexoTwoPane(840.dp, 840.dp, fold))
        assertEquals(true, shouldUseNexoTwoPane(841.dp, 840.dp, fold))
    }

    @Test
    fun hingeGapMatchesExactHingeWidthAndNeverShrinksBelowDefault() {
        val fold = NexoFoldLayoutInfo(
            posture = NexoFoldPosture.BOOK,
            isSeparating = true,
            hingeWidth = 24.dp
        )
        assertEquals(24.dp, resolveNexoTwoPaneGap(24.dp, fold))
        assertEquals(24.dp, resolveNexoTwoPaneGap(18.dp, fold))
    }

    @Test
    fun tabletopAndNonSeparatingLayoutsKeepDefaultPaneGap() {
        assertEquals(
            24.dp,
            resolveNexoTwoPaneGap(
                24.dp,
                NexoFoldLayoutInfo(
                    posture = NexoFoldPosture.TABLETOP,
                    isSeparating = true,
                    hingeWidth = 36.dp
                )
            )
        )
        assertEquals(
            24.dp,
            resolveNexoTwoPaneGap(
                24.dp,
                NexoFoldLayoutInfo(
                    posture = NexoFoldPosture.BOOK,
                    isSeparating = false,
                    hingeWidth = 36.dp
                )
            )
        )
    }

}
