package com.koscribe.prototype

import android.content.Context

/** The single recording entry point for confirmed Insert and successful explicit Copy. */
internal object EarTranslationCompletion {
    fun record(context: Context, draft: UnboundDraftState.Draft, reason: String) {
        val korean = EarTranslationContract.eligible(draft, reason) ?: return
        // Completion must never change an already decided Insert or Copy outcome.
        runCatching { EarTranslationStore.get(context).save(draft.id, korean) }
    }
}
