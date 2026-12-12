package com.koscribe.prototype

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ManualInsertTraceTest {
    @Test fun onlyAnUnobservedOrdinaryTapCanSelectTheFocusedEmptyPath() {
        val trace = ManualInsertTrace()
        fun start(route: ManualInsertTrace.Route = ManualInsertTrace.Route.ORDINARY) =
            trace.begin().apply {
                route(route)
                stage(ManualInsertTrace.Stage.INITIAL)
            }
        val empty = start()
        empty.focusedEmpty()
        empty.observation("READY")
        empty.deferredContentChange()
        empty.finish(ManualInsertTrace.Outcome.REFUSED, "TARGET_CHANGED")
        assertTrue(empty.snapshot().code().contains("ROUTE=FOCUSED_EMPTY"))
        assertTrue(empty.snapshot().contentDeferred)
        assertEquals(ManualInsertTrace.Commit.NO, empty.snapshot().commit)
        for (code in listOf("READY", "NODE_EDITOR_MISMATCH_FOCUS_EDITOR_TYPE")) {
            val ordinary = start()
            ordinary.observation(code)
            ordinary.focusedEmpty()
            assertEquals(ManualInsertTrace.Route.ORDINARY, ordinary.snapshot().route)
        }
        val reviewed = start(ManualInsertTrace.Route.REVIEWED)
        reviewed.focusedEmpty()
        assertEquals(ManualInsertTrace.Route.REVIEWED, reviewed.snapshot().route)
    }

    @Test fun deferredContentMarkerIsPerTapAndPreservesTheFirstActualFailure() {
        val trace = ManualInsertTrace()
        val attempt = trace.begin()
        attempt.route(ManualInsertTrace.Route.ORDINARY)
        attempt.stage(ManualInsertTrace.Stage.INITIAL)
        attempt.observation("READY")
        attempt.deferredContentChange()
        assertEquals("NONE", attempt.snapshot().first)
        attempt.stage(ManualInsertTrace.Stage.FINAL_PRECOMMIT)
        attempt.failure("GUARD_CONTEXT_CHANGED")
        attempt.finish(ManualInsertTrace.Outcome.REFUSED)
        assertEquals("FINAL_PRECOMMIT_GUARD_CONTEXT_CHANGED", attempt.snapshot().first)
        assertTrue(trace.diagnostics().contains("COMMIT=NO OUTCOME=REFUSED CONTENT=DEFERRED"))

        val other = trace.begin()
        other.route(ManualInsertTrace.Route.ORDINARY)
        other.stage(ManualInsertTrace.Stage.INITIAL)
        other.failure("EVENT_TARGET_TEXT_CHANGED")
        other.deferredContentChange()
        other.finish(ManualInsertTrace.Outcome.REFUSED)
        assertFalse(other.snapshot().contentDeferred)
    }

    @Test fun existingEditorMismatchFlagsBecomeFixedTapCategories() {
        assertEquals("NODE_EDITOR_MISMATCH_ROOT_WINDOW",
            ManualInsertTrace.mismatchCode("ROOT_WINDOW_0_PACKAGE_1"))
        assertEquals("NODE_EDITOR_MISMATCH_ROOT_PACKAGE",
            ManualInsertTrace.mismatchCode("ROOT_WINDOW_1_PACKAGE_0"))
        assertEquals("NODE_EDITOR_MISMATCH_FOCUS_NOT_FOCUSED",
            ManualInsertTrace.mismatchCode("FOCUS_FOCUSED_0_EDITABLE_0_PACKAGE_1"))
        assertEquals("NODE_EDITOR_MISMATCH_FOCUS_NOT_EDITABLE",
            ManualInsertTrace.mismatchCode("FOCUS_FOCUSED_1_EDITABLE_0_PACKAGE_1"))
        assertEquals("NODE_EDITOR_MISMATCH_FOCUS_PACKAGE",
            ManualInsertTrace.mismatchCode("FOCUS_FOCUSED_1_EDITABLE_1_PACKAGE_0"))
        assertEquals("NODE_EDITOR_MISMATCH_FOCUS_EDITOR_TYPE",
            ManualInsertTrace.mismatchCode("FOCUS_EDITOR_WINDOW_1_TYPE_XOR_00200000"))
        assertEquals("NODE_EDITOR_MISMATCH_OTHER_MISMATCH",
            ManualInsertTrace.mismatchCode("SECRET_FIELD_VALUE"))
    }

    @Test fun manualReceiptKeepsInitialFinalAndConfirmedCommitDistinct() {
        val trace = ManualInsertTrace()
        val attempt = trace.begin()
        attempt.route(ManualInsertTrace.Route.ORDINARY)
        attempt.stage(ManualInsertTrace.Stage.INITIAL)
        attempt.observation("READY")
        attempt.stage(ManualInsertTrace.Stage.FINAL_PRECOMMIT)
        attempt.observation("READY")
        attempt.requested()
        attempt.stage(ManualInsertTrace.Stage.POSTCOMMIT)
        attempt.finish(ManualInsertTrace.Outcome.CONFIRMED)

        assertEquals("MANUAL_INSERT_V1 A1 ROUTE=ORDINARY STAGE=POSTCOMMIT INITIAL=READY FINAL=READY " +
            "FIRST=NONE COMMIT=REQUESTED OUTCOME=CONFIRMED", attempt.snapshot().code())
        assertTrue(trace.diagnostics().contains("Manual insert receipt latest: ${attempt.snapshot().code()}"))
    }

    @Test fun firstFailureAndTerminalSnapshotSurviveLateCallbacksAndAnotherAttempt() {
        val trace = ManualInsertTrace()
        val first = trace.begin()
        first.route(ManualInsertTrace.Route.REVIEWED)
        first.stage(ManualInsertTrace.Stage.INITIAL)
        first.observation("READY")
        first.stage(ManualInsertTrace.Stage.FINAL_PRECOMMIT)
        first.failure("INPUT_STARTED")
        first.observation("NODE_EDITOR_MISMATCH_MANUAL_SESSION_AFTER_READ")
        first.finish(ManualInsertTrace.Outcome.REFUSED, "TARGET_CHANGED")
        val terminal = first.snapshot()
        first.requested()
        first.finish(ManualInsertTrace.Outcome.CONFIRMED)
        assertEquals(terminal, first.snapshot())
        assertEquals("FINAL_PRECOMMIT_INPUT_STARTED", terminal.first)
        assertEquals("NODE_EDITOR_MISMATCH_MANUAL_SESSION_AFTER_READ", terminal.final)
        assertEquals(ManualInsertTrace.Commit.NO, terminal.commit)

        val second = trace.begin()
        second.route(ManualInsertTrace.Route.ORDINARY)
        second.stage(ManualInsertTrace.Stage.INITIAL)
        second.observation("READY")
        second.finish(ManualInsertTrace.Outcome.CANCELLED, "DRAFT_ENDED")
        assertEquals(terminal, first.snapshot())
        assertTrue(trace.diagnostics().contains("A2 ROUTE=ORDINARY STAGE=INITIAL"))
        assertTrue(trace.diagnostics().contains("A1 ROUTE=REVIEWED STAGE=FINAL_PRECOMMIT"))
    }

    @Test fun boundedHistoryAndUnexpectedCodesCannotExposeRawValuesOrThrow() {
        val trace = ManualInsertTrace(limit = 2)
        val original = trace.begin()
        original.failure("SECRET_FIELD_VALUE")
        assertEquals("ENTRY_OTHER", original.snapshot().first)
        val second = trace.begin()
        val third = trace.begin() // Closes the oldest active receipt before allocating another.
        assertEquals(ManualInsertTrace.Outcome.CANCELLED, original.snapshot().outcome)
        second.finish(ManualInsertTrace.Outcome.REFUSED, "SECOND_REFUSAL")
        third.finish(ManualInsertTrace.Outcome.UNCERTAIN, "THIRD_UNCERTAIN")
        val dump = trace.diagnostics()
        assertFalse(dump.contains("SECRET_FIELD_VALUE"))
        assertFalse(dump.contains("A1 ROUTE="))
        assertTrue(dump.contains("A2 ROUTE="))
        assertTrue(dump.contains("A3 ROUTE="))
    }

    @Test fun latestReceiptFollowsTapOrderEvenWhenOlderAttemptFinishesLater() {
        val trace = ManualInsertTrace(limit = 2)
        val older = trace.begin()
        val newer = trace.begin()
        newer.finish(ManualInsertTrace.Outcome.REFUSED, "ENTRY_NOT_READY")
        older.finish(ManualInsertTrace.Outcome.CANCELLED, "DRAFT_ENDED")
        assertTrue(trace.diagnostics().contains("Manual insert receipt latest: MANUAL_INSERT_V1 A2 "))
        assertTrue(trace.diagnostics().contains("A1 ROUTE=UNRESOLVED STAGE=ENTRY"))
    }

    @Test fun cleanupAfterWriteRequestIsTerminalUncertain() {
        val trace = ManualInsertTrace()
        val attempt = trace.begin()
        attempt.route(ManualInsertTrace.Route.REVIEWED)
        attempt.stage(ManualInsertTrace.Stage.INITIAL)
        attempt.observation("READY")
        attempt.stage(ManualInsertTrace.Stage.FINAL_PRECOMMIT)
        attempt.observation("READY")
        attempt.requested()
        attempt.finish(ManualInsertTrace.Outcome.CANCELLED, "DRAFT_ENDED")

        assertEquals(ManualInsertTrace.Commit.REQUESTED, attempt.snapshot().commit)
        assertEquals(ManualInsertTrace.Outcome.UNCERTAIN, attempt.snapshot().outcome)
        assertTrue(trace.diagnostics().contains("OUTCOME=UNCERTAIN"))
        attempt.finish(ManualInsertTrace.Outcome.CONFIRMED)
        assertEquals(ManualInsertTrace.Outcome.UNCERTAIN, attempt.snapshot().outcome)
    }
}
