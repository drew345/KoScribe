package com.koscribe.prototype

/** Isolated normal-review observation; destination effects are forbidden for the whole build. */
internal object InstagramReviewNoWriteMode {
    val enabled: Boolean get() = BuildConfig.DEBUG && BuildConfig.INSTAGRAM_REVIEW_NO_WRITE
}
