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

    @Test fun combinedDailyRoutesOnlyReviewedModesToTheirOwnPackages() {
        val route = ReviewedKarrotInsertMode::routes
        val karrot = ReviewedKarrotInsertMode.KARROT_PACKAGE
        val chatgpt = ReviewedKarrotInsertMode.CHATGPT_PACKAGE
        val fixture = ReviewedKarrotInsertMode.FIXTURE_PACKAGE
        assertTrue(route("DAILY_BOTH", true, karrot, OutputMode.POLITE))
        assertTrue(route("DAILY_BOTH", true, karrot, OutputMode.CASUAL))
        assertTrue(route("DAILY_BOTH", true, chatgpt, OutputMode.ENGLISH))
        assertFalse(route("DAILY_BOTH", true, karrot, OutputMode.ENGLISH))
        assertFalse(route("DAILY_BOTH", true, chatgpt, OutputMode.POLITE))
        assertFalse(route("DAILY_BOTH", true, chatgpt, OutputMode.CASUAL))
        assertFalse(route("DAILY_BOTH", true, fixture, OutputMode.ENGLISH))
        assertFalse(route("DAILY_BOTH", true, "com.instagram.android", OutputMode.ENGLISH))
        assertFalse(route("DAILY_BOTH", false, chatgpt, OutputMode.ENGLISH))
        assertFalse(ReviewedKarrotInsertMode.oneShotFor("DAILY_BOTH", true))
        assertEquals(null, ReviewedKarrotInsertMode.targetFor("DAILY_BOTH", true))
    }

    @Test fun combinedDailyChatgptRequiresReviewedSpeechWhileKarrotKeepsKoreanDraft() {
        val drafts = UnboundDraftState { "spoken" }
        val spoken = drafts.beginSpeech(OutputMode.ENGLISH, "Hello there.")!!
        val chatgpt = ReviewedKarrotInsertMode.CHATGPT_PACKAGE
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", true, chatgpt, spoken))
        assertEquals(UnboundDraftState.Confirm.READY, drafts.confirm(spoken.id))
        val ready = drafts.current()!!
        assertTrue(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", true, chatgpt, ready))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", true, chatgpt,
            ready.copy(source = UnboundDraftState.Source.SAMPLE)))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", true, chatgpt,
            ready.copy(result = "wrong")))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", true,
            ReviewedKarrotInsertMode.KARROT_PACKAGE, ready))
        val korean = UnboundDraftState { "korean" }
        val sample = korean.begin(OutputMode.POLITE)!!
        assertEquals(UnboundDraftState.Confirm.READY, korean.confirm(sample.id))
        assertTrue(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", true,
            ReviewedKarrotInsertMode.KARROT_PACKAGE, korean.current()!!))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", true, chatgpt,
            korean.current()!!))
    }

    @Test fun manualCompatibilityRoutesOnlyReadyTranslatedChatgptKoreanSpeech() {
        val chatgpt = ReviewedKarrotInsertMode.CHATGPT_PACKAGE
        val karrot = ReviewedKarrotInsertMode.KARROT_PACKAGE
        val fixture = ReviewedKarrotInsertMode.FIXTURE_PACKAGE
        val drafts = UnboundDraftState { "translated" }
        val spoken = drafts.beginSpeech(OutputMode.POLITE, "I will arrive soon.")!!
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", true, chatgpt,
            spoken, true))
        assertEquals(UnboundDraftState.Confirm.TRANSLATING, drafts.confirm(spoken.id))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", true, chatgpt,
            drafts.current()!!, true))
        assertTrue(drafts.translationSucceeded(spoken.id, 1, "곧 도착할게요."))
        val ready = drafts.current()!!
        assertTrue(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", true, chatgpt,
            ready, true))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", true, chatgpt,
            ready))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", true, fixture,
            ready, true))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", false, chatgpt,
            ready, true))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("CHATGPT_SPEECH", true, chatgpt,
            ready, true))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", true, chatgpt,
            ready.copy(source = UnboundDraftState.Source.SAMPLE), true))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", true, chatgpt,
            ready.copy(translationAttempt = 0), true))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", true, chatgpt,
            ready.copy(result = "\n"), true))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", true, chatgpt,
            ready.copy(phase = UnboundDraftState.Phase.UNCERTAIN), true))
        assertTrue(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", true, karrot,
            ready, true))
    }

    @Test fun manualCompatibilityAcceptsSavedKoreanEditAndRetainsEnglishRoute() {
        val chatgpt = ReviewedKarrotInsertMode.CHATGPT_PACKAGE
        val drafts = UnboundDraftState { "casual" }
        val spoken = drafts.beginSpeech(OutputMode.CASUAL, "See you soon.")!!
        assertEquals(UnboundDraftState.Confirm.TRANSLATING, drafts.confirm(spoken.id))
        assertTrue(drafts.translationSucceeded(spoken.id, 1, "곧 봐."))
        assertTrue(drafts.editKoreanResult(spoken.id, "곧 봐.", "조금 이따 봐!"))
        assertTrue(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", true, chatgpt,
            drafts.current()!!, true))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", true, chatgpt,
            drafts.current()!!))
        val english = UnboundDraftState { "english" }
        val enSpoken = english.beginSpeech(OutputMode.ENGLISH, "See you soon.")!!
        assertEquals(UnboundDraftState.Confirm.READY, english.confirm(enSpoken.id))
        assertTrue(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", true, chatgpt,
            english.current()!!))
        assertTrue(ReviewedKarrotInsertMode.admitsDraft("DAILY_BOTH", true, chatgpt,
            english.current()!!, true))
    }

    @Test fun englishExperimentsRouteOnlyTheirExactPackageAndMode() {
        val route = ReviewedKarrotInsertMode::routes
        assertTrue(route("EN_FIXTURE", true, ReviewedKarrotInsertMode.FIXTURE_PACKAGE,
            OutputMode.ENGLISH))
        assertTrue(route("CHATGPT_EN", true, ReviewedKarrotInsertMode.CHATGPT_PACKAGE,
            OutputMode.ENGLISH))
        assertTrue(route("CHATGPT_SPEECH", true, ReviewedKarrotInsertMode.CHATGPT_PACKAGE,
            OutputMode.ENGLISH))
        for (config in listOf("EN_FIXTURE", "CHATGPT_EN", "CHATGPT_SPEECH")) {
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
        assertFalse(route("CHATGPT_SPEECH", false, ReviewedKarrotInsertMode.CHATGPT_PACKAGE,
            OutputMode.ENGLISH))
        assertFalse(route("CHATGPT_SPEECH", true, ReviewedKarrotInsertMode.FIXTURE_PACKAGE,
            OutputMode.ENGLISH))
        assertTrue(ReviewedKarrotInsertMode.oneShotFor("CHATGPT_EN", true))
        assertTrue(ReviewedKarrotInsertMode.oneShotFor("CHATGPT_SPEECH", true))
        assertFalse(ReviewedKarrotInsertMode.oneShotFor("CHATGPT_SPEECH", false))
        assertFalse(ReviewedKarrotInsertMode.oneShotFor("EN_FIXTURE", true))
    }

    @Test fun spokenEnglishRequiresActualReviewedSpeechAndExactPayload() {
        val drafts = UnboundDraftState { "speech" }
        val spoken = drafts.beginSpeech(OutputMode.ENGLISH, "I will be there soon.")!!
        val target = ReviewedKarrotInsertMode.CHATGPT_PACKAGE
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("CHATGPT_SPEECH", true, target, spoken))
        assertTrue(drafts.edit(spoken.id, "I will be there in ten minutes."))
        assertEquals(UnboundDraftState.Confirm.READY, drafts.confirm(spoken.id))
        val ready = drafts.current()!!
        assertTrue(ReviewedKarrotInsertMode.admitsDraft("CHATGPT_SPEECH", true, target, ready))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("CHATGPT_EN", true, target, ready))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("CHATGPT_SPEECH", true,
            ReviewedKarrotInsertMode.FIXTURE_PACKAGE, ready))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("CHATGPT_SPEECH", false, target, ready))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("CHATGPT_SPEECH", true, target,
            ready.copy(result = "different payload")))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("CHATGPT_SPEECH", true, target,
            ready.copy(mode = OutputMode.POLITE)))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("CHATGPT_SPEECH", true, target,
            ready.copy(source = UnboundDraftState.Source.SAMPLE)))
    }

    @Test fun fixedEnglishCampaignStillAcceptsOnlyUneditedSample() {
        val drafts = UnboundDraftState { "sample" }
        val sample = drafts.begin(OutputMode.ENGLISH)!!
        assertEquals(UnboundDraftState.Confirm.READY,
            drafts.confirmFixedEnglishSample(sample.id))
        val ready = drafts.current()!!
        assertTrue(ReviewedKarrotInsertMode.admitsDraft("CHATGPT_EN", true,
            ReviewedKarrotInsertMode.CHATGPT_PACKAGE, ready))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("CHATGPT_SPEECH", true,
            ReviewedKarrotInsertMode.CHATGPT_PACKAGE, ready))
        assertFalse(ReviewedKarrotInsertMode.admitsDraft("CHATGPT_EN", true,
            ReviewedKarrotInsertMode.CHATGPT_PACKAGE,
            ready.copy(english = "edited", result = "edited")))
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
        assertEquals("chatgpt_reviewed_manual_insert_20261129_speech_v1",
            ReviewedKarrotInsertMode.CHATGPT_SPEECH_CAMPAIGN_PREFERENCES)
        assertEquals(ReviewedKarrotInsertMode.CHATGPT_SPEECH_CAMPAIGN_PREFERENCES,
            ReviewedKarrotInsertMode.campaignPreferencesFor("CHATGPT_SPEECH"))
        assertEquals(ReviewedKarrotInsertMode.CHATGPT_CAMPAIGN_PREFERENCES,
            ReviewedKarrotInsertMode.campaignPreferencesFor("CHATGPT_EN"))
        assertEquals(ReviewedKarrotInsertMode.CAMPAIGN_PREFERENCES,
            ReviewedKarrotInsertMode.campaignPreferencesFor("KARROT"))
        assertFalse(ReviewedKarrotInsertMode.CHATGPT_SPEECH_CAMPAIGN_PREFERENCES ==
            ReviewedKarrotInsertMode.CHATGPT_CAMPAIGN_PREFERENCES)
        assertFalse(ReviewedKarrotInsertMode.CHATGPT_SPEECH_CAMPAIGN_PREFERENCES ==
            ReviewedKarrotInsertMode.CAMPAIGN_PREFERENCES)
    }
}
