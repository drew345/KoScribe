package com.koscribe.prototype

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewedKarrotInsertModeTest {
    @Test fun onlySelectedKoreanTargetRoutesToReviewedWriter() {
        val route = ReviewedKarrotInsertMode::routes
        assertTrue(route("FIXTURE", true, ReviewedKarrotInsertMode.FIXTURE_PACKAGE, OutputMode.POLITE))
        assertTrue(route("FIXTURE", true, ReviewedKarrotInsertMode.FIXTURE_PACKAGE, OutputMode.CASUAL))
        assertTrue(route("KARROT", true, ReviewedKarrotInsertMode.KARROT_PACKAGE, OutputMode.POLITE))
        assertTrue(route("DAILY", true, ReviewedKarrotInsertMode.KARROT_PACKAGE, OutputMode.POLITE))
        assertTrue(route("DAILY", true, ReviewedKarrotInsertMode.KARROT_PACKAGE, OutputMode.CASUAL))
        assertFalse(route("FIXTURE", true, ReviewedKarrotInsertMode.FIXTURE_PACKAGE, OutputMode.ENGLISH))
        assertFalse(route("KARROT", true, ReviewedKarrotInsertMode.KARROT_PACKAGE, OutputMode.ENGLISH))
        assertFalse(route("DAILY", true, ReviewedKarrotInsertMode.KARROT_PACKAGE, OutputMode.ENGLISH))
        assertFalse(route("FIXTURE", true, ReviewedKarrotInsertMode.KARROT_PACKAGE, OutputMode.POLITE))
        assertFalse(route("KARROT", true, ReviewedKarrotInsertMode.FIXTURE_PACKAGE, OutputMode.POLITE))
        assertFalse(route("DAILY", true, ReviewedKarrotInsertMode.FIXTURE_PACKAGE, OutputMode.POLITE))
        assertFalse(route("OFF", true, ReviewedKarrotInsertMode.KARROT_PACKAGE, OutputMode.POLITE))
        assertFalse(route("KARROT", false, ReviewedKarrotInsertMode.KARROT_PACKAGE, OutputMode.POLITE))
        assertFalse(route("DAILY", false, ReviewedKarrotInsertMode.KARROT_PACKAGE, OutputMode.POLITE))
    }

    @Test fun dailySharesRealTargetButNeverUsesTheOneShotCampaign() {
        assertEquals(ReviewedKarrotInsertMode.KARROT_PACKAGE,
            ReviewedKarrotInsertMode.targetFor("DAILY", true))
        assertTrue(ReviewedKarrotInsertMode.oneShotFor("KARROT", true))
        assertFalse(ReviewedKarrotInsertMode.oneShotFor("DAILY", true))
        assertFalse(ReviewedKarrotInsertMode.oneShotFor("FIXTURE", true))
        assertFalse(ReviewedKarrotInsertMode.oneShotFor("KARROT", false))
        assertEquals(null, ReviewedKarrotInsertMode.targetFor("DAILY", false))
    }

    @Test fun englishExperimentsRouteOnlyTheirExactPackageAndMode() {
        val route = ReviewedKarrotInsertMode::routes
        assertTrue(route("EN_FIXTURE", true, ReviewedKarrotInsertMode.FIXTURE_PACKAGE,
            OutputMode.ENGLISH))
        assertTrue(route("CHATGPT_EN", true, ReviewedKarrotInsertMode.CHATGPT_PACKAGE,
            OutputMode.ENGLISH))
        for (config in listOf("EN_FIXTURE", "CHATGPT_EN")) {
            for (mode in listOf(OutputMode.POLITE, OutputMode.CASUAL)) {
                assertFalse(route(config, true,
                    ReviewedKarrotInsertMode.targetFor(config, true), mode))
            }
        }
        assertFalse(route("EN_FIXTURE", true, ReviewedKarrotInsertMode.CHATGPT_PACKAGE,
            OutputMode.ENGLISH))
        assertFalse(route("CHATGPT_EN", true, ReviewedKarrotInsertMode.FIXTURE_PACKAGE,
            OutputMode.ENGLISH))
        assertFalse(route("CHATGPT_EN", false, ReviewedKarrotInsertMode.CHATGPT_PACKAGE,
            OutputMode.ENGLISH))
        assertTrue(ReviewedKarrotInsertMode.oneShotFor("CHATGPT_EN", true))
        assertFalse(ReviewedKarrotInsertMode.oneShotFor("EN_FIXTURE", true))
    }

    @Test fun attemptedDraftStaysTerminalWhileNewDraftMayUseTheSameDailyWriter() {
        val ids = ArrayDeque(listOf("first", "second"))
        val drafts = UnboundDraftState { ids.removeFirst() }
        assertEquals("first", drafts.begin(OutputMode.POLITE)?.id)
        assertEquals(UnboundDraftState.Confirm.READY, drafts.confirm("first"))
        val firstSaved = drafts.current()?.result ?: error("first result missing")
        assertTrue(drafts.markAttempted("first"))
        assertFalse(drafts.markAttempted("first"))
        assertFalse(drafts.editKoreanResult("first", firstSaved, "retry"))
        assertEquals(UnboundDraftState.Phase.UNCERTAIN, drafts.current()?.phase)
        assertTrue(drafts.end("first"))
        assertEquals("second", drafts.begin(OutputMode.CASUAL)?.id)
        assertEquals(UnboundDraftState.Confirm.READY, drafts.confirm("second"))
        assertTrue(drafts.markAttempted("second"))
        assertFalse(drafts.markAttempted("second"))
    }

    @Test fun realCampaignHasNewPersistentIdentity() {
        assertEquals("karrot_reviewed_manual_insert_20261127_no_retap_v3",
            ReviewedKarrotInsertMode.CAMPAIGN_PREFERENCES)
        assertFalse(ReviewedKarrotInsertMode.CAMPAIGN_PREFERENCES ==
            "karrot_reviewed_manual_insert_20261127_exact_read_v2")
        assertFalse(ReviewedKarrotInsertMode.CAMPAIGN_PREFERENCES ==
            "karrot_reviewed_manual_insert_20261127_v1")
        assertFalse(ReviewedKarrotInsertMode.CAMPAIGN_PREFERENCES ==
            KarrotManualTrialMode.CAMPAIGN_PREFERENCES)
        assertFalse(ReviewedKarrotInsertMode.CAMPAIGN_PREFERENCES ==
            "karrot_manual_trial_20261120_v1")
        assertEquals("chatgpt_reviewed_manual_insert_20261129_en_v1",
            ReviewedKarrotInsertMode.CHATGPT_CAMPAIGN_PREFERENCES)
        assertFalse(ReviewedKarrotInsertMode.CHATGPT_CAMPAIGN_PREFERENCES ==
            ReviewedKarrotInsertMode.CAMPAIGN_PREFERENCES)
        assertFalse(ReviewedKarrotInsertMode.CHATGPT_CAMPAIGN_PREFERENCES ==
            KarrotManualTrialMode.CAMPAIGN_PREFERENCES)
    }
}
