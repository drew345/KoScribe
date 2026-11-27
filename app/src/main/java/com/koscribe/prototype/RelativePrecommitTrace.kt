package com.koscribe.prototype

/** Passive signed-fixture receipt for the existing relative-empty writer's two precommit reads. */
internal class RelativePrecommitTrace(private val captureGeneration: Int) {
    data class InputWitness(val generation: Int?, val started: Boolean?, val info: String)
    private data class Failure(val site: String, val reason: String, val input: InputWitness?)
    private enum class Read2 { NOT_REACHED, ENTERED, IPC_ENTERED, IPC_RETURNED, SAMPLE_READY }

    private var reads = 0
    private var read2 = Read2.NOT_REACHED
    private var first: Failure? = null
    private var earlyStart = "NONE"
    private var earlyFinish = "NONE"

    @Synchronized fun beginRead(): Boolean {
        reads++
        if (reads == 2) read2 = Read2.ENTERED
        return reads == 2
    }

    @Synchronized fun ipcEntered(second: Boolean) {
        if (second && first == null) read2 = Read2.IPC_ENTERED
    }

    @Synchronized fun ipcReturned(second: Boolean) {
        if (second && first == null) read2 = Read2.IPC_RETURNED
    }

    @Synchronized fun sampleReady(second: Boolean) {
        if (second && first == null) read2 = Read2.SAMPLE_READY
    }

    @Synchronized fun fail(site: String, reason: String, witness: InputWitness?) {
        if (first == null) first = Failure(code(site), code(reason), witness)
    }

    /** Only callbacks before the first failure during read two count as early evidence. */
    @Synchronized fun inputStarted(before: Int, after: Int, fixture: Boolean, restarting: Boolean) {
        if (read2 == Read2.NOT_REACHED || read2 == Read2.SAMPLE_READY || first != null ||
            earlyStart != "NONE") return
        earlyStart = "G${before}_TO_${after}_${if (fixture) "FIXTURE" else "OTHER"}_" +
            if (restarting) "RESTART" else "NEW"
    }

    @Synchronized fun inputFinished(generation: Int) {
        if (read2 == Read2.NOT_REACHED || read2 == Read2.SAMPLE_READY || first != null ||
            earlyFinish != "NONE") return
        earlyFinish = "G$generation"
    }

    @Synchronized fun summary(): String {
        val witness = first?.input
        val started = when (witness?.started) { true -> "YES"; false -> "NO"; null -> "NA" }
        val oldSession = when {
            witness?.generation == null || witness.started == null || witness.info == "NA" -> "INCONCLUSIVE"
            !witness.started || witness.info == "MISSING" -> "ABSENT"
            witness.generation == captureGeneration && witness.info == "SAME" -> "EXACT"
            else -> "OTHER"
        }
        val evidence = if (read2 == Read2.SAMPLE_READY ||
            (read2 == Read2.IPC_RETURNED && first?.site == "READ_AFTER_IPC" &&
                first?.reason == "NODE_IDENTITY" && oldSession != "INCONCLUSIVE"))
            "COMPLETE" else "INCONCLUSIVE"
        return "PRECOMMIT_TRACE=ON SECOND_READ=${read2.name}" +
            " FIRST_SITE=${first?.site ?: "NONE"} FIRST_REASON=${first?.reason ?: "NONE"}" +
            " CAPTURE_GEN=$captureGeneration FAIL_GEN=${witness?.generation ?: "NA"}" +
            " FAIL_STARTED=$started FAIL_INFO=${witness?.info ?: "NA"}" +
            " OLD_SESSION=$oldSession EARLY_START=$earlyStart EARLY_FINISH=$earlyFinish" +
            " EVIDENCE=$evidence"
    }

    private fun code(value: String): String = if (value.isNotBlank() && value.length <= 64 &&
        value.all { it in 'A'..'Z' || it in '0'..'9' || it == '_' }) value else "OTHER"
}
