package com.koscribe.prototype

import org.junit.Assert.*
import org.junit.Test

class RelativeEmptyPolicyTest {
    private val empty = RelativeEmptyPolicy.Sample("", -1, 0, 0, false)
    private val absoluteEmpty = empty.copy(offset = 0)
    private val saved = "  고친 문장🙂  "
    private fun evidence() = RelativeEmptyPolicy.Evidence().apply { start(1, 0, 0) }
    private fun attempt(e: RelativeEmptyPolicy.Evidence, first: RelativeEmptyPolicy.Sample = empty): RelativeEmptyPolicy.Attempt =
        RelativeEmptyPolicy.Attempt(e.current()!!, saved, 100).also { assertTrue(it.captureFirst(first, 101)) }
    private fun exact(composing: Boolean = false) = RelativeEmptyPolicy.Sample(saved, -1, saved.length, saved.length, composing)
    private fun absoluteExact() = exact().copy(offset = 0)
    private fun delivered(e: RelativeEmptyPolicy.Evidence, start: Int = saved.length, end: Int = start,
        candidateStart: Int = -1, candidateEnd: Int = -1) = e.update(1, start, end, candidateStart, candidateEnd)
    private fun dispatched(e: RelativeEmptyPolicy.Evidence) = attempt(e).also {
        assertTrue(it.reserve(e.current(), empty, 102))
        assertTrue(it.commitDispatched(103))
    }
    private fun absoluteAttempt(e: RelativeEmptyPolicy.Evidence) =
        RelativeEmptyPolicy.Attempt(e.current()!!, saved, 100, allowAbsoluteZero = true).also {
            assertTrue(it.captureFirst(absoluteEmpty, 101))
        }
    private fun absoluteDispatched(e: RelativeEmptyPolicy.Evidence) = absoluteAttempt(e).also {
        assertTrue(it.reserve(e.current(), absoluteEmpty, 102))
        assertTrue(it.commitDispatched(103))
    }
    private fun expectedEvent(proof: RelativeEmptyPolicy.Attempt, eventTime: Long = 104,
        receipt: Long = 105, now: Long = 105, binding: RelativeEmptyPolicy.EventBinding = RelativeEmptyPolicy.EventBinding.MATCH,
        generation: Int = 1, start: Int = saved.length, end: Int = start, count: Int = saved.length) =
        proof.selectionEvent(binding, generation, eventTime, receipt, now, start, end, count)

    @Test fun absoluteZeroOptInPinsTheFirstOffsetThroughReserveAndPostread() {
        val e = evidence()
        val proof = absoluteAttempt(e)
        assertEquals(RelativeEmptyPolicy.PostRead.UNCHANGED_EMPTY,
            proof.classifyPostRead(absoluteEmpty))
        assertEquals(RelativeEmptyPolicy.PostRead.EXACT,
            proof.classifyPostRead(absoluteExact()))
        assertEquals(RelativeEmptyPolicy.PostRead.OTHER, proof.classifyPostRead(empty))
        assertEquals(RelativeEmptyPolicy.PostRead.OTHER, proof.classifyPostRead(exact()))
        assertTrue(proof.reserve(e.current(), absoluteEmpty, 102))
        assertEquals(RelativeEmptyPolicy.Verdict.PENDING,
            proof.verdict(e.current(), absoluteExact(), 103, allowExactRead = true))
        assertTrue(proof.commitDispatched(104))
        assertEquals(RelativeEmptyPolicy.Verdict.CONFIRMED,
            proof.verdict(e.current(), absoluteExact(), 105, allowExactRead = true))
        assertEquals(RelativeEmptyPolicy.ConfirmationSource.EXACT_READ, proof.confirmationSource)
        assertFalse(proof.reserve(e.current(), absoluteEmpty, 106))
        assertFalse(proof.commitDispatched(106))
    }

    @Test fun defaultAndOptInAttemptsNeverMixFirstAndSecondOffsets() {
        val e = evidence()
        val defaultProof = RelativeEmptyPolicy.Attempt(e.current()!!, saved, 100)
        assertFalse(defaultProof.captureFirst(absoluteEmpty, 101))
        assertFalse(defaultProof.captureFirst(empty, 102))
        assertFalse(defaultProof.reserve(e.current(), empty, 103))
        val absoluteFirst = absoluteAttempt(e)
        assertFalse(absoluteFirst.reserve(e.current(), empty, 102))
        assertFalse(absoluteFirst.reserve(e.current(), absoluteEmpty, 103))
        val relativeFirst = RelativeEmptyPolicy.Attempt(e.current()!!, saved, 100,
            allowAbsoluteZero = true)
        assertTrue(relativeFirst.captureFirst(empty, 101))
        assertFalse(relativeFirst.reserve(e.current(), absoluteEmpty, 102))
        assertFalse(relativeFirst.reserve(e.current(), empty, 103))
    }

    @Test fun absoluteOptInStillRefusesNonemptySelectedComposingAndOtherOffsets() {
        val e = evidence()
        for (bad in listOf(absoluteEmpty.copy(text = "x"),
            absoluteEmpty.copy(start = 0, end = 1), absoluteEmpty.copy(composing = true),
            absoluteEmpty.copy(offset = 1))) {
            val proof = RelativeEmptyPolicy.Attempt(e.current()!!, saved, 100,
                allowAbsoluteZero = true)
            assertFalse(proof.captureFirst(bad, 101))
            assertFalse(proof.reserve(e.current(), absoluteEmpty, 102))
        }
        val proof = absoluteAttempt(e)
        assertFalse(proof.reserve(e.current(), absoluteEmpty.copy(text = "x"), 102))
        assertFalse(proof.reserve(e.current(), absoluteEmpty, 103))
    }

    @Test fun absolutePostreadRejectsMixedChangedAndContradictoryEvidenceTerminally() {
        val mixedEvidence = evidence()
        val mixed = absoluteDispatched(mixedEvidence)
        assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN,
            mixed.verdict(mixedEvidence.current(), exact(), 105, allowExactRead = true))
        assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN,
            mixed.verdict(mixedEvidence.current(), absoluteExact(), 106, allowExactRead = true))

        val changedEvidence = evidence()
        val changed = absoluteDispatched(changedEvidence)
        delivered(changedEvidence, 0, 0)
        assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN,
            changed.verdict(changedEvidence.current(), absoluteExact(), 105,
                allowExactRead = true))

        val contradictoryEvidence = evidence()
        val contradictory = absoluteDispatched(contradictoryEvidence)
        assertFalse(expectedEvent(contradictory, count = saved.length + 1))
        assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN,
            contradictory.verdict(contradictoryEvidence.current(), absoluteExact(), 106,
                allowExactRead = true))

        val endedEvidence = evidence()
        val ended = absoluteDispatched(endedEvidence)
        ended.end()
        assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN,
            ended.verdict(endedEvidence.current(), absoluteExact(), 105, allowExactRead = true))
    }

    @Test fun absoluteBoundWitnessConfirmsButStaleWitnessAndStaleTextDoNot() {
        val boundEvidence = evidence()
        val bound = absoluteDispatched(boundEvidence)
        assertTrue(expectedEvent(bound))
        val ticket = bound.postReadWitness(106)
        assertNotNull(ticket)
        assertEquals(RelativeEmptyPolicy.Verdict.CONFIRMED,
            bound.verdict(boundEvidence.current(), absoluteExact(), 107, ticket))
        assertEquals(RelativeEmptyPolicy.ConfirmationSource.SELECTION_EVENT,
            bound.confirmationSource)

        val staleEvidence = evidence()
        val stale = absoluteDispatched(staleEvidence)
        assertTrue(expectedEvent(stale, eventTime = 102))
        assertNull(stale.postReadWitness(106))
        assertEquals(RelativeEmptyPolicy.Verdict.PENDING,
            stale.verdict(staleEvidence.current(), absoluteExact(), 107))
        assertEquals(RelativeEmptyPolicy.PostRead.OTHER,
            stale.classifyPostRead(absoluteExact().copy(text = saved + "stale")))
        assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN,
            stale.verdict(staleEvidence.current(), absoluteExact().copy(text = saved + "stale"), 108))
        assertEquals(RelativeEmptyPolicy.ConfirmationSource.NONE, stale.confirmationSource)
    }

    @Test fun reviewedExactReadConfirmsOnlyAfterDispatchWithoutNewCallback() {
        val e = evidence()
        val proof = attempt(e)
        assertTrue(proof.reserve(e.current(), empty, 102))
        assertEquals(RelativeEmptyPolicy.Verdict.PENDING,
            proof.verdict(e.current(), exact(), 103, allowExactRead = true))
        assertTrue(proof.commitDispatched(104))
        assertEquals(RelativeEmptyPolicy.Verdict.CONFIRMED,
            proof.verdict(e.current(), exact(), 105, allowExactRead = true))
        assertEquals(RelativeEmptyPolicy.ConfirmationSource.EXACT_READ, proof.confirmationSource)
        assertFalse(proof.commitDispatched(106))
        assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN,
            proof.verdict(e.current(), exact(), 107, allowExactRead = true))
    }

    @Test fun reviewedExactReadRefusesContradictionMissingAndExpiredSamples() {
        val e = evidence()
        val wrongSelection = dispatched(e)
        delivered(e, 0, 0)
        assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN,
            wrongSelection.verdict(e.current(), exact(), 105, allowExactRead = true))
        assertEquals(RelativeEmptyPolicy.ConfirmationSource.NONE, wrongSelection.confirmationSource)

        for (sample in listOf(null, empty, exact().copy(text = saved + "X"),
            exact().copy(start = 0, end = 0), exact().copy(end = saved.length + 1))) {
            val fresh = evidence()
            val proof = dispatched(fresh)
            val verdict = proof.verdict(fresh.current(), sample, 105, allowExactRead = true)
            assertFalse("sample=$sample", verdict == RelativeEmptyPolicy.Verdict.CONFIRMED)
            assertEquals(RelativeEmptyPolicy.ConfirmationSource.NONE, proof.confirmationSource)
        }
        val lateEvidence = evidence()
        val expired = dispatched(lateEvidence)
        assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN,
            expired.verdict(lateEvidence.current(), exact(), 3102, allowExactRead = true))
    }

    @Test fun reviewedExactReadCannotReviveEndedOrIdentityContradictedAttempt() {
        val e = evidence()
        val ended = dispatched(e)
        ended.end()
        assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN,
            ended.verdict(e.current(), exact(), 105, allowExactRead = true))
        val changed = dispatched(e)
        assertFalse(changed.selectionEvent(RelativeEmptyPolicy.EventBinding.TARGET_CHANGED,
            1, 104, 105, 105, saved.length, saved.length, saved.length))
        assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN,
            changed.verdict(e.current(), exact(), 106, allowExactRead = true))
    }

    @Test fun boundSelectionEventAndLaterExactReadConfirmWithoutRelabelingInitialComposition() {
        val e = evidence()
        val proof = dispatched(e)
        e.textChanged() // Expected commit notifications do not change initial metadata into a callback.
        assertTrue(expectedEvent(proof))
        val ticket = proof.postReadWitness(106)
        assertNotNull(ticket)
        assertEquals(RelativeEmptyPolicy.Source.INITIAL_ONLY, e.current()!!.source)
        assertEquals(RelativeEmptyPolicy.Composition.UNKNOWN, e.current()!!.composition)
        assertEquals(RelativeEmptyPolicy.Verdict.CONFIRMED, proof.verdict(e.current(), exact(), 107, ticket))
        assertEquals(RelativeEmptyPolicy.ConfirmationSource.SELECTION_EVENT, proof.confirmationSource)
        assertFalse(proof.commitDispatched(108))
        assertFalse(proof.reserve(e.current(), empty, 108))
    }

    @Test fun oldExactReadAndSupersededWitnessCannotSupplyLaterEventProof() {
        val e = evidence()
        val proof = dispatched(e)
        val beforeEvent = proof.postReadWitness(104)
        assertNull(beforeEvent)
        assertTrue(expectedEvent(proof))
        assertEquals(RelativeEmptyPolicy.Verdict.PENDING, proof.verdict(e.current(), exact(), 106, beforeEvent))
        val oldTicket = proof.postReadWitness(106)
        assertTrue(expectedEvent(proof, eventTime = 107, receipt = 108, now = 108))
        assertEquals(RelativeEmptyPolicy.Verdict.PENDING, proof.verdict(e.current(), exact(), 109, oldTicket))
        val freshTicket = proof.postReadWitness(110)
        assertEquals(RelativeEmptyPolicy.Verdict.CONFIRMED, proof.verdict(e.current(), exact(), 111, freshTicket))
    }

    @Test fun staleSameTickFutureAndUnboundSelectionEventsCannotConfirmAnExactFallback() {
        data class Rejection(val time: Long, val receipt: Long, val now: Long,
            val binding: RelativeEmptyPolicy.EventBinding, val reason: RelativeEmptyPolicy.EventWitness)
        val match = RelativeEmptyPolicy.EventBinding.MATCH
        for (case in listOf(
            Rejection(102, 105, 105, match, RelativeEmptyPolicy.EventWitness.STALE),
            Rejection(103, 105, 105, match, RelativeEmptyPolicy.EventWitness.SAME_TICK),
            Rejection(106, 105, 105, match, RelativeEmptyPolicy.EventWitness.FUTURE),
            Rejection(104, 106, 105, match, RelativeEmptyPolicy.EventWitness.FUTURE),
            Rejection(104, 105, 105, RelativeEmptyPolicy.EventBinding.NO_SOURCE, RelativeEmptyPolicy.EventWitness.NO_SOURCE),
            Rejection(104, 105, 105, RelativeEmptyPolicy.EventBinding.OTHER_SOURCE, RelativeEmptyPolicy.EventWitness.OTHER_SOURCE))) {
            val e = evidence()
            val proof = dispatched(e)
            assertTrue(expectedEvent(proof, case.time, case.receipt, case.now, case.binding))
            assertEquals(case.reason, proof.eventWitness)
            assertNull(proof.postReadWitness(106))
            assertEquals(RelativeEmptyPolicy.Verdict.PENDING, proof.verdict(e.current(), exact(), 107))
            assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN, proof.verdict(e.current(), exact(), 3102))
            assertFalse(expectedEvent(proof, eventTime = 3103, receipt = 3104, now = 3104))
        }
    }

    @Test fun changedGenerationOrLiveFrameEndsEventAttemptBeforeAnyLaterMatchingSnapshot() {
        for ((binding, generation) in listOf(RelativeEmptyPolicy.EventBinding.TARGET_CHANGED to 1,
            RelativeEmptyPolicy.EventBinding.MATCH to 2)) {
            val e = evidence()
            val proof = dispatched(e)
            assertFalse(expectedEvent(proof, binding = binding, generation = generation))
            assertEquals(RelativeEmptyPolicy.EventWitness.IDENTITY_CHANGED, proof.eventWitness)
            assertFalse(expectedEvent(proof))
            delivered(e)
            assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN, proof.verdict(e.current(), exact(), 107))
        }
    }

    @Test fun hiddenSelectedSuffixAndWrongLengthCannotUseApparentExactRelativeText() {
        for ((start, end, count) in listOf(Triple(saved.length, saved.length + 1, saved.length + 1),
            Triple(saved.length, saved.length, saved.length + 1), Triple(0, 0, saved.length),
            Triple(-1, -1, saved.length))) {
            val e = evidence()
            val proof = dispatched(e)
            assertFalse(expectedEvent(proof, start = start, end = end, count = count))
            assertEquals(RelativeEmptyPolicy.EventWitness.CONTRADICTORY, proof.eventWitness)
            assertFalse(expectedEvent(proof))
            assertEquals(RelativeEmptyPolicy.PostRead.EXACT, RelativeEmptyPolicy.classifyPostRead(saved, exact()))
            assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN, proof.verdict(e.current(), exact(), 107))
        }
    }

    @Test fun queuedContradictionsAfterReadTicketPreventBothConfirmationSources() {
        for (mutation in listOf("SELECTION", "TEXT", "CALLBACK", "END")) {
            val e = evidence()
            val proof = dispatched(e)
            assertTrue(expectedEvent(proof))
            val ticket = proof.postReadWitness(106)
            val read = exact()
            when (mutation) {
                "SELECTION" -> assertFalse(expectedEvent(proof, eventTime = 107, receipt = 108, now = 108,
                    start = saved.length, end = saved.length + 1, count = saved.length + 1))
                "TEXT" -> assertFalse(proof.textEvent(RelativeEmptyPolicy.EventBinding.MATCH))
                "CALLBACK" -> { delivered(e, 0, saved.length); assertFalse(proof.selectionChanged(e.current())) }
                "END" -> proof.end()
            }
            delivered(e) // A later good callback must not revive the attempted write.
            assertFalse(proof.selectionChanged(e.current()))
            assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN, proof.verdict(e.current(), read, 109, ticket))
            assertEquals(RelativeEmptyPolicy.ConfirmationSource.NONE, proof.confirmationSource)
        }
    }

    @Test fun unknownSourceRevokesWitnessAndDeadlinesDoNotWaitForEventProof() {
        val e = evidence()
        val proof = dispatched(e)
        assertTrue(expectedEvent(proof))
        val ticket = proof.postReadWitness(106)
        assertTrue(proof.textEvent(RelativeEmptyPolicy.EventBinding.NO_SOURCE))
        assertEquals(RelativeEmptyPolicy.Verdict.PENDING, proof.verdict(e.current(), exact(), 107, ticket))
        assertFalse(expectedEvent(proof, eventTime = 3101, receipt = 3102, now = 3102))
        assertEquals(RelativeEmptyPolicy.EventWitness.EXPIRED, proof.eventWitness)
        assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN, proof.verdict(e.current(), exact(), 3103, ticket))
    }

    @Test fun callbackRouteStillRequiresItsOwnNewSelectionAndUsesCallbackProvenance() {
        val e = evidence()
        val proof = dispatched(e)
        assertTrue(expectedEvent(proof, binding = RelativeEmptyPolicy.EventBinding.NO_SOURCE))
        delivered(e)
        assertEquals(RelativeEmptyPolicy.Verdict.CONFIRMED, proof.verdict(e.current(), exact(true), 107))
        assertEquals(RelativeEmptyPolicy.ConfirmationSource.CALLBACK, proof.confirmationSource)
    }

    @Test fun acceptedEventCannotRescueMissingEmptyOrMismatchedFreshReadback() {
        for (sample in listOf(null, empty, exact().copy(text = saved + "X"),
            exact().copy(start = 0, end = 0), exact().copy(offset = 0))) {
            val e = evidence()
            val proof = dispatched(e)
            assertTrue(expectedEvent(proof))
            val ticket = proof.postReadWitness(106)
            assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN, proof.verdict(e.current(), sample, 107, ticket))
            assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN, proof.verdict(e.current(), exact(), 108, ticket))
        }
    }

    @Test fun postReadDiagnosticDistinguishesObservedShapesWithoutGrantingConfirmation() {
        assertEquals(RelativeEmptyPolicy.PostRead.UNAVAILABLE, RelativeEmptyPolicy.classifyPostRead(saved, null))
        assertEquals(RelativeEmptyPolicy.PostRead.UNCHANGED_EMPTY, RelativeEmptyPolicy.classifyPostRead(saved, empty))
        assertEquals(RelativeEmptyPolicy.PostRead.EXACT, RelativeEmptyPolicy.classifyPostRead(saved, exact()))
        assertEquals(RelativeEmptyPolicy.PostRead.EXACT, RelativeEmptyPolicy.classifyPostRead(saved, exact(true)))
        for (other in listOf(exact().copy(text = saved + "X"), exact().copy(start = 0, end = 0),
            exact().copy(offset = -2), empty.copy(composing = true)))
            assertEquals(RelativeEmptyPolicy.PostRead.OTHER, RelativeEmptyPolicy.classifyPostRead(saved, other))

        // Actual saved+X with X selected can yield this same apparent exact sample when
        // getSelectedText returns null. Classification must not replace independent selection proof.
        val e = evidence()
        val proof = attempt(e)
        assertTrue(proof.reserve(e.current(), empty, 102))
        val misleadingFallback = RelativeEmptyPolicy.Sample(saved, -1, saved.length, saved.length, false)
        assertEquals(RelativeEmptyPolicy.PostRead.EXACT, RelativeEmptyPolicy.classifyPostRead(saved, misleadingFallback))
        assertEquals(RelativeEmptyPolicy.Verdict.PENDING, proof.verdict(e.current(), misleadingFallback, 103))
        delivered(e, saved.length, saved.length + 1)
        assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN, proof.verdict(e.current(), misleadingFallback, 104))
    }

    @Test fun untouchedFreshInitialEmptyNeedsTwoReadsThenANewerCallbackAndExactSavedPayload() {
        val e = evidence()
        val initial = e.current()!!
        assertEquals(RelativeEmptyPolicy.Source.INITIAL_ONLY, initial.source)
        assertEquals(RelativeEmptyPolicy.Composition.UNKNOWN, initial.composition)
        val proof = attempt(e)
        assertTrue(proof.reserve(e.current(), empty, 102))
        assertEquals(RelativeEmptyPolicy.Source.INITIAL_ONLY, proof.admissionSource)
        assertEquals(RelativeEmptyPolicy.Verdict.PENDING, proof.verdict(e.current(), exact(), 103))
        delivered(e)
        assertTrue(proof.selectionChanged(e.current()))
        assertEquals(RelativeEmptyPolicy.Verdict.CONFIRMED, proof.verdict(e.current(), exact(), 104))
        assertEquals(saved, proof.result)
        assertFalse(proof.reserve(e.current(), empty, 105))
    }

    @Test fun callbackClearedEmptyAndRedundantMatchingCallbacksAreAllowed() {
        val e = evidence()
        e.update(1, 4, 4, 0, 4)
        e.update(1, 0, 4, -1, -1)
        e.update(1, 0, 0, -1, -1)
        val proof = attempt(e)
        e.update(1, 0, 0, -1, -1)
        assertTrue(proof.selectionChanged(e.current()))
        assertTrue(proof.reserve(e.current(), empty, 102))
        assertEquals(RelativeEmptyPolicy.Source.CALLBACK_CURRENT_GEN, proof.admissionSource)
        assertEquals(RelativeEmptyPolicy.Verdict.PENDING, proof.verdict(e.current(), empty, 103))
        delivered(e)
        assertEquals(RelativeEmptyPolicy.Verdict.CONFIRMED, proof.verdict(e.current(), exact(), 104))
    }

    @Test fun initialCanBeCorroboratedByMatchingCallbackWithoutReusingItsOldUpdateCounter() {
        val e = evidence()
        val proof = attempt(e)
        e.update(1, 0, 0, -1, -1)
        assertTrue(proof.selectionChanged(e.current()))
        assertTrue(proof.reserve(e.current(), empty, 102))
        assertEquals(RelativeEmptyPolicy.Source.CALLBACK_CURRENT_GEN, proof.admissionSource)
        assertEquals(RelativeEmptyPolicy.Verdict.PENDING, proof.verdict(e.current(), exact(), 103))
    }

    @Test fun selectedNullFallbackUnknownPartialAndNonzeroInitialCannotAdmit() {
        for ((start, end) in listOf(0 to 4, 4 to 0, -1 to -1, -1 to 0, 4 to 4)) {
            val e = RelativeEmptyPolicy.Evidence().apply { start(1, start, end) }
            assertFalse(RelativeEmptyPolicy.admits(e.current()))
            val proof = RelativeEmptyPolicy.Attempt(e.current()!!, saved, 100)
            assertFalse(proof.captureFirst(empty, 101)) // Default null-selected fallback still says empty0/0.
            assertFalse(proof.reserve(e.current(), empty, 102))
        }
    }

    @Test fun firstAndSecondReadAreBothRequiredAndNoNonemptyOrMalformedContextIsAccepted() {
        val e = evidence()
        val noFirst = RelativeEmptyPolicy.Attempt(e.current()!!, saved, 100)
        assertFalse(noFirst.reserve(e.current(), empty, 101))
        for (bad in listOf(empty.copy(text = "existing"), empty.copy(offset = 0), empty.copy(offset = -2),
            empty.copy(start = -1, end = -1), empty.copy(end = 1), empty.copy(composing = true))) {
            val firstBad = RelativeEmptyPolicy.Attempt(e.current()!!, saved, 100)
            assertFalse(firstBad.captureFirst(bad, 101))
            val secondBad = attempt(e)
            assertFalse(secondBad.reserve(e.current(), bad, 102))
            assertFalse(secondBad.reserve(e.current(), empty, 103))
        }
    }

    @Test fun knownCompositionRejectsEvenEmptyAndUnknownInitialNeverBecomesClear() {
        for ((start, end) in listOf(0 to 0, 0 to 4, -1 to 0)) {
            val e = evidence()
            e.update(1, 0, 0, start, end)
            assertFalse(RelativeEmptyPolicy.admits(e.current()))
        }
        val e = evidence()
        val proof = attempt(e)
        assertEquals(RelativeEmptyPolicy.Composition.UNKNOWN, proof.selection.composition)
        assertTrue(proof.reserve(e.current(), empty, 102))
        assertEquals(RelativeEmptyPolicy.Composition.UNKNOWN, proof.selection.composition)
    }

    @Test fun staleInitialAfterRelevantEventRefusesButNewExplicitCaptureCanUseLaterValidEvidence() {
        val e = evidence()
        e.selectionEvent(0, 0) // Matching metadata is not a contradiction.
        assertTrue(RelativeEmptyPolicy.admits(e.current()))
        e.textChanged()
        assertFalse(RelativeEmptyPolicy.admits(e.current()))
        e.update(1, 0, 0, -1, -1)
        assertTrue(RelativeEmptyPolicy.admits(e.current()))
        e.selectionEvent(0, 4)
        assertFalse(RelativeEmptyPolicy.admits(e.current()))
        e.update(1, 0, 0, -1, -1)
        assertTrue(attempt(e).reserve(e.current(), empty, 102))
    }

    @Test fun invalidatedCaptureNeverRearmsAfterContextAndSelectionReturnToEmpty() {
        val e = evidence()
        val proof = attempt(e)
        proof.end() // Real service text/window/input event latch.
        e.update(1, 0, 0, -1, -1)
        assertFalse(proof.selectionChanged(e.current()))
        assertFalse(proof.reserve(e.current(), empty, 102))
        assertFalse(proof.precommitLive(103))
    }

    @Test fun precommitContradictionIsStickyEvenWhenALaterCallbackLooksSafe() {
        val e = evidence()
        val proof = attempt(e)
        e.update(1, 0, 4, -1, -1)
        assertFalse(proof.selectionChanged(e.current()))
        e.update(1, 0, 0, -1, -1)
        assertFalse(proof.selectionChanged(e.current()))
        assertFalse(proof.reserve(e.current(), empty, 102))
    }

    @Test fun changedGenerationAndClearedEvidenceCannotReuseOldContext() {
        val e = evidence()
        val proof = attempt(e)
        e.start(2, 0, 0)
        e.update(1, 0, 0, -1, -1)
        assertEquals(RelativeEmptyPolicy.Source.INITIAL_ONLY, e.current()!!.source)
        assertFalse(proof.reserve(e.current(), empty, 102))
        e.clear()
        e.update(2, 0, 0, -1, -1)
        assertNull(e.current())
    }

    @Test fun wrongPostcommitCallbackCannotBeErasedBeforeTheNextRead() {
        val e = evidence()
        val proof = attempt(e)
        assertTrue(proof.reserve(e.current(), empty, 102))
        delivered(e, 0, saved.length)
        assertFalse(proof.selectionChanged(e.current()))
        delivered(e)
        assertFalse(proof.selectionChanged(e.current()))
        assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN, proof.verdict(e.current(), exact(), 103))
    }

    @Test fun exactComposingResultCanConfirmButAlteredTextCaretOrMissingReadsAreTerminal() {
        val e = evidence()
        val exactProof = attempt(e)
        assertTrue(exactProof.reserve(e.current(), empty, 102))
        delivered(e, candidateStart = 0, candidateEnd = saved.length)
        assertEquals(RelativeEmptyPolicy.Verdict.CONFIRMED, exactProof.verdict(e.current(), exact(true), 103))
        for (bad in listOf(null, exact().copy(text = saved + "extra"), exact().copy(start = 0, end = 0),
            exact().copy(text = "changed", start = 7, end = 7, composing = true))) {
            val nextEvidence = evidence()
            val proof = attempt(nextEvidence)
            assertTrue(proof.reserve(nextEvidence.current(), empty, 102))
            delivered(nextEvidence)
            assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN, proof.verdict(nextEvidence.current(), bad, 103))
            assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN, proof.verdict(nextEvidence.current(), exact(), 104))
        }
    }

    @Test fun fixedDeadlinesAndAttemptConsumptionNeverExtendForFurtherReadsOrCallbacks() {
        val e = evidence()
        val late = attempt(e)
        assertFalse(late.reserve(e.current(), empty, 3100))
        val proof = attempt(e)
        assertTrue(proof.reserve(e.current(), empty, 102))
        assertTrue(proof.commitAuthorized(3099))
        assertFalse(proof.commitAuthorized(3100))
        assertTrue(proof.postcommitLive(3101))
        assertFalse(proof.postcommitLive(3102))
        assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN, proof.verdict(e.current(), empty, 3102))
        delivered(e)
        assertEquals(RelativeEmptyPolicy.Verdict.UNCERTAIN, proof.verdict(e.current(), exact(), 3103))
        assertFalse(proof.reserve(e.current(), empty, 3104))
    }
}
