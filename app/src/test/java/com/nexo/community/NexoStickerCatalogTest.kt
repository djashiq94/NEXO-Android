package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoStickerCatalogTest {

    @Test
    fun allCategoryReturnsEverySticker() {
        assertEquals(
            NEXO_STICKER_DEFINITIONS.size,
            filterNexoStickers(query = "", selectedPack = "All").size
        )
    }

    @Test
    fun keywordSearchFindsStickerByItsDescription() {
        val results = filterNexoStickers(query = "birthday", selectedPack = "All")

        assertEquals(listOf("🎂"), results.map { it.emoji })
    }

    @Test
    fun packFilterReturnsOnlySelectedPack() {
        val results = filterNexoStickers(query = "", selectedPack = "Reactions")

        assertTrue(results.isNotEmpty())
        assertTrue(results.all { it.pack == "Reactions" })
        assertTrue(results.any { it.emoji == "👍" })
    }

    @Test
    fun searchIsTrimmedAndCaseInsensitive() {
        val results = filterNexoStickers(query = "  LOVE  ", selectedPack = "All")

        assertTrue(results.any { it.emoji == "🥰" })
        assertTrue(results.any { it.emoji == "😍" })
        assertTrue(results.any { it.emoji == "❤️" })
    }

    @Test
    fun searchAndPackFiltersAreCombined() {
        val results = filterNexoStickers(query = "love", selectedPack = "Faces")

        assertTrue(results.isNotEmpty())
        assertTrue(results.all { it.pack == "Faces" })
        assertTrue(results.none { it.emoji == "❤️" })
    }

    @Test
    fun unmatchedQueryReturnsNoResults() {
        assertTrue(filterNexoStickers(query = "not-a-sticker", selectedPack = "All").isEmpty())
    }
}
