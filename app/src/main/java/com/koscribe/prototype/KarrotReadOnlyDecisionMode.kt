package com.koscribe.prototype

/** Isolated real-editor observation. The relative replay arm supplies global no-write guards. */
internal object KarrotReadOnlyDecisionMode {
    enum class Target(val packageName: String, val receipt: String, val scope: String,
        val action: String, val tag: String) {
        KARROT("com.towneers.www", "KARROT_READ_ONLY_DECISION_V1", "FOCUSED_KARROT_NO_WRITE",
            "com.koscribe.prototype.KARROT_READ_ONLY_DECISION_ONCE", "KoScribeKarrotDecision"),
        CHATGPT("com.openai.chatgpt", "CHATGPT_READ_ONLY_DECISION_V1", "FOCUSED_CHATGPT_NO_WRITE",
            "com.koscribe.prototype.CHATGPT_READ_ONLY_DECISION_ONCE", "KoScribeChatGPTDecision")
    }

    val target: Target? get() = when (BuildConfig.READ_ONLY_DECISION_TARGET) {
        "KARROT" -> Target.KARROT
        "CHATGPT" -> Target.CHATGPT
        else -> null
    }
    val enabled: Boolean get() = BuildConfig.DEBUG && BuildConfig.KARROT_READ_ONLY_DECISION &&
        RelativeEmptyReplayMode.enabled && target != null
}
