package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Test

class NexoMessageProjectionTest {
    @Test
    fun selectedColumnsExactlyMatchSerializedMessageRowFields() {
        val projectedColumns = NEXO_MESSAGE_PAGE_COLUMNS
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val descriptor = NexoMessageRow.serializer().descriptor
        val serializedModelColumns = (0 until descriptor.elementsCount)
            .map { index -> descriptor.getElementName(index) }

        assertEquals(serializedModelColumns.toSet(), projectedColumns.toSet())
        assertEquals(serializedModelColumns.size, projectedColumns.size)
    }
}
