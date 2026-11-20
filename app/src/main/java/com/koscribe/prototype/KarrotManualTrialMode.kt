package com.koscribe.prototype

import android.content.Context

/** Scope for one fixed-draft, explicit manual Insert in the recorded Karrot package. */
internal object KarrotManualTrialMode {
    const val PACKAGE = "com.towneers.www"
    const val SAMPLE = "테스트 문구입니다."

    // The first campaign remains consumed in karrot_manual_trial_20261120_v1.
    // Keep this separately authorized campaign ID fixed across rebuilds and in-place updates.
    internal const val CAMPAIGN_PREFERENCES = "karrot_manual_trial_20261120_postcommit_diagnostic_v2"
    private const val CONSUMED = "consumed"
    private var claim: OneShotTrialClaim? = null

    val enabled: Boolean = KarrotManualTrialScope(
        debug = BuildConfig.DEBUG,
        armed = BuildConfig.KARROT_MANUAL_TRIAL,
        startupArm = BuildConfig.STARTUP_EXPERIMENT_ARM,
        visualTest = BuildConfig.VISUAL_TEST,
        speech = BuildConfig.SPEECH_INPUT,
        translation = BuildConfig.TRANSLATION_INPUT,
        autoInsert = BuildConfig.AUTO_INSERT,
        serviceProbe = BuildConfig.KARROT_SERVICE_PROBE,
        emptyConnectionProbe = BuildConfig.KARROT_EMPTY_CONNECTION_PROBE,
        noReadProbe = BuildConfig.KARROT_NO_READ_PROBE,
        reviewSurfaceProbe = BuildConfig.REVIEW_SURFACE_PROBE,
        stableOverlayAuto = BuildConfig.STABLE_OVERLAY_AUTO,
        relativeEmptyInsert = BuildConfig.RELATIVE_EMPTY_INSERT,
        relativeEmptyReplay = BuildConfig.RELATIVE_EMPTY_REPLAY,
        relativeEmptyCompare = BuildConfig.RELATIVE_EMPTY_COMPARE,
        karrotReadOnlyDecision = BuildConfig.KARROT_READ_ONLY_DECISION
    ).allowsTrial()

    /** Called at debug arm time. A true result is durable before any manual action is shown. */
    @Synchronized fun claimOneShot(context: Context): Boolean {
        if (!enabled) return false
        return try {
            val oneShot = claim ?: run {
                val appContext = context.applicationContext ?: context
                val prefs = appContext.getSharedPreferences(CAMPAIGN_PREFERENCES, Context.MODE_PRIVATE)
                OneShotTrialClaim(object : TrialUseStore {
                    override fun consumed() = prefs.getBoolean(CONSUMED, false)
                    override fun persistConsumed() = prefs.edit().putBoolean(CONSUMED, true).commit()
                }).also { claim = it }
            }
            oneShot.claim()
        } catch (_: RuntimeException) {
            false
        }
    }
}

internal data class KarrotManualTrialScope(
    val debug: Boolean,
    val armed: Boolean,
    val startupArm: String,
    val visualTest: Boolean,
    val speech: Boolean,
    val translation: Boolean,
    val autoInsert: Boolean,
    val serviceProbe: Boolean,
    val emptyConnectionProbe: Boolean,
    val noReadProbe: Boolean,
    val reviewSurfaceProbe: String,
    val stableOverlayAuto: Boolean,
    val relativeEmptyInsert: Boolean,
    val relativeEmptyReplay: Boolean,
    val relativeEmptyCompare: Boolean,
    val karrotReadOnlyDecision: Boolean
) {
    fun allowsTrial(): Boolean = debug && armed && startupArm == "REVIEW" &&
        reviewSurfaceProbe == "OFF" && !visualTest && !speech && !translation &&
        !autoInsert && !serviceProbe && !emptyConnectionProbe && !noReadProbe &&
        !stableOverlayAuto && !relativeEmptyInsert && !relativeEmptyReplay &&
        !relativeEmptyCompare && !karrotReadOnlyDecision
}

internal interface TrialUseStore {
    fun consumed(): Boolean
    /** Return true only after a synchronous durable write. */
    fun persistConsumed(): Boolean
}

/** A failed persistence attempt never exposes the action and cannot retry in this instance. */
internal class OneShotTrialClaim(private val store: TrialUseStore) {
    private var attempted = false

    @Synchronized fun claim(): Boolean {
        if (attempted) return false
        attempted = true
        return try {
            !store.consumed() && store.persistConsumed()
        } catch (_: RuntimeException) {
            false
        }
    }
}
