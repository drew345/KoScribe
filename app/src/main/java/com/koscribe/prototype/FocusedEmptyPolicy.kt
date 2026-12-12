package com.koscribe.prototype

import android.text.InputType

/** The manual-only exception for a safe text connection with a typeless focused node. */
internal object FocusedEmptyPolicy {
    fun enabledFor(served: String?, own: String): Boolean =
        supports(BuildConfig.KARROT_REVIEWED_INSERT_TARGET, BuildConfig.DEBUG,
            BuildConfig.MANUAL_COMPATIBILITY, BuildConfig.MANUAL_COMPATIBILITY_FIXTURE,
            BuildConfig.FOCUSED_EMPTY_FIXTURE, served, own) && !BuildConfig.AUTO_INSERT

    fun supports(config: String, debug: Boolean, compatibility: Boolean,
        ordinaryFixture: Boolean, focusedFixture: Boolean, served: String?, own: String): Boolean {
        if (!debug || ordinaryFixture || served.isNullOrBlank() || served == own) return false
        if (focusedFixture) return config == "FIXTURE" && !compatibility &&
            served == ReviewedKarrotInsertMode.FIXTURE_PACKAGE
        return config == "DAILY_BOTH" && compatibility &&
            !ReviewedKarrotInsertMode.supportsPackage(config, debug, served)
    }

    fun admitsDraft(draft: UnboundDraftState.Draft, fixture: Boolean): Boolean {
        val result = draft.result ?: return false
        if (draft.phase != UnboundDraftState.Phase.READY ||
            !UnboundDraftState.validKoreanResult(result)) return false
        if (fixture) return draft.source == UnboundDraftState.Source.SAMPLE &&
            draft.mode == OutputMode.POLITE && draft.english == OutputMode.SAMPLE_ENGLISH &&
            (result == OutputMode.POLITE.sampleOutput || result == "수정했어요🙂 지금 출발해요.")
        if (draft.source != UnboundDraftState.Source.SPEECH) return false
        return if (draft.mode == OutputMode.ENGLISH) result == draft.english
            else draft.translationAttempt > 0
    }

    // Some web editors toggle isEditable while keeping the same focused input node.
    fun matches(type: Int, focused: Boolean, visible: Boolean, enabled: Boolean,
        password: Boolean): Boolean =
        type == InputType.TYPE_NULL && focused && visible && enabled && !password
}
