package com.koscribe.prototype

/** Selects only the review surface. Insertion still starts at the later explicit Insert tap. */
internal object InstagramEnglishPreviewPolicy {
    private const val INSTAGRAM_PACKAGE = "com.instagram.android"

    fun eligible(enabled: Boolean, draft: UnboundDraftState.Draft?, inputStarted: Boolean,
        inputPackage: String?, keyboardShown: Boolean): Boolean =
        enabled && draft?.phase == UnboundDraftState.Phase.REVIEW &&
            draft.mode == OutputMode.ENGLISH && draft.source == UnboundDraftState.Source.SPEECH &&
            draft.english.isNotBlank() && inputStarted &&
            inputPackage == INSTAGRAM_PACKAGE && keyboardShown
}
