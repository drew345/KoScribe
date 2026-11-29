package com.koscribe.prototype

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InstagramEnglishPreviewPolicyTest {
    private val drafts = UnboundDraftState()

    @Test fun onlyFreshInstagramEnglishSpeechUsesOverlay() {
        val english = drafts.beginSpeech(OutputMode.ENGLISH, "A spoken message")!!
        assertTrue(InstagramEnglishPreviewPolicy.eligible(true, english, true,
            "com.instagram.android", true))
        assertFalse(InstagramEnglishPreviewPolicy.eligible(false, english, true,
            "com.instagram.android", true))
        assertFalse(InstagramEnglishPreviewPolicy.eligible(true, english, false,
            "com.instagram.android", true))
        assertFalse(InstagramEnglishPreviewPolicy.eligible(true, english, true,
            "com.instagram.android", false))
        assertFalse(InstagramEnglishPreviewPolicy.eligible(true, english, true,
            "com.kakao.talk", true))
    }

    @Test fun koreanAndSampleReviewKeepActivity() {
        val korean = UnboundDraftState().beginSpeech(OutputMode.POLITE, "A spoken message")!!
        val sample = UnboundDraftState().begin(OutputMode.ENGLISH)!!
        assertFalse(InstagramEnglishPreviewPolicy.eligible(true, korean, true,
            "com.instagram.android", true))
        assertFalse(InstagramEnglishPreviewPolicy.eligible(true, sample, true,
            "com.instagram.android", true))
    }

    @Test fun selectedInstagramSpeechCanKeepPreviewAfterInputFinishes() {
        val english = drafts.beginSpeech(OutputMode.ENGLISH, "A spoken message")!!
        assertTrue(InstagramEnglishPreviewPolicy.eligible(true, english, false,
            null, false, selectedInInstagram = true))
        assertTrue(InstagramEnglishPreviewPolicy.eligible(true, english, true,
            null, false, selectedInInstagram = true))
        assertFalse(InstagramEnglishPreviewPolicy.eligible(true, english, true,
            "com.kakao.talk", true, selectedInInstagram = true))
        assertFalse(InstagramEnglishPreviewPolicy.eligible(true, english, false,
            null, false))
        assertFalse(InstagramEnglishPreviewPolicy.eligible(true,
            UnboundDraftState().beginSpeech(OutputMode.POLITE, "A spoken message"), false,
            null, false, selectedInInstagram = true))
    }

    @Test fun newHostWaitsForLayoutAndShownHostWinsOverWatchdog() {
        val decision = InstagramEnglishPreviewPolicy::renderDecision
        assertTrue(decision(true, false, false, false, false, false) ==
            InstagramEnglishPreviewPolicy.RenderDecision.WAIT)
        assertTrue(decision(true, true, true, true, false, false) ==
            InstagramEnglishPreviewPolicy.RenderDecision.SHOWN)
        assertTrue(decision(true, true, true, true, false, true) ==
            InstagramEnglishPreviewPolicy.RenderDecision.SHOWN)
        assertTrue(decision(false, false, false, false, false, false) ==
            InstagramEnglishPreviewPolicy.RenderDecision.ACTIVITY)
        assertTrue(decision(true, true, false, false, true, false) ==
            InstagramEnglishPreviewPolicy.RenderDecision.ACTIVITY)
        assertTrue(decision(true, false, false, false, false, true) ==
            InstagramEnglishPreviewPolicy.RenderDecision.ACTIVITY)
    }
}
