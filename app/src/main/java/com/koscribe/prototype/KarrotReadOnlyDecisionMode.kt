package com.koscribe.prototype

/** Isolated real-editor observation. The relative replay arm supplies global no-write guards. */
internal object KarrotReadOnlyDecisionMode {
    val enabled: Boolean get() = BuildConfig.DEBUG && BuildConfig.KARROT_READ_ONLY_DECISION &&
        RelativeEmptyReplayMode.enabled
}
