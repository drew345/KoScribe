package com.koscribe.prototype

/** Isolated real-editor observation. The relative replay arm supplies global no-write guards. */
internal object KarrotReadOnlyDecisionMode {
    /** Fixed codes only; no node text, identifier, or raw input type is retained. */
    internal data class NodeMetadata(val type: String, val focused: Boolean, val editable: Boolean,
        val enabled: Boolean, val visible: Boolean, val password: Boolean, val selection: String) {
        fun code(): String = "${type}_F${if (focused) 1 else 0}_E${if (editable) 1 else 0}" +
            "_EN${if (enabled) 1 else 0}_V${if (visible) 1 else 0}" +
            "_P${if (password) 1 else 0}_S$selection"
        fun changeFrom(first: NodeMetadata): String? = when {
            selection != first.selection -> "NODE_SELECTION_CHANGED"
            this != first -> "NODE_METADATA_CHANGED"
            else -> null
        }
        companion object {
            fun classify(inputType: Int, safeText: Boolean, focused: Boolean,
                editable: Boolean, enabled: Boolean = true, visible: Boolean = true,
                password: Boolean = false, selectionStart: Int = 0,
                selectionEnd: Int = 0): NodeMetadata = NodeMetadata(
                when { inputType == 0 -> "TYPE_NULL"; safeText -> "SAFE_TEXT"; else -> "OTHER" },
                focused, editable, enabled, visible, password,
                when {
                    selectionStart == 0 && selectionEnd == 0 -> "ZERO"
                    selectionStart == -1 && selectionEnd == -1 -> "UNKNOWN"
                    else -> "OTHER"
                })
        }
    }

    internal enum class EventKind { WINDOW_OR_FOCUS, TEXT, SELECTION, CONTENT, OTHER }
    internal enum class EventDecision {
        STOP_WINDOW_OR_FOCUS, STOP_TARGET_TEXT, STOP_TARGET_SELECTION, STOP_TARGET_CONTENT,
        DEFER_GENERIC_CONTENT, IGNORE
    }
    internal fun eventDecision(kind: EventKind, targetOwner: Boolean,
        genericContent: Boolean): EventDecision = when {
        kind == EventKind.WINDOW_OR_FOCUS -> EventDecision.STOP_WINDOW_OR_FOCUS
        !targetOwner -> EventDecision.IGNORE
        kind == EventKind.TEXT -> EventDecision.STOP_TARGET_TEXT
        kind == EventKind.SELECTION -> EventDecision.STOP_TARGET_SELECTION
        kind == EventKind.CONTENT && genericContent -> EventDecision.DEFER_GENERIC_CONTENT
        kind == EventKind.CONTENT -> EventDecision.STOP_TARGET_CONTENT
        else -> EventDecision.IGNORE
    }

    enum class Target(val packageName: String, val receipt: String, val scope: String,
        val action: String, val tag: String) {
        KARROT("com.towneers.www", "KARROT_READ_ONLY_DECISION_V1", "FOCUSED_KARROT_NO_WRITE",
            "com.koscribe.prototype.KARROT_READ_ONLY_DECISION_ONCE", "KoScribeKarrotDecision"),
        CHATGPT("com.openai.chatgpt", "CHATGPT_READ_ONLY_DECISION_V1", "FOCUSED_CHATGPT_NO_WRITE",
            "com.koscribe.prototype.CHATGPT_READ_ONLY_DECISION_ONCE", "KoScribeChatGPTDecision"),
        GMAIL("com.google.android.gm", "GMAIL_READ_ONLY_DECISION_V1", "FOCUSED_GMAIL_NO_WRITE",
            "com.koscribe.prototype.GMAIL_READ_ONLY_DECISION_ONCE", "KoScribeGmailDecision")
    }

    internal fun targetFor(config: String): Target? = when (config) {
        "KARROT" -> Target.KARROT
        "CHATGPT" -> Target.CHATGPT
        "GMAIL" -> Target.GMAIL
        else -> null
    }
    internal fun targetForDumpCommand(command: String): Target? = when (command) {
        "--karrot-read-only-decision-once", "--karrot-read-only-decision-status" -> Target.KARROT
        "--chatgpt-read-only-decision-once", "--chatgpt-read-only-decision-status" -> Target.CHATGPT
        "--gmail-read-only-decision-once", "--gmail-read-only-decision-status" -> Target.GMAIL
        else -> null
    }
    val target: Target? get() = targetFor(BuildConfig.READ_ONLY_DECISION_TARGET)
    val enabled: Boolean get() = BuildConfig.DEBUG && BuildConfig.KARROT_READ_ONLY_DECISION &&
        RelativeEmptyReplayMode.enabled && target != null
}
