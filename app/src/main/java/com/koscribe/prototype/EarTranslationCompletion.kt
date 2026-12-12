package com.koscribe.prototype

import android.content.Context

/** The single recording entry point for confirmed Insert and successful explicit Copy. */
internal object EarTranslationCompletion {
    fun record(context: Context, draft: UnboundDraftState.Draft, reason: String) {
        if (BuildConfig.MANUAL_COMPATIBILITY_FIXTURE || BuildConfig.FOCUSED_EMPTY_FIXTURE) return
        val korean = EarTranslationContract.eligible(draft, reason) ?: return
        // Completion must never change an already decided Insert or Copy outcome.
        runCatching { EarTranslationStore.get(context).save(draft.id, korean) }
    }
}
