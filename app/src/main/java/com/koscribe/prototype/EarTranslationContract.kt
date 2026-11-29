package com.koscribe.prototype

import android.net.Uri

internal object EarTranslationContract {
    const val AUTHORITY = "com.koscribe.prototype.eartranslations"
    const val EAR_PACKAGE = "local.koreanear"
    const val LINK_ACTION = "com.koscribe.prototype.action.LINK_EAR_TEST"
    const val EAR_CERT_SHA256 = "b4c26cff5746a26bf68eaf98644269f8575ad5223414c6f3e5f04f3245656324"
    val URI: Uri by lazy { Uri.parse("content://$AUTHORITY/sentences") }
    val COLUMNS = arrayOf("_id", "korean")
    const val SELECTION = "_id > ?"
    const val PAGE_SIZE = 100

    fun afterId(selection: String?, args: Array<out String>?, sortOrder: String?): Long {
        require(sortOrder == null) { "Sorting is fixed to ascending _id" }
        if (selection == null && args == null) return 0L
        require(selection == SELECTION && args?.size == 1) { "Only an _id cursor is supported" }
        val value = args.single()
        require(value.isNotEmpty() && value.all { it in '0'..'9' }) { "Invalid _id cursor" }
        return value.toLongOrNull()?.also { require(it >= 0) } ?: throw IllegalArgumentException("Invalid _id cursor")
    }

    fun validProjection(projection: Array<out String>?): Boolean =
        projection == null || projection.contentEquals(COLUMNS)

    fun trustedCaller(packages: Array<out String>, signingCertificateMatches: Boolean): Boolean =
        EAR_PACKAGE in packages && signingCertificateMatches

    fun eligible(draft: UnboundDraftState.Draft, reason: String): String? {
        if (draft.source != UnboundDraftState.Source.SPEECH ||
            draft.mode == OutputMode.ENGLISH ||
            reason !in setOf("INSERT_CONFIRMED", "COPIED")) return null
        if (reason == "INSERT_CONFIRMED" && draft.phase != UnboundDraftState.Phase.UNCERTAIN)
            return null
        if (reason == "COPIED" && draft.phase !in setOf(UnboundDraftState.Phase.READY,
                UnboundDraftState.Phase.UNCERTAIN)) return null
        val korean = draft.result ?: return null
        if (!UnboundDraftState.validKoreanResult(korean) ||
            korean.none { it in '\uac00'..'\ud7a3' || it in '\u1100'..'\u11ff' || it in '\u3130'..'\u318f' }) return null
        return korean
    }
}
