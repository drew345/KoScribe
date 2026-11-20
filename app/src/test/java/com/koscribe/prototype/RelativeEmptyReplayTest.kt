package com.koscribe.prototype

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RelativeEmptyReplayTest {
    private var now = 100L
    private val evidence = RelativeEmptyPolicy.Evidence()
    private val replay = RelativeEmptyReplay(evidence, { true }, { true }, { now })
    private fun status() = replay.status(" CAPTURES=0 COMMITS=0")

    @Test fun callbackEntryReceiptOverridesObserverClockForRowAndEventOrder() {
        replay.startOwned(0, 0)
        now = 500L
        replay.update(0, 0, -1, -1, receipt = 400L)
        replay.textEvent(450L)

        val rows = status().lineSequence().filter { it.startsWith("ROW ") }.toList()
        val update = rows.single { it.contains("KIND=INPUT_UPDATE") }
        val text = rows.single { it.contains("KIND=TEXT_CHANGED") }
        assertTrue(update.contains("AT_MS=400"))
        assertTrue(text.contains("AT_MS=500"))
        assertTrue(text.contains("EVENT_VS_CALLBACK=AFTER"))
    }

    @Test fun textAfterCallbackAndCompatibleSelectionLeaveExactEvidenceDirty() {
        replay.startOwned(0, 0)
        replay.update(0, 0, -1, -1)
        replay.textEvent(99L)
        replay.selectionEvent(0, 0, 100L)

        assertFalse(RelativeEmptyPolicy.admits(evidence.current()))
        assertTrue(evidence.current()!!.unresolvedMutation)
        assertTrue(status().contains("UNRESOLVED=YES ADMIT=NO DIRTY_REASON=TEXT_CHANGED"))
        assertTrue(status().contains("KIND=TEXT_CHANGED REASON=TEXT_SET_DIRTY"))
        assertTrue(status().contains("DIRTY_BEFORE=NO DIRTY_AFTER=YES ADMIT=NO EVENT_VS_CALLBACK=BEFORE"))
        assertTrue(status().contains("KIND=SELECTION_MATCH REASON=COMPATIBLE_NO_CHANGE"))
        assertTrue(status().contains("DIRTY_BEFORE=YES DIRTY_AFTER=YES ADMIT=NO EVENT_VS_CALLBACK=EQUAL"))
    }

    @Test fun mismatchLatchesAndNextCurrentGenerationCallbackClears() {
        replay.startOwned(0, 0)
        replay.update(0, 0, -1, -1)
        replay.selectionEvent(0, 4, 101L)
        assertFalse(RelativeEmptyPolicy.admits(evidence.current()))
        now = 102L
        replay.update(0, 0, -1, -1)

        assertTrue(RelativeEmptyPolicy.admits(evidence.current()))
        assertTrue(status().contains("KIND=SELECTION_MISMATCH REASON=MISMATCH_SET_DIRTY"))
        assertTrue(status().contains("EVENT_VS_CALLBACK=AFTER"))
        assertTrue(status().contains("KIND=INPUT_UPDATE REASON=CALLBACK_CLEARED_DIRTY"))
        assertTrue(status().contains("LAST_DIRTY_SETTER=SELECTION_MISMATCH LAST_CLEARER=INPUT_UPDATE"))
    }

    @Test fun newGenerationResetsEvidenceAndTraceEvictionIsExplicit() {
        replay.startOwned(0, 0)
        replay.update(0, 0, -1, -1)
        replay.textEvent(101L)
        replay.finish()
        replay.startOwned(0, 0, restarting = true)
        assertEquals(2, evidence.current()!!.generation)
        assertFalse(evidence.current()!!.unresolvedMutation)
        assertTrue(status().contains("GEN=2 UPDATES=0 CURRENT_SOURCE=INITIAL_ONLY"))
        repeat(129) { replay.textEvent(0L) }
        val output = status()
        assertTrue(output.contains("TRACE_ROWS=128 DROPPED=6"))
        assertEquals(128, output.lineSequence().count { it.startsWith("ROW ") })
        assertTrue(output.contains("EVENT_VS_CALLBACK=UNKNOWN"))
    }

    @Test fun externalInputCannotCreateEvidenceOrSelectionRows() {
        replay.startOther()
        replay.update(0, 0, -1, -1)
        assertNull(evidence.current())
        assertTrue(status().contains("TRACE_ROWS=1 DROPPED=0"))
        assertFalse(status().contains("KIND=INPUT_UPDATE"))
        replay.startOwned(0, 0)
        replay.interrupt()
        assertNull(evidence.current())
        assertTrue(status().contains("KIND=SERVICE_INTERRUPT REASON=EVIDENCE_CLEARED"))
    }
}
