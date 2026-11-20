package com.koscribe.prototype

import org.junit.Assert.assertEquals
import org.junit.Test

class KarrotReadOnlyDecisionResultTest {
    private fun classify(length: Int, offset: Int, start: Int, end: Int,
        composing: Boolean = false) =
        KarrotReadOnlyDecisionResult.classify(length, offset, start, end, composing)

    @Test fun relativeLocalZeroIsDistinctFromKnownAbsoluteZero() {
        assertEquals(KarrotReadOnlyDecisionResult.EMPTY_RELATIVE_LOCAL_ZERO,
            classify(0, -1, 0, 0))
        assertEquals(KarrotReadOnlyDecisionResult.EMPTY_ABSOLUTE_ZERO,
            classify(0, 0, 0, 0))
    }

    @Test fun unknownOrNonzeroLocalCaretCannotClassifyAsEmptyAtZero() {
        assertEquals(KarrotReadOnlyDecisionResult.LOCAL_CARET_NOT_ZERO,
            classify(0, -1, -1, -1))
        assertEquals(KarrotReadOnlyDecisionResult.LOCAL_CARET_NOT_ZERO,
            classify(0, 0, 0, -1))
        assertEquals(KarrotReadOnlyDecisionResult.LOCAL_CARET_NOT_ZERO,
            classify(0, -1, 1, 1))
        assertEquals(KarrotReadOnlyDecisionResult.LOCAL_CARET_NOT_ZERO,
            classify(0, -1, 0, 1))
    }

    @Test fun nonemptyResultWinsBeforeOtherMetadata() {
        assertEquals(KarrotReadOnlyDecisionResult.NONEMPTY_REJECTED,
            classify(1, -1, 0, 0))
        assertEquals(KarrotReadOnlyDecisionResult.NONEMPTY_REJECTED,
            classify(2, Int.MIN_VALUE, -1, -1, composing = true))
        assertEquals(KarrotReadOnlyDecisionResult.NONEMPTY_REJECTED,
            classify(-1, -1, 0, 0))
    }

    @Test fun composingEmptyResultNeverClassifiesAsReady() {
        assertEquals(KarrotReadOnlyDecisionResult.COMPOSING_REJECTED,
            classify(0, -1, 0, 0, composing = true))
        assertEquals(KarrotReadOnlyDecisionResult.COMPOSING_REJECTED,
            classify(0, 0, 0, 0, composing = true))
    }

    @Test fun anyOtherOffsetRemainsUnproven() {
        assertEquals(KarrotReadOnlyDecisionResult.EMPTY_OFFSET_OTHER,
            classify(0, 1, 0, 0))
        assertEquals(KarrotReadOnlyDecisionResult.EMPTY_OFFSET_OTHER,
            classify(0, -2, 0, 0))
    }
}
