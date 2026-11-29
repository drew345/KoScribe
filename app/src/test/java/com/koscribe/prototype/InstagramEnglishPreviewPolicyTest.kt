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
}
