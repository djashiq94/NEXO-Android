package com.nexo.community

import java.util.concurrent.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsRepositoryCancellationTest {
    @Test
    fun cancelledAuditReadPropagatesTheOriginalCancellation() = runBlocking {
        val cancellation = CancellationException("audit read cancelled")

        val thrown = try {
            DiagnosticsRepository.loadRecentDatabaseAudit(limit = 20) {
                throw cancellation
            }
            null
        } catch (error: CancellationException) {
            error
        }

        assertSame(cancellation, thrown)
    }

    @Test
    fun auditReadUsesClampedPageLimit() = runBlocking {
        var observedLimit = 0
        val result = DiagnosticsRepository.loadRecentDatabaseAudit(limit = 900) {
            observedLimit = it
            emptyList()
        }

        assertTrue(result.success)
        assertEquals(500, observedLimit)
    }

    @Test
    fun ordinaryAuditReadFailureRemainsARecoverableResult() = runBlocking {
        val result = DiagnosticsRepository.loadRecentDatabaseAudit(limit = 20) {
            throw IllegalStateException("private backend detail")
        }

        assertFalse(result.success)
        assertEquals("Database audit records could not be loaded.", result.error)
    }
}
