package com.koscribe.prototype

/** An owner token for one unbound speech review. Holds no destination or dictated text. */
internal class SpeechPreview(val id: String, val mode: OutputMode, val instagram: Boolean) {
    var error: String? = null

    /** Only Cancel remains available during a translation. No action survives a handoff. */
    fun activeDraft(draft: UnboundDraftState.Draft?, owner: Any?,
        allowTranslating: Boolean = false): UnboundDraftState.Draft? =
        draft?.takeIf {
            owner === this && it.id == id && it.mode == mode &&
                it.source == UnboundDraftState.Source.SPEECH &&
                (it.phase == UnboundDraftState.Phase.REVIEW ||
                    (allowTranslating && mode != OutputMode.ENGLISH &&
                        it.phase == UnboundDraftState.Phase.TRANSLATING))
        }

    companion object {
        /** Live EditorInfo and keyboard visibility select a surface only, never an Insert target. */
        fun eligible(enabled: Boolean, draft: UnboundDraftState.Draft?, inputStarted: Boolean,
            inputPackage: String?, ownPackage: String, safeInput: Boolean, swiftKeyShown: Boolean): Boolean =
            enabled && inputStarted && !inputPackage.isNullOrBlank() && inputPackage != ownPackage &&
                safeInput && swiftKeyShown && draft?.phase == UnboundDraftState.Phase.REVIEW &&
                draft.source == UnboundDraftState.Source.SPEECH && draft.english.isNotBlank()
    }
}
