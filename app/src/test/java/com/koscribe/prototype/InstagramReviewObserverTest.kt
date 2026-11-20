package com.koscribe.prototype

import org.junit.Assert.*
import org.junit.Test

class InstagramReviewObserverTest {
    private val original = InstagramReviewObserver.Key(11, 23, "comment_box",
        "EditText", 7, 1)
    private fun sample(key: InstagramReviewObserver.Key? = original, generation: Int = 4) =
        InstagramReviewObserver.Sample("EMPTY_COLLAPSED", key, generation,
            caret = "ZERO", content = "EMPTY")

    @Test fun reviewReturnRequiresOrderAndMatchingDraft() {
        val observer = InstagramReviewObserver()
        observer.arm(InstagramReviewObserver.Surface.DM, sample())
        assertFalse(observer.returnedImmediate("draft-a", sample()))
        assertFalse(observer.refocus(sample()))
        assertTrue(observer.opened("draft-a"))
        observer.arm(InstagramReviewObserver.Surface.COMMENT, sample())
        assertEquals("REVIEW", observer.phase())
        assertEquals("draft-a", observer.draftId())
        assertTrue(observer.status().contains("SURFACE=DM"))
        assertFalse(observer.opened("draft-b"))
        assertFalse(observer.returnedSettled("draft-a", sample()))
        assertFalse(observer.returnedImmediate("draft-b", sample()))
        assertEquals("REVIEW", observer.phase())
        assertTrue(observer.returnedImmediate("draft-a", sample(generation = 5)))
        assertFalse(observer.returnedImmediate("draft-a", sample()))
        assertTrue(observer.returnedSettled("draft-a", sample(generation = 5)))
        assertFalse(observer.refocus(sample()))
        assertEquals("SETTLED", observer.phase())
        assertFalse(observer.status().contains("draft-a"))

        observer.clear()
        assertFalse(observer.returnedSettled("draft-a", sample()))
        assertEquals("IDLE", observer.phase())
    }

    @Test fun commentRefocusRequiresCompletedReturnAndIsOneShot() {
        val observer = InstagramReviewObserver()
        observer.arm(InstagramReviewObserver.Surface.COMMENT, sample())
        assertFalse(observer.refocus(sample()))
        assertTrue(observer.opened("comment-draft"))
        assertFalse(observer.refocus(sample()))
        assertTrue(observer.returnedImmediate("comment-draft", sample(generation = 5)))
        assertFalse(observer.refocus(sample()))
        assertEquals("RETURN_IMMEDIATE", observer.phase())
        assertTrue(observer.returnedSettled("comment-draft", sample(generation = 5)))
        assertTrue(observer.refocus(sample(generation = 6)))
        assertFalse(observer.refocus(sample(generation = 7)))
        assertEquals("REFOCUSED", observer.phase())
    }

    @Test fun matchingCaretAndContentDoNotConcealDifferentField() {
        val observer = InstagramReviewObserver()
        observer.arm(InstagramReviewObserver.Surface.COMMENT, sample())
        assertTrue(observer.opened("draft"))
        assertTrue(observer.returnedImmediate("draft", sample(generation = 5)))
        val lookalike = original.copy(sourceHash = 24)
        assertTrue(observer.returnedSettled("draft", sample(lookalike, generation = 5)))
        val receipt = observer.status()
        assertTrue(receipt.contains("BASE_TO_SETTLED=WINDOW=SAME FIELD_KEY=CHANGED INPUT=CHANGED"))
        assertTrue(receipt.contains("SETTLED=EMPTY_COLLAPSED GEN=5 KEY=PRESENT CARET=ZERO CONTENT=EMPTY"))
    }

    @Test fun receiptExcludesFreeformTextAndFieldIdentifiers() {
        val observer = InstagramReviewObserver()
        val sensitiveKey = original.copy(viewId = "private_editor_id")
        observer.arm(InstagramReviewObserver.Surface.DM,
            InstagramReviewObserver.Sample("typed private text", sensitiveKey, 4,
                caret = "private caret", content = "private contents"))
        assertTrue(observer.opened("private draft id"))
        val receipt = observer.status()
        assertFalse(receipt.contains("private"))
        assertTrue(receipt.contains("BASE=INVALID_TOKEN"))
        assertTrue(receipt.contains("CARET=INVALID_TOKEN CONTENT=INVALID_TOKEN"))
    }

    @Test fun missingInputSessionOrFieldRemainsUnknown() {
        val observer = InstagramReviewObserver()
        observer.arm(InstagramReviewObserver.Surface.DM, sample(generation = -1))
        assertTrue(observer.opened("draft"))
        assertTrue(observer.returnedImmediate("draft", sample(generation = -1)))
        assertTrue(observer.returnedSettled("draft", sample(key = null)))
        val receipt = observer.status()
        assertTrue(receipt.contains("BASE_TO_IMMEDIATE=WINDOW=SAME FIELD_KEY=SAME INPUT=UNKNOWN"))
        assertTrue(receipt.contains("BASE_TO_SETTLED=WINDOW=UNKNOWN FIELD_KEY=UNKNOWN INPUT=UNKNOWN"))
    }
}
