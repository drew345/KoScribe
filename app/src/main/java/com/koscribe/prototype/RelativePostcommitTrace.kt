package com.koscribe.prototype

/** Diagnostic-only, attempt-scoped timing and first continuity failure. No editor values are retained. */
internal class RelativePostcommitTrace(private val captureGeneration: Int? = null) {
    data class InputWitness(val generation: Int?, val started: Boolean?, val info: String)
    private data class Failure(val site: String, val reason: String, val event: String, val ms: Long)
    private data class Start(val before: Int, val after: Int, val role: String,
        val restarting: Boolean, val ms: Long)
    private data class Finish(val generation: Int, val ms: Long)
    private var first: Failure? = null
    private var failureInput: InputWitness? = null
    private var frozen: String? = null
    // First callbacks remain observable after the insertion decision freezes.
    private var firstStart: Start? = null
    private var firstFinish: Finish? = null
    private var poll = 0
    private var ipc = "NONE"
    private var ipcMs: Long? = null
    private var main = "NONE"
    private var mainMs: Long? = null
    private var lastClassified = "NONE"

    @Synchronized fun fail(site: String, reason: String, event: String, elapsedMs: Long?,
        input: InputWitness? = null) {
        if (frozen != null) return
        if (first == null && elapsedMs != null) {
            first = Failure(site, reason, event, elapsedMs)
            failureInput = input
        }
    }

    /** Callback clock is relative to sole commit dispatch; observation stays bounded after stop. */
    @Synchronized fun inputStarted(before: Int, after: Int, role: String, restarting: Boolean,
        elapsedMs: Long?) {
        if (elapsedMs != null && elapsedMs in 0L..5000L && firstStart == null)
            firstStart = Start(before, after, role, restarting, elapsedMs)
    }

    @Synchronized fun inputFinished(generation: Int, elapsedMs: Long?) {
        if (elapsedMs != null && elapsedMs in 0L..5000L && firstFinish == null)
            firstFinish = Finish(generation, elapsedMs)
    }

    @Synchronized fun started(elapsedMs: Long?) {
        if (frozen != null || elapsedMs == null) return
        poll++
        ipc = "BEFORE_IPC"
        ipcMs = elapsedMs
        main = "NONE"
        mainMs = null
    }

    @Synchronized fun ipc(state: String, elapsedMs: Long?) {
        if (frozen != null) return
        if (elapsedMs != null) {
            ipc = state
            ipcMs = elapsedMs
        }
    }

    @Synchronized fun classified(state: String, elapsedMs: Long?) {
        if (frozen != null) return
        if (elapsedMs != null) {
            main = state
            mainMs = elapsedMs
            lastClassified = state
        }
    }

    @Synchronized fun lastPostRead(): String = lastClassified

    @Synchronized fun freeze(): String {
        if (frozen == null) frozen = coreSummary()
        return summary()
    }

    @Synchronized fun summary(): String {
        val failure = first
        val witness = failureInput
        val start = firstStart
        val finish = firstFinish
        return (frozen ?: coreSummary()) +
            " POST_INPUT_CAPTURE_GEN=${captureGeneration ?: "NA"}" +
            " POST_INPUT_FAIL_GEN=${witness?.generation ?: "NA"}" +
            " POST_INPUT_FAIL_STARTED=${when (witness?.started) { true -> "YES"; false -> "NO"; null -> "NA" }}" +
            " POST_INPUT_FAIL_INFO=${witness?.info ?: "NA"}" +
            " POST_INPUT_FIRST_START=${start?.let {
                "G${it.before}_TO_${it.after}_${it.role}_${if (it.restarting) "RESTART" else "NEW"}" +
                    "_D${it.ms}_${failureDelta(it.ms, failure)}"
            } ?: "NA"}" +
            " POST_INPUT_FIRST_FINISH=${finish?.let {
                "G${it.generation}_D${it.ms}_${failureDelta(it.ms, failure)}"
            } ?: "NA"}"
    }

    private fun coreSummary(): String {
        val failure = first
        return "POSTCOMMIT_FIRST_SITE=${failure?.site ?: "NONE"}" +
            " POSTCOMMIT_FIRST_REASON=${failure?.reason ?: "NONE"}" +
            " POSTCOMMIT_FIRST_EVENT=${failure?.event ?: "NONE"}" +
            " POSTCOMMIT_FIRST_MS=${failure?.ms ?: "NA"}" +
            " POSTREAD_POLL=$poll POSTREAD_IPC=$ipc POSTREAD_IPC_MS=${ipcMs ?: "NA"}" +
            " POSTREAD_MAIN=$main POSTREAD_MAIN_MS=${mainMs ?: "NA"}"
    }

    private fun failureDelta(ms: Long, failure: Failure?): String = when {
        failure == null -> "FNA"
        ms < failure.ms -> "BEFORE_F${failure.ms - ms}"
        ms > failure.ms -> "AFTER_F${ms - failure.ms}"
        else -> "AT_F0"
    }
}
