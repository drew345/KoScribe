package com.koscribe.prototype

/** Selects only the review surface. Insertion still starts at the later explicit Insert tap. */
internal object InstagramEnglishPreviewPolicy {
    private const val INSTAGRAM_PACKAGE = "com.instagram.android"
    enum class RenderDecision { WAIT, SHOWN, ACTIVITY }

    fun eligible(enabled: Boolean, draft: UnboundDraftState.Draft?, inputStarted: Boolean,
        inputPackage: String?, keyboardShown: Boolean, selectedInInstagram: Boolean = false): Boolean =
        enabled && draft?.phase == UnboundDraftState.Phase.REVIEW &&
            draft.mode == OutputMode.ENGLISH && draft.source == UnboundDraftState.Source.SPEECH &&
            draft.english.isNotBlank() &&
            (!inputStarted || inputPackage.isNullOrBlank() ||
                inputPackage == INSTAGRAM_PACKAGE) &&
            (selectedInInstagram ||
                (inputStarted && inputPackage == INSTAGRAM_PACKAGE && keyboardShown))

    /** addView returns before the first traversal attaches and lays out its child views. */
    fun renderDecision(hostExists: Boolean, laidOut: Boolean, hostShown: Boolean,
        confirmShown: Boolean, placementFailed: Boolean, timedOut: Boolean): RenderDecision = when {
        !hostExists -> RenderDecision.ACTIVITY
        laidOut && hostShown && confirmShown -> RenderDecision.SHOWN
        placementFailed || timedOut -> RenderDecision.ACTIVITY
        else -> RenderDecision.WAIT
    }
}
