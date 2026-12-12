package com.koscribe.prototype

import android.text.InputType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusedEmptyPolicyTest {
    private val own = "com.koscribe.prototype"
    private val external = "example.editor"

    @Test fun onlyManualCompatibilityCanRouteExternalEditorsWithoutExistingPackageRules() {
        fun daily(served: String?, config: String = "DAILY_BOTH", debug: Boolean = true,
            compatibility: Boolean = true, ordinaryFixture: Boolean = false) =
            FocusedEmptyPolicy.supports(config, debug, compatibility, ordinaryFixture,
                false, served, own)
        assertTrue(daily(external))
        assertTrue(daily("another.editor"))
        for (name in listOf(null, "", "  ", own, ReviewedKarrotInsertMode.KARROT_PACKAGE,
            ReviewedKarrotInsertMode.CHATGPT_PACKAGE)) assertFalse(daily(name))
        for (config in listOf("OFF", "DAILY", "KARROT", "CHATGPT_EN", "CHATGPT_SPEECH",
            "FIXTURE", "EN_FIXTURE")) assertFalse(daily(external, config))
        assertFalse(daily(external, debug = false))
        assertFalse(daily(external, compatibility = false))
        assertFalse(daily(external, ordinaryFixture = true))
    }

    @Test fun fixtureOnlyAcceptsItsOwnPackageAndFixedSampleOrSavedTestEdit() {
        fun fixture(served: String, config: String = "FIXTURE", optIn: Boolean = true) =
            FocusedEmptyPolicy.supports(config, true, false, false, optIn, served, own)
        val signedTarget = ReviewedKarrotInsertMode.FIXTURE_PACKAGE
        assertTrue(fixture(signedTarget))
        assertFalse(fixture(signedTarget, optIn = false))
        assertFalse(fixture(signedTarget, config = "DAILY_BOTH"))
        assertFalse(fixture(external))
        val state = UnboundDraftState()
        val sample = state.begin(OutputMode.POLITE)!!
        state.confirm(sample.id)
        val ready = state.current()!!
        assertTrue(FocusedEmptyPolicy.admitsDraft(ready, true))
        assertTrue(FocusedEmptyPolicy.admitsDraft(ready.copy(result = "수정했어요🙂 지금 출발해요."), true))
        assertFalse(FocusedEmptyPolicy.admitsDraft(ready.copy(result = "다른 결과"), true))
        assertFalse(FocusedEmptyPolicy.admitsDraft(ready.copy(source = UnboundDraftState.Source.SPEECH), true))
        assertFalse(FocusedEmptyPolicy.admitsDraft(ready, false))
    }

    @Test fun nodeMustRemainFocusedVisibleEnabledNonPasswordAndTypeless() {
        fun matches(type: Int = InputType.TYPE_NULL, focused: Boolean = true, visible: Boolean = true,
            enabled: Boolean = true, password: Boolean = false) =
            FocusedEmptyPolicy.matches(type, focused, visible, enabled, password)
        assertTrue(matches())
        assertFalse(matches(InputType.TYPE_CLASS_TEXT))
        assertFalse(matches(InputType.TYPE_CLASS_NUMBER))
        assertFalse(matches(InputType.TYPE_TEXT_FLAG_MULTI_LINE))
        assertFalse(matches(focused = false))
        assertFalse(matches(visible = false))
        assertFalse(matches(enabled = false))
        assertFalse(matches(password = true))
    }

    @Test fun koreanRequiresConfirmedTranslationAndKeepsSavedCorrections() {
        for (mode in listOf(OutputMode.POLITE, OutputMode.CASUAL)) {
            val state = UnboundDraftState()
            val spoken = state.beginSpeech(mode, "I am going now.")!!
            assertFalse(FocusedEmptyPolicy.admitsDraft(spoken, false))
            state.confirm(spoken.id)
            assertFalse(FocusedEmptyPolicy.admitsDraft(state.current()!!, false))
            assertTrue(state.translationSucceeded(spoken.id, 1, "지금 가요."))
            val ready = state.current()!!
            assertTrue(FocusedEmptyPolicy.admitsDraft(ready, false))
            assertFalse(FocusedEmptyPolicy.admitsDraft(ready.copy(translationAttempt = 0), false))
            assertTrue(state.editKoreanResult(spoken.id, ready.result!!, "이제 출발해요."))
            assertTrue(FocusedEmptyPolicy.admitsDraft(state.current()!!, false))
            assertTrue(state.markAttempted(spoken.id))
            assertFalse(FocusedEmptyPolicy.admitsDraft(state.current()!!, false))
        }
    }

    @Test fun englishRequiresExactReadySingleLineSpeech() {
        val state = UnboundDraftState()
        val spoken = state.beginSpeech("Come over.")!!
        state.confirm(spoken.id)
        val ready = state.current()!!
        assertTrue(FocusedEmptyPolicy.admitsDraft(ready, false))
        assertFalse(FocusedEmptyPolicy.admitsDraft(ready.copy(result = "Changed."), false))
        assertFalse(FocusedEmptyPolicy.admitsDraft(ready.copy(source = UnboundDraftState.Source.SAMPLE), false))
        for (invalid in listOf("", "x\ny", "x\ry", "x\u2028y", "x".repeat(513)))
            assertFalse(FocusedEmptyPolicy.admitsDraft(ready.copy(english = invalid, result = invalid), false))
    }
}
