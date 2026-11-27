package com.koscribe.prototype

import android.content.Context

/** Compile-time destination for the isolated, explicit result-panel Insert experiment. */
internal object ReviewedKarrotInsertMode {
    const val FIXTURE_PACKAGE = "com.koscribe.smoke"
    const val KARROT_PACKAGE = "com.towneers.www"
    // The prior reviewed campaign remains consumed in karrot_reviewed_manual_insert_20261127_v1.
    internal const val CAMPAIGN_PREFERENCES = "karrot_reviewed_manual_insert_20261127_exact_read_v2"
    private const val CONSUMED = "consumed"
    private var claim: OneShotTrialClaim? = null

    internal fun targetFor(config: String, debug: Boolean): String? = if (!debug) null else when (config) {
        "FIXTURE" -> FIXTURE_PACKAGE
        "KARROT" -> KARROT_PACKAGE
        else -> null
    }
    val target: String? get() = targetFor(BuildConfig.KARROT_REVIEWED_INSERT_TARGET, BuildConfig.DEBUG)
    val enabled: Boolean get() = target != null
    val fixture: Boolean get() = BuildConfig.DEBUG &&
        BuildConfig.KARROT_REVIEWED_INSERT_TARGET == "FIXTURE"
    val karrot: Boolean get() = BuildConfig.DEBUG &&
        BuildConfig.KARROT_REVIEWED_INSERT_TARGET == "KARROT"

    /** Metadata-only routing; all editor reads still begin at the explicit Insert tap. */
    fun select(servedPackage: String?): Boolean = target != null && servedPackage == target
    internal fun routes(config: String, debug: Boolean, servedPackage: String?, mode: OutputMode): Boolean =
        mode != OutputMode.ENGLISH && targetFor(config, debug)?.let { it == servedPackage } == true

    fun liveCampaignAvailable(context: Context): Boolean = karrot && runCatching {
        val app = context.applicationContext ?: context
        !app.getSharedPreferences(CAMPAIGN_PREFERENCES, Context.MODE_PRIVATE)
            .getBoolean(CONSUMED, false)
    }.getOrDefault(false)

    @Synchronized fun claimLiveDispatch(context: Context): Boolean {
        if (!karrot) return false
        return runCatching {
            val oneShot = claim ?: run {
                val app = context.applicationContext ?: context
                val prefs = app.getSharedPreferences(CAMPAIGN_PREFERENCES, Context.MODE_PRIVATE)
                OneShotTrialClaim(object : TrialUseStore {
                    override fun consumed() = prefs.getBoolean(CONSUMED, false)
                    override fun persistConsumed() = prefs.edit().putBoolean(CONSUMED, true).commit()
                }).also { claim = it }
            }
            oneShot.claim()
        }.getOrDefault(false)
    }
}
