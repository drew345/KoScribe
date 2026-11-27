package com.koscribe.prototype

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RelativePostcommitTraceTest {
    @Test fun nodeFailureWitnessAndLateInputCallbacksRemainDiagnosticAfterTerminalStop() {
        val trace = RelativePostcommitTrace(11)
        trace.started(24)
        trace.fail("READ_BEFORE_IPC", "NODE_IDENTITY", "NONE", 28,
            RelativePostcommitTrace.InputWitness(11, true, "SAME"))
        trace.freeze()
        trace.inputFinished(11, 36)
        trace.inputStarted(11, 12, "FIXTURE_PACKAGE", false, 41)
        trace.fail("READ_AFTER_IPC", "INPUT_GENERATION", "NONE", 45)

        val summary = trace.summary()
        assertTrue(summary, summary.contains("POSTCOMMIT_FIRST_SITE=READ_BEFORE_IPC POSTCOMMIT_FIRST_REASON=NODE_IDENTITY"))
        assertTrue(summary, summary.contains("POST_INPUT_CAPTURE_GEN=11 POST_INPUT_FAIL_GEN=11"))
        assertTrue(summary, summary.contains("POST_INPUT_FAIL_STARTED=YES POST_INPUT_FAIL_INFO=SAME"))
        assertTrue(summary, summary.contains("POST_INPUT_FIRST_FINISH=G11_D36_AFTER_F8"))
        assertTrue(summary, summary.contains("POST_INPUT_FIRST_START=G11_TO_12_FIXTURE_PACKAGE_NEW_D41_AFTER_F13"))
    }

    @Test fun callbacksBeforeFailureAndAfterBoundDoNotChangeFirstReceipt() {
        val trace = RelativePostcommitTrace(7)
        trace.inputStarted(7, 8, "FIXTURE_PACKAGE", true, 12)
        trace.fail("EVENT_BEFORE_SOURCE", "NODE_IDENTITY", "TEXT_CHANGED", 18,
            RelativePostcommitTrace.InputWitness(8, true, "OTHER"))
        trace.freeze()
        trace.inputStarted(8, 9, "FIXTURE_PACKAGE", false, 25)
        trace.inputFinished(8, 5001)

        val summary = trace.summary()
        assertTrue(summary, summary.contains("POST_INPUT_FAIL_GEN=8"))
        assertTrue(summary, summary.contains("POST_INPUT_FIRST_START=G7_TO_8_FIXTURE_PACKAGE_RESTART_D12_BEFORE_F6"))
        assertTrue(summary, summary.contains("POST_INPUT_FIRST_FINISH=NA"))
    }

    @Test fun firstFailureWinsAcrossReadAndEventAndTerminalSnapshotDiscardsLateUpdates() {
        val trace = RelativePostcommitTrace()
        trace.started(2)
        trace.ipc("ENTERED", 3)
        trace.fail("EVENT_BEFORE_SOURCE", "NODE_CLASS", "TEXT_CHANGED", 4)
        trace.ipc("RETURNED", 9)
        assertTrue(trace.summary().contains("POSTCOMMIT_FIRST_REASON=NODE_CLASS"))
        assertTrue(trace.summary().contains("POSTREAD_IPC=RETURNED POSTREAD_IPC_MS=9"))
        assertTrue(trace.summary().contains("POSTREAD_MAIN=NONE"))
        trace.fail("READ_AFTER_IPC", "INPUT_GENERATION", "NONE", 10)
        val terminal = trace.freeze()
        trace.classified("EXACT", 11)
        trace.ipc("NULL", 12)
        trace.started(13)
        trace.fail("DIRECT", "ROOT_IDENTITY", "NONE", 14)
        assertEquals(terminal, trace.summary())
        assertTrue(terminal.contains("POSTCOMMIT_FIRST_SITE=EVENT_BEFORE_SOURCE"))
        assertTrue(terminal.contains("POSTCOMMIT_FIRST_MS=4"))
        assertTrue(terminal.contains("POSTREAD_POLL=1"))
        assertEquals("NONE", trace.lastPostRead())
    }

    @Test fun terminalWhileReadIpcEnteredDiscardsLateReturnAndClassification() {
        val trace = RelativePostcommitTrace()
        trace.started(2)
        trace.ipc("ENTERED", 3)
        trace.fail("EVENT_BEFORE_SOURCE", "NODE_CLASS", "TEXT_CHANGED", 4)
        val terminal = trace.freeze()
        trace.ipc("RETURNED", 88)
        trace.classified("EXACT", 89)
        assertEquals(terminal, trace.summary())
        assertTrue(terminal.contains("POSTREAD_IPC=ENTERED POSTREAD_IPC_MS=3"))
        assertTrue(terminal.contains("POSTREAD_MAIN=NONE"))
        assertEquals("NONE", trace.lastPostRead())
    }

    @Test fun nextPollDistinguishesInFlightReadFromPriorClassification() {
        val trace = RelativePostcommitTrace()
        trace.started(1)
        trace.ipc("RETURNED", 2)
        trace.classified("UNCHANGED_EMPTY", 3)
        trace.started(120)
        assertEquals("UNCHANGED_EMPTY", trace.lastPostRead())
        assertTrue(trace.summary().contains("POSTREAD_POLL=2 POSTREAD_IPC=BEFORE_IPC"))
        assertTrue(trace.summary().contains("POSTREAD_MAIN=NONE POSTREAD_MAIN_MS=NA"))
        trace.ipc("ENTERED", 121)
        assertTrue(trace.summary().contains("POSTREAD_IPC=ENTERED POSTREAD_IPC_MS=121"))
    }

    @Test fun nextAttemptHasIndependentFirstFailureAndNoEditorPayload() {
        val old = RelativePostcommitTrace()
        old.fail("READ_IPC", "QUERY_EXCEPTION", "NONE", 8)
        old.freeze()
        val fresh = RelativePostcommitTrace()
        fresh.fail("DIRECT_BINDING", "INPUT_INFO_INSTANCE", "NONE", 1)
        assertTrue(old.summary().contains("POSTCOMMIT_FIRST_REASON=QUERY_EXCEPTION"))
        assertTrue(fresh.summary().contains("POSTCOMMIT_FIRST_REASON=INPUT_INFO_INSTANCE"))
        assertFalse(fresh.summary().contains("QUERY_EXCEPTION"))
        assertFalse(fresh.summary().contains("example message"))
    }
}
