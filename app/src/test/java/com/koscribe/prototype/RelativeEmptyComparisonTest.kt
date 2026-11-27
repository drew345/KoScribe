package com.koscribe.prototype

import com.koscribe.prototype.RelativeEmptyComparisonResult.INCONCLUSIVE
import com.koscribe.prototype.RelativeEmptyComparisonResult.REPORTED_EMPTY_AT_ZERO
import com.koscribe.prototype.RelativeEmptyComparisonResult.REPORTED_NONEMPTY
import org.junit.Assert.assertEquals
import org.junit.Test

class RelativeEmptyComparisonTest {
    @Test fun relativeSampleDistinguishesReportedEmptyFromRetainedLaterEdit() {
        val empty = RelativeEmptyComparisonResult.classify(0, -1, 0, 0)
        val laterEditWithUnchangedCaret = RelativeEmptyComparisonResult.classify(1, -1, 0, 0)

        assertEquals(REPORTED_EMPTY_AT_ZERO, empty)
        assertEquals(REPORTED_NONEMPTY, laterEditWithUnchangedCaret)
    }

    @Test fun restoredEmptyAndUntouchedEmptyHaveTheSameReportedState() {
        val beforeTransientEdit = RelativeEmptyComparisonResult.classify(0, -1, 0, 0)
        val duringTransientEdit = RelativeEmptyComparisonResult.classify(1, -1, 0, 0)
        val afterTransientEdit = RelativeEmptyComparisonResult.classify(0, -1, 0, 0)

        assertEquals(REPORTED_NONEMPTY, duringTransientEdit)
        assertEquals(REPORTED_EMPTY_AT_ZERO, beforeTransientEdit)
        assertEquals(beforeTransientEdit, afterTransientEdit)
    }

    @Test fun acceptsAbsoluteZeroAndRefusesMalformedOrOversizedSample() {
        assertEquals(REPORTED_EMPTY_AT_ZERO, RelativeEmptyComparisonResult.classify(0, 0, 0, 0))
        assertEquals(INCONCLUSIVE, RelativeEmptyComparisonResult.classify(0, 2, 0, 0))
        assertEquals(INCONCLUSIVE, RelativeEmptyComparisonResult.classify(0, -1, -1, -1))
        assertEquals(INCONCLUSIVE, RelativeEmptyComparisonResult.classify(1, -1, 1, 0))
        assertEquals(INCONCLUSIVE, RelativeEmptyComparisonResult.classify(1, -1, 0, 2))
        assertEquals(INCONCLUSIVE, RelativeEmptyComparisonResult.classify(3, -1, 0, 0))
    }
}
