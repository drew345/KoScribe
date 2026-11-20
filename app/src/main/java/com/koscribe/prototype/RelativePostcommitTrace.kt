package com.koscribe.prototype

/** Diagnostic-only, attempt-scoped timing and first continuity failure. No editor values are retained. */
internal class RelativePostcommitTrace {
    private data class Failure(val site: String, val reason: String, val event: String, val ms: Long)
    private var first: Failure? = null
    private var frozen: String? = null
    private var poll = 0
    private var ipc = "NONE"
    private var ipcMs: Long? = null
    private var main = "NONE"
    private var mainMs: Long? = null
    private var lastClassified = "NONE"

    @Synchronized fun fail(site: String, reason: String, event: String, elapsedMs: Long?) {
        if (frozen != null) return
        if (first == null && elapsedMs != null) first = Failure(site, reason, event, elapsedMs)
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
        if (frozen == null) frozen = summary()
        return frozen!!
    }

    @Synchronized fun summary(): String {
        frozen?.let { return it }
        val failure = first
        return "POSTCOMMIT_FIRST_SITE=${failure?.site ?: "NONE"}" +
            " POSTCOMMIT_FIRST_REASON=${failure?.reason ?: "NONE"}" +
            " POSTCOMMIT_FIRST_EVENT=${failure?.event ?: "NONE"}" +
            " POSTCOMMIT_FIRST_MS=${failure?.ms ?: "NA"}" +
            " POSTREAD_POLL=$poll POSTREAD_IPC=$ipc POSTREAD_IPC_MS=${ipcMs ?: "NA"}" +
            " POSTREAD_MAIN=$main POSTREAD_MAIN_MS=${mainMs ?: "NA"}"
    }
}
