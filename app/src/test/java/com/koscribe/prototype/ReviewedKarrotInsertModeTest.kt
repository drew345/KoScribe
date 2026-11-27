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
        assertFalse(route("FIXTURE", true, ReviewedKarrotInsertMode.FIXTURE_PACKAGE, OutputMode.ENGLISH))
        assertFalse(route("KARROT", true, ReviewedKarrotInsertMode.KARROT_PACKAGE, OutputMode.ENGLISH))
        assertFalse(route("FIXTURE", true, ReviewedKarrotInsertMode.KARROT_PACKAGE, OutputMode.POLITE))
        assertFalse(route("KARROT", true, ReviewedKarrotInsertMode.FIXTURE_PACKAGE, OutputMode.POLITE))
        assertFalse(route("OFF", true, ReviewedKarrotInsertMode.KARROT_PACKAGE, OutputMode.POLITE))
        assertFalse(route("KARROT", false, ReviewedKarrotInsertMode.KARROT_PACKAGE, OutputMode.POLITE))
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
    }
}
