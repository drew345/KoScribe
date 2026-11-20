package com.koscribe.prototype

/** Process-only, code-only receipts for one explicitly armed Instagram review return. */
internal class InstagramReviewObserver {
    enum class Surface { DM, COMMENT }
    data class Key(val windowId: Int, val sourceHash: Int, val viewId: String?,
        val className: String, val fieldId: Int, val inputType: Int)
    data class Sample(val code: String, val key: Key? = null, val generation: Int = -1,
        val caret: String = "UNKNOWN", val content: String = "UNREAD")

    private var surface: Surface? = null
    private var draft: String? = null
    private var baseline: Sample? = null
    private var immediate: Sample? = null
    private var settled: Sample? = null
    private var refocused: Sample? = null
    @Volatile private var phase = "IDLE"
    @Volatile private var published = "INSTAGRAM_REVIEW_OBSERVER_V1 PHASE=IDLE SCOPE=FOCUSED_EMPTY_NO_WRITE"

    fun draftId(): String? = draft
    fun phase(): String = phase
    fun selectedSurface(): Surface? = surface
    fun baselineKey(): Key? = baseline?.key
    fun status(): String = published

    fun arm(requested: Surface, first: Sample) {
        if (phase != "IDLE") return
        surface = requested
        draft = null
        baseline = first
        immediate = null
        settled = null
        refocused = null
        phase = "ARMED"
        publish()
    }

    fun opened(id: String): Boolean {
        if (phase != "ARMED") return false
        draft = id
        phase = "REVIEW"
        publish()
        return true
    }

    fun returnedImmediate(id: String, sample: Sample): Boolean {
        if (phase != "REVIEW" || draft != id) return false
        immediate = sample
        phase = "RETURN_IMMEDIATE"
        publish()
        return true
    }

    fun returnedSettled(id: String, sample: Sample): Boolean {
        if (phase != "RETURN_IMMEDIATE" || draft != id) return false
        settled = sample
        phase = "SETTLED"
        publish()
        return true
    }

    fun refocus(sample: Sample): Boolean {
        if (phase != "SETTLED" || surface != Surface.COMMENT) return false
        refocused = sample
        phase = "REFOCUSED"
        publish()
        return true
    }

    fun failed(reason: String) {
        if (phase != "IDLE" && phase != "ARMED") return
        phase = "FAILED_" + token(reason)
        publish()
    }

    fun ended(reason: String) {
        if (phase != "REVIEW" && phase != "RETURN_IMMEDIATE" &&
            phase != "SETTLED" && phase != "REFOCUSED") return
        phase = "ENDED_" + token(reason)
        publish()
    }

    fun clear() {
        surface = null
        draft = null
        baseline = null
        immediate = null
        settled = null
        refocused = null
        phase = "IDLE"
        publish()
    }

    private fun comparison(before: Sample?, after: Sample?): String {
        val input = if (before == null || after == null || before.generation < 0 ||
            after.generation < 0) "UNKNOWN"
            else if (before.generation == after.generation) "SAME" else "CHANGED"
        if (before?.key == null || after?.key == null)
            return "WINDOW=UNKNOWN FIELD_KEY=UNKNOWN INPUT=$input"
        val window = if (before.key.windowId == after.key.windowId) "SAME" else "CHANGED"
        val field = if (before.key == after.key) "SAME" else "CHANGED"
        return "WINDOW=$window FIELD_KEY=$field INPUT=$input"
    }

    private fun token(value: String): String =
        if (value.length in 1..64 && value.all { it in 'A'..'Z' || it in '0'..'9' || it == '_' })
            value else "INVALID_TOKEN"

    private fun code(label: String, sample: Sample?): String = if (sample == null) "$label=NOT_SAMPLED"
        else "$label=${token(sample.code)} GEN=${if (sample.generation < 0) "UNKNOWN" else sample.generation}" +
            " KEY=${if (sample.key == null) "UNKNOWN" else "PRESENT"}" +
            " CARET=${token(sample.caret)} CONTENT=${token(sample.content)}"

    private fun publish() {
        published = "INSTAGRAM_REVIEW_OBSERVER_V1 PHASE=$phase" +
            " SURFACE=${surface?.name ?: "NONE"} SURFACE_SOURCE=USER_DECLARED" +
            " PATH=NORMAL_REVIEW_RETURN_CAPTURE_SUBSET_1_1 SOURCE_FREEZE=PRE_AND_POST_READ" +
            " ${code("BASE", baseline)} ${code("IMMEDIATE", immediate)}" +
            " ${code("SETTLED", settled)} ${code("REFOCUS", refocused)}" +
            " BASE_TO_IMMEDIATE=${comparison(baseline, immediate)}" +
            " BASE_TO_SETTLED=${comparison(baseline, settled)}" +
            " SETTLED_TO_REFOCUS=${comparison(settled, refocused)}" +
            " DESTINATION_WRITES=DISABLED_BY_BUILD"
    }
}
