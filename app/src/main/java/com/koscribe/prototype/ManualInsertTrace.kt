package com.koscribe.prototype

/** RAM-only, fixed-code receipts for explicit manual Insert taps. No editor data is retained. */
internal class ManualInsertTrace(private val limit: Int = 8) {
    companion object {
        /** Reduce existing node/EditorInfo flags to stable, identifier-free categories. */
        fun mismatchCode(detail: String): String = "NODE_EDITOR_MISMATCH_" + when {
            detail in setOf("MANUAL_NODE_BEFORE_READ", "MANUAL_TARGET_BEFORE_READ",
                "MANUAL_SESSION_AFTER_READ", "MANUAL_WINDOW_AFTER_READ",
                "MANUAL_NODE_AFTER_READ") -> detail
            detail.startsWith("ROOT_") && "_WINDOW_0" in detail -> "ROOT_WINDOW"
            detail.startsWith("ROOT_") && "_PACKAGE_0" in detail -> "ROOT_PACKAGE"
            detail.startsWith("FOCUS_EDITOR_") && "_WINDOW_0" in detail -> "FOCUS_EDITOR_WINDOW"
            detail.startsWith("FOCUS_EDITOR_") -> "FOCUS_EDITOR_TYPE"
            detail.startsWith("FOCUS_") && "_FOCUSED_0" in detail -> "FOCUS_NOT_FOCUSED"
            detail.startsWith("FOCUS_") && "_EDITABLE_0" in detail -> "FOCUS_NOT_EDITABLE"
            detail.startsWith("FOCUS_") && "_PACKAGE_0" in detail -> "FOCUS_PACKAGE"
            else -> "OTHER_MISMATCH"
        }
    }
    enum class Stage { ENTRY, INITIAL, FINAL_PRECOMMIT, COMMIT, POSTCOMMIT }
    enum class Route { UNRESOLVED, ORDINARY, RELATIVE, REVIEWED, FOCUSED_EMPTY }
    enum class Commit { NO, REQUESTED }
    enum class Outcome { ACTIVE, REFUSED, CANCELLED, CONFIRMED, UNCERTAIN }

    data class Snapshot(
        val number: Int,
        val route: Route,
        val stage: Stage,
        val initial: String,
        val final: String,
        val first: String,
        val commit: Commit,
        val outcome: Outcome,
        val contentDeferred: Boolean
    ) {
        fun code(): String = "MANUAL_INSERT_V1 A$number ROUTE=${route.name} STAGE=${stage.name} " +
            "INITIAL=$initial FINAL=$final FIRST=$first COMMIT=${commit.name} OUTCOME=${outcome.name}" +
            if (contentDeferred) " CONTENT=DEFERRED" else ""
    }

    inner class Attempt internal constructor(val number: Int) {
        private var route = Route.UNRESOLVED
        private var stage = Stage.ENTRY
        private var initial = "NOT_RUN"
        private var final = "NOT_RUN"
        private var first = "NONE"
        private var commit = Commit.NO
        private var outcome = Outcome.ACTIVE
        private var contentDeferred = false

        fun route(next: Route) = synchronized(this@ManualInsertTrace) {
            if (outcome == Outcome.ACTIVE && route == Route.UNRESOLVED) route = next
        }

        /** The first focused node selects the empty-field path before any content observation. */
        fun focusedEmpty() = synchronized(this@ManualInsertTrace) {
            if (outcome == Outcome.ACTIVE && route == Route.ORDINARY && stage == Stage.INITIAL &&
                initial == "NOT_RUN" && first == "NONE" && commit == Commit.NO)
                route = Route.FOCUSED_EMPTY
        }

        fun stage(next: Stage) = synchronized(this@ManualInsertTrace) {
            if (outcome == Outcome.ACTIVE && next.ordinal > stage.ordinal) stage = next
        }

        fun observation(code: String) = synchronized(this@ManualInsertTrace) {
            if (outcome != Outcome.ACTIVE) return@synchronized
            val fixed = safeCode(code)
            if (stage == Stage.INITIAL) initial = fixed
            if (stage == Stage.FINAL_PRECOMMIT) final = fixed
            if (fixed != "READY") failLocked("OBS_$fixed")
        }

        fun failure(code: String) = synchronized(this@ManualInsertTrace) {
            if (outcome == Outcome.ACTIVE) failLocked(safeCode(code))
        }

        fun deferredContentChange() = synchronized(this@ManualInsertTrace) {
            if (outcome == Outcome.ACTIVE && (route == Route.ORDINARY || route == Route.FOCUSED_EMPTY) &&
                first == "NONE" && commit == Commit.NO) contentDeferred = true
        }

        private fun failLocked(code: String) {
            if (first == "NONE") first = "${stage.name}_$code"
        }

        fun requested() = synchronized(this@ManualInsertTrace) {
            if (outcome == Outcome.ACTIVE) {
                commit = Commit.REQUESTED
                stage = Stage.COMMIT
            }
        }

        fun finish(result: Outcome, code: String? = null) = synchronized(this@ManualInsertTrace) {
            require(result != Outcome.ACTIVE)
            if (outcome != Outcome.ACTIVE) return@synchronized
            if (code != null) failLocked(safeCode(code))
            // A requested write can outlive its draft or service; cleanup cannot prove it absent.
            outcome = if (result == Outcome.CANCELLED && commit == Commit.REQUESTED)
                Outcome.UNCERTAIN else result
            active.remove(this)
            recent.add(snapshotLocked())
            recent.sortBy { it.number }
            if (recent.size > limit) recent.removeAt(0)
        }

        private fun snapshotLocked() = Snapshot(number, route, stage, initial, final, first,
            commit, outcome, contentDeferred)
        fun snapshot(): Snapshot = synchronized(this@ManualInsertTrace) { snapshotLocked() }
    }

    private var nextNumber = 0
    private val active = mutableListOf<Attempt>()
    private val recent = mutableListOf<Snapshot>()

    init { require(limit > 0) }

    fun begin(): Attempt = synchronized(this) {
        while (active.size >= limit) active.first().finish(Outcome.CANCELLED, "TRACE_OVERFLOW")
        Attempt(++nextNumber).also(active::add)
    }

    fun diagnostics(): String = synchronized(this) {
        val current = active.lastOrNull()?.snapshot()
        val terminal = recent.lastOrNull()
        val latest = listOfNotNull(current, terminal).maxByOrNull { it.number }
        "Manual insert receipt latest: ${latest?.code() ?: "NONE"}\n" +
            "Recent manual insert receipts:\n" +
            if (recent.isEmpty()) "none" else recent.asReversed().joinToString("\n") { it.code() }
    }

    private val observationCodes = setOf(
        "NOT_CHECKED", "LOCKED", "NO_INPUT_METHOD", "INPUT_NOT_STARTED", "NO_EDITOR_INFO",
        "NO_INPUT_CONNECTION", "UNSUPPORTED_EDITOR_TYPE", "NO_FOCUSED_APP_WINDOW",
        "MULTIPLE_FOCUSED_APP_WINDOWS", "WRONG_DISPLAY", "OWN_EDITOR", "NO_FOCUSED_NODE",
        "NODE_EDITOR_MISMATCH", "NODE_DISABLED", "PROTECTED_OR_NON_TEXT_NODE",
        "SURROUNDING_UNAVAILABLE", "UNKNOWN_TEXT_OFFSET", "SELECTION_NOT_COLLAPSED",
        "NODE_CARET_MISMATCH", "POSTCOMMIT_REFRESH_FAILED", "POSTCOMMIT_TARGET_CHANGED",
        "ACTIVE_COMPOSITION", "CALLBACK_CARET_MISMATCH", "NODE_CLASS_UNKNOWN",
        "SNAPSHOT_INVALID", "READY"
    )
    private val manualDetails = setOf("MANUAL_NODE_BEFORE_READ", "MANUAL_TARGET_BEFORE_READ",
        "MANUAL_SESSION_AFTER_READ", "MANUAL_WINDOW_AFTER_READ", "MANUAL_NODE_AFTER_READ",
        "ROOT_WINDOW", "ROOT_PACKAGE", "FOCUS_EDITOR_WINDOW", "FOCUS_EDITOR_TYPE",
        "FOCUS_NOT_FOCUSED", "FOCUS_NOT_EDITABLE", "FOCUS_PACKAGE", "OTHER_MISMATCH")
    private val fixedFailures = setOf(
        "PROBE_BLOCKED", "RESULT_EDIT_ACTIVE", "STABLE_SESSION_ACTIVE", "DRAFT_MISSING",
        "ENTRY_NOT_READY", "STALE_PANEL", "RESULT_MISSING", "RESULT_NOT_SINGLE_LINE", "BUBBLE_UNAVAILABLE",
        "BUBBLE_UNVERIFIED", "RESULT_TOO_LONG_OR_UNSAFE", "CAPTURE_REJECTED",
        "RESULT_REJECTED", "PRECOMMIT_STALE", "TARGET_CHANGED", "DRAFT_CHANGED",
        "INPUT_STARTED", "INPUT_FINISHED", "EVENT_WINDOWS_CHANGED", "EVENT_WINDOW_STATE_CHANGED",
        "EVENT_FOCUS_CHANGED", "EVENT_TARGET_TEXT_CHANGED", "EVENT_TARGET_SELECTION_CHANGED",
        "EVENT_TARGET_CONTENT_CHANGED", "SERVICE_DESTROYED", "DRAFT_ENDED", "TRACE_OVERFLOW",
        "POST_WINDOW_OR_FOCUS_CHANGED", "POST_INPUT_STARTED", "POST_INPUT_FINISHED",
        "POST_COMMIT_EXCEPTION", "POST_HOST_CHANGED", "POST_TARGET_CHANGED",
        "POST_COMPOSED_POSTCONTEXT_UNCONFIRMED", "POST_ORIGINAL_CONTEXT_LOST",
        "POST_POSTCONTEXT_UNCONFIRMED", "EXPERIMENT_BLOCKED", "REVIEWED_REFUSED",
        "DRAFT_ALREADY_ATTEMPTED", "REVIEWED_NOT_READY", "LIVE_DISPATCH_CONSUMED",
        "EN_TRIAL_TARGET_OR_MODE_MISMATCH",
        "RELATIVE_CAPTURE_REFUSED", "RELATIVE_PRECOMMIT_REFUSED", "RELATIVE_COMMIT_DEADLINE",
        "COMMIT_PRECONDITION_CHANGED", "REVIEWED_TARGET_CHANGED"
    )

    private fun knownObservation(code: String): Boolean = code in observationCodes ||
        (code.startsWith("NODE_EDITOR_MISMATCH_") &&
            code.removePrefix("NODE_EDITOR_MISMATCH_") in manualDetails)

    /** Unknown or future input becomes a fixed category; never render a supplied value. */
    private fun safeCode(code: String): String = when {
        code.length > 96 -> "OTHER"
        code in observationCodes || code in fixedFailures -> code
        code in GuardFailure.entries.map { it.name } -> code
        code.startsWith("GUARD_") && code.removePrefix("GUARD_") in
            GuardFailure.entries.map { it.name } -> code
        knownObservation(code) -> code
        code.startsWith("POST_OBS_") &&
            knownObservation(code.removePrefix("POST_OBS_")) -> code
        else -> "OTHER"
    }
}
