package com.koscribe.prototype

import org.junit.Assert.assertTrue
import org.junit.Test

class RelativePrecommitTraceTest {
    @Test fun unchangedSecondReadHasNoFailureAndCompleteControlReceipt() {
        val trace = RelativePrecommitTrace(7)
        trace.beginRead()
        assertTrue(trace.beginRead())
        trace.ipcEntered(true)
        trace.ipcReturned(true)
        trace.sampleReady(true)
        val receipt = trace.summary()
        assertTrue(receipt, receipt.contains("SECOND_READ=SAMPLE_READY FIRST_SITE=NONE FIRST_REASON=NONE"))
        assertTrue(receipt, receipt.contains("CAPTURE_GEN=7 FAIL_GEN=NA"))
        assertTrue(receipt, receipt.contains("EVIDENCE=COMPLETE"))
    }

    @Test fun afterIpcNodeMismatchFreezesExactOldSessionAtFailure() {
        val trace = RelativePrecommitTrace(11)
        trace.beginRead()
        trace.beginRead()
        trace.ipcEntered(true)
        trace.ipcReturned(true)
        trace.fail("READ_AFTER_IPC", "NODE_IDENTITY",
            RelativePrecommitTrace.InputWitness(11, true, "SAME"))
        trace.fail("SERVICE_PRECOMMIT", "PROOF_RESERVE",
            RelativePrecommitTrace.InputWitness(12, true, "OTHER"))
        trace.inputStarted(11, 12, fixture = true, restarting = false)
        val receipt = trace.summary()
        assertTrue(receipt, receipt.contains("SECOND_READ=IPC_RETURNED"))
        assertTrue(receipt, receipt.contains("FIRST_SITE=READ_AFTER_IPC FIRST_REASON=NODE_IDENTITY"))
        assertTrue(receipt, receipt.contains("CAPTURE_GEN=11 FAIL_GEN=11 FAIL_STARTED=YES FAIL_INFO=SAME"))
        assertTrue(receipt, receipt.contains("OLD_SESSION=EXACT EARLY_START=NONE"))
        assertTrue(receipt, receipt.contains("EVIDENCE=COMPLETE"))
    }

    @Test fun earlyCallbackAndMissingFailureEvidenceRemainDistinctAndInconclusive() {
        val trace = RelativePrecommitTrace(3)
        trace.beginRead()
        trace.beginRead()
        trace.inputFinished(3)
        trace.inputStarted(3, 4, fixture = true, restarting = false)
        trace.ipcEntered(true)
        trace.fail("READ_IPC", "QUERY_EXCEPTION",
            RelativePrecommitTrace.InputWitness(null, null, "NA"))
        val receipt = trace.summary()
        assertTrue(receipt, receipt.contains("EARLY_START=G3_TO_4_FIXTURE_NEW EARLY_FINISH=G3"))
        assertTrue(receipt, receipt.contains("OLD_SESSION=INCONCLUSIVE"))
        assertTrue(receipt, receipt.contains("EVIDENCE=INCONCLUSIVE"))
    }
}
