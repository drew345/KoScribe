package com.koscribe.prototype

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechPreviewTest {
    private val own = "com.koscribe.prototype"

    private fun eligible(draft: UnboundDraftState.Draft?, inputPackage: String? = "ordinary.editor",
        enabled: Boolean = true, started: Boolean = true, safe: Boolean = true, shown: Boolean = true) =
        SpeechPreview.eligible(enabled, draft, started, inputPackage, own, safe, shown)

    @Test fun allSpeechModesUseTheSameLiveEditorRule() {
        for (mode in OutputMode.entries) {
            val draft = UnboundDraftState().beginSpeech(mode, "Meet me at six.")!!
            for (app in listOf("com.google.android.apps.messaging", "com.google.android.gm",
                "com.openai.chatgpt", "com.instagram.android", "another.editor")) {
                assertTrue(eligible(draft, app))
            }
            assertFalse(eligible(draft, enabled = false))
            assertFalse(eligible(draft, started = false))
            assertFalse(eligible(draft, shown = false))
            assertFalse(eligible(draft, safe = false))
            for (app in listOf(null, "", " ", own)) assertFalse(eligible(draft, app))
            assertFalse(eligible(UnboundDraftState().begin(mode)))
        }
    }

    @Test fun koreanPreviewAllowsOnlyCancelUntilFailureOrCompletion() {
        for (mode in listOf(OutputMode.POLITE, OutputMode.CASUAL)) {
            val state = UnboundDraftState()
            val review = state.beginSpeech(mode, "Meet me at six.")!!
            val preview = SpeechPreview(review.id, mode, instagram = false)
            assertSame(review, preview.activeDraft(review, preview))
            assertEquals(UnboundDraftState.Confirm.TRANSLATING, state.confirm(review.id))
            val busy = state.current()!!
            assertFalse(eligible(busy))
            assertNull(preview.activeDraft(busy, preview))
            assertSame(busy, preview.activeDraft(busy, preview, allowTranslating = true))
            assertNull(preview.activeDraft(busy, Any(), allowTranslating = true))
            assertTrue(state.translationFailed(review.id, busy.translationAttempt))
            val retry = state.current()!!
            assertSame(retry, preview.activeDraft(retry, preview))
            assertEquals(review.english, retry.english)
            assertNull(retry.result)
            assertEquals(UnboundDraftState.Confirm.TRANSLATING, state.confirm(review.id))
            assertFalse(state.translationSucceeded(review.id, busy.translationAttempt, "늦은 응답"))
            assertTrue(state.translationSucceeded(review.id, state.current()!!.translationAttempt, "여섯 시에 봐요."))
            assertEquals(UnboundDraftState.Phase.READY, state.current()?.phase)
            assertNull(preview.activeDraft(state.current(), preview, allowTranslating = true))
            assertFalse(eligible(state.current()))
        }
    }

    @Test fun cancellationAndEditHandoffInvalidatePreviewCallbacks() {
        val state = UnboundDraftState()
        val review = state.beginSpeech(OutputMode.POLITE, "See you.")!!
        val preview = SpeechPreview(review.id, review.mode, instagram = false)
        assertNull(preview.activeDraft(review, null))
        assertNull(preview.activeDraft(review, SpeechPreview(review.id, review.mode, instagram = false)))
        assertEquals(UnboundDraftState.Confirm.TRANSLATING, state.confirm(review.id))
        assertTrue(state.end(review.id))
        assertNull(preview.activeDraft(state.current(), preview, allowTranslating = true))
        val next = state.beginSpeech(review.mode, "Another message.")!!
        assertNull(preview.activeDraft(next, preview))
        assertFalse(state.translationSucceeded(review.id, 1, "늦은 응답"))
        assertSame(next, state.current())
    }

    @Test fun englishConfirmationEndsPreviewAndNeverStartsTranslation() {
        val state = UnboundDraftState()
        val review = state.beginSpeech("Meet me at six.")!!
        val preview = SpeechPreview(review.id, review.mode, instagram = false)
        assertEquals(UnboundDraftState.Confirm.READY, state.confirm(review.id))
        assertEquals(0, state.current()?.translationAttempt)
        assertEquals(review.english, state.current()?.result)
        assertNull(preview.activeDraft(state.current(), preview, allowTranslating = true))
    }
}
