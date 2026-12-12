package com.koscribe.prototype

import android.content.Context

/** Compile-time destination for the reviewed result-panel Insert writer. */
internal object ReviewedKarrotInsertMode {
    const val FIXTURE_PACKAGE = "com.koscribe.smoke"
    const val KARROT_PACKAGE = "com.towneers.www"
    const val CHATGPT_PACKAGE = "com.openai.chatgpt"
    // Prior reviewed campaigns remain consumed in their own v1 and exact-read v2 stores.
    internal const val CAMPAIGN_PREFERENCES = "karrot_reviewed_manual_insert_20261127_no_retap_v3"
    internal const val CHATGPT_CAMPAIGN_PREFERENCES = "chatgpt_reviewed_manual_insert_20261129_en_v1"
    internal const val CHATGPT_SPEECH_CAMPAIGN_PREFERENCES =
        "chatgpt_reviewed_manual_insert_20261129_speech_v1"
    private const val CONSUMED = "consumed"
    private var claim: OneShotTrialClaim? = null

    internal fun targetFor(config: String, debug: Boolean): String? = if (!debug) null else when (config) {
        "FIXTURE", "EN_FIXTURE" -> FIXTURE_PACKAGE
        "KARROT", "DAILY" -> KARROT_PACKAGE
        "CHATGPT_EN", "CHATGPT_SPEECH" -> CHATGPT_PACKAGE
        else -> null
    }
    val target: String? get() = targetFor(BuildConfig.KARROT_REVIEWED_INSERT_TARGET, BuildConfig.DEBUG)
    val enabled: Boolean get() = BuildConfig.DEBUG &&
        BuildConfig.KARROT_REVIEWED_INSERT_TARGET in setOf("FIXTURE", "EN_FIXTURE", "KARROT",
            "DAILY", "DAILY_BOTH", "CHATGPT_EN", "CHATGPT_SPEECH")
    val fixture: Boolean get() = BuildConfig.DEBUG &&
        BuildConfig.KARROT_REVIEWED_INSERT_TARGET in setOf("FIXTURE", "EN_FIXTURE")
    val englishOnly: Boolean get() = BuildConfig.DEBUG &&
        BuildConfig.KARROT_REVIEWED_INSERT_TARGET in setOf("EN_FIXTURE", "CHATGPT_EN", "CHATGPT_SPEECH")
    val fixedEnglishSample: Boolean get() = BuildConfig.DEBUG &&
        BuildConfig.KARROT_REVIEWED_INSERT_TARGET in setOf("EN_FIXTURE", "CHATGPT_EN")
    val speechEnglish: Boolean get() = BuildConfig.DEBUG &&
        BuildConfig.KARROT_REVIEWED_INSERT_TARGET == "CHATGPT_SPEECH"
    val chatGpt: Boolean get() = BuildConfig.DEBUG &&
        BuildConfig.KARROT_REVIEWED_INSERT_TARGET in setOf("CHATGPT_EN", "CHATGPT_SPEECH")
    internal fun oneShotFor(config: String, debug: Boolean): Boolean = debug &&
        config in setOf("KARROT", "CHATGPT_EN", "CHATGPT_SPEECH")
    val oneShot: Boolean get() = oneShotFor(BuildConfig.KARROT_REVIEWED_INSERT_TARGET, BuildConfig.DEBUG)
    val daily: Boolean get() = BuildConfig.DEBUG &&
        BuildConfig.KARROT_REVIEWED_INSERT_TARGET in setOf("DAILY", "DAILY_BOTH")
    val real: Boolean get() = oneShot || daily

    /** Metadata-only routing; all editor reads still begin at the explicit Insert tap. */
    fun select(servedPackage: String?): Boolean =
        supportsPackage(BuildConfig.KARROT_REVIEWED_INSERT_TARGET, BuildConfig.DEBUG, servedPackage)
    internal fun supportsPackage(config: String, debug: Boolean, servedPackage: String?): Boolean =
        debug && when (config) {
            "DAILY_BOTH" -> servedPackage == KARROT_PACKAGE || servedPackage == CHATGPT_PACKAGE
            else -> targetFor(config, debug) == servedPackage && servedPackage != null
        }
    internal fun routes(config: String, debug: Boolean, servedPackage: String?, mode: OutputMode): Boolean =
        routesWithCompatibility(config, debug, servedPackage, mode, false)
    internal fun routesWithCompatibility(config: String, debug: Boolean, servedPackage: String?, mode: OutputMode,
        manualCompatibility: Boolean): Boolean =
        supportsPackage(config, debug, servedPackage) && when {
            config == "DAILY_BOTH" && servedPackage == KARROT_PACKAGE -> mode != OutputMode.ENGLISH
            config == "DAILY_BOTH" && servedPackage == CHATGPT_PACKAGE ->
                mode == OutputMode.ENGLISH || manualCompatibility
            config in setOf("EN_FIXTURE", "CHATGPT_EN", "CHATGPT_SPEECH") -> mode == OutputMode.ENGLISH
            else -> mode != OutputMode.ENGLISH
        }

    internal fun admitsDraft(config: String, debug: Boolean, servedPackage: String?,
        draft: UnboundDraftState.Draft, manualCompatibility: Boolean = false): Boolean =
        routesWithCompatibility(config, debug, servedPackage, draft.mode, manualCompatibility) &&
        when (config) {
            "EN_FIXTURE", "CHATGPT_EN" ->
                draft.phase == UnboundDraftState.Phase.READY &&
                    draft.source == UnboundDraftState.Source.SAMPLE &&
                    draft.english == OutputMode.SAMPLE_ENGLISH &&
                    draft.result == OutputMode.SAMPLE_ENGLISH
            "CHATGPT_SPEECH", "DAILY_BOTH" ->
                if (servedPackage != CHATGPT_PACKAGE) true
                else if (draft.mode == OutputMode.ENGLISH)
                    draft.phase == UnboundDraftState.Phase.READY &&
                        draft.source == UnboundDraftState.Source.SPEECH &&
                        draft.result == draft.english
                else config == "DAILY_BOTH" && manualCompatibility &&
                    draft.phase == UnboundDraftState.Phase.READY &&
                    draft.source == UnboundDraftState.Source.SPEECH &&
                    draft.translationAttempt > 0 &&
                    draft.result?.let { UnboundDraftState.validKoreanResult(it) } == true
            else -> true
        }

    internal fun campaignPreferencesFor(config: String): String =
        when (config) {
            "CHATGPT_SPEECH" -> CHATGPT_SPEECH_CAMPAIGN_PREFERENCES
            "CHATGPT_EN" -> CHATGPT_CAMPAIGN_PREFERENCES
            else -> CAMPAIGN_PREFERENCES
        }

    private fun campaignPreferences(): String =
        campaignPreferencesFor(BuildConfig.KARROT_REVIEWED_INSERT_TARGET)

    fun liveCampaignAvailable(context: Context): Boolean = oneShot && runCatching {
        val app = context.applicationContext ?: context
        !app.getSharedPreferences(campaignPreferences(), Context.MODE_PRIVATE)
            .getBoolean(CONSUMED, false)
    }.getOrDefault(false)

    @Synchronized fun claimLiveDispatch(context: Context): Boolean {
        if (!oneShot) return false
        return runCatching {
            val oneShot = claim ?: run {
                val app = context.applicationContext ?: context
                val prefs = app.getSharedPreferences(campaignPreferences(), Context.MODE_PRIVATE)
                OneShotTrialClaim(object : TrialUseStore {
                    override fun consumed() = prefs.getBoolean(CONSUMED, false)
                    override fun persistConsumed() = prefs.edit().putBoolean(CONSUMED, true).commit()
                }).also { claim = it }
            }
            oneShot.claim()
        }.getOrDefault(false)
    }
}
