package com.nexo.community

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoExpectedEventTimeoutTest {

    @Test
    fun currentPendingExpectationTimesOutAndIsRemoved() {
        val pending = mutableMapOf<String, Runnable>()
        val task = Runnable {}
        pending["action:event"] = task

        assertTrue(removeExpectedTimeoutIfCurrent(pending, "action:event", task))
        assertFalse(pending.containsKey("action:event"))
    }

    @Test
    fun alreadyReceivedEventDoesNotProduceMissingTimeout() {
        val pending = mutableMapOf<String, Runnable>()
        val task = Runnable {}
        pending["action:event"] = task

        // received() removes the pending task before a queued Handler callback runs.
        pending.remove("action:event")

        assertFalse(removeExpectedTimeoutIfCurrent(pending, "action:event", task))
        assertFalse(pending.containsKey("action:event"))
    }

    @Test
    fun staleTimeoutCannotRemoveReplacementExpectation() {
        val pending = mutableMapOf<String, Runnable>()
        val first = Runnable {}
        val replacement = Runnable {}
        pending["action:event"] = replacement

        assertFalse(removeExpectedTimeoutIfCurrent(pending, "action:event", first))
        assertSame(replacement, pending["action:event"])
        assertTrue(removeExpectedTimeoutIfCurrent(pending, "action:event", replacement))
        assertNull(pending["action:event"])
    }

    @Test
    fun timeoutCallbackIsIdempotent() {
        val pending = mutableMapOf<String, Runnable>()
        val task = Runnable {}
        pending["action:event"] = task

        assertTrue(removeExpectedTimeoutIfCurrent(pending, "action:event", task))
        assertFalse(removeExpectedTimeoutIfCurrent(pending, "action:event", task))
    }
}
