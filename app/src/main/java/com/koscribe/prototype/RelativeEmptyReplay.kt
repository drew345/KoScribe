package com.koscribe.prototype

import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.EditorInfo
import java.util.ArrayDeque

/** Isolated, API-free observation of the writer's exact Evidence transitions. No nodes or text. */
internal object RelativeEmptyReplayMode {
    val enabled: Boolean get() = BuildConfig.DEBUG && BuildConfig.RELATIVE_EMPTY_REPLAY
}

internal class RelativeEmptyReplay(private val evidence: RelativeEmptyPolicy.Evidence,
    private val safeType: (Int) -> Boolean, private val signedFixture: () -> Boolean,
    private val clock: () -> Long = { SystemClock.uptimeMillis() }) {
    private val rows = ArrayDeque<String>()
    private var sequence = 0L
    private var dropped = 0L
    private var generation = 0
    private var latestCallbackReceipt: Long? = null
    private var lastDirtySetter = "NONE"
    private var lastClearer = "NONE"

    fun start(info: EditorInfo, restarting: Boolean) {
        if (info.packageName == RelativeEmptyInsertMode.PACKAGE &&
            signedFixture() && safeType(info.inputType))
            startOwned(info.initialSelStart, info.initialSelEnd, restarting)
        else startOther(restarting)
    }

    @Synchronized fun startOwned(start: Int, end: Int, restarting: Boolean = false) {
        generation++
        latestCallbackReceipt = null
        val before = evidence.current()
        evidence.start(generation, start, end)
        lastClearer = "INPUT_START"
        append("INPUT_START", if (restarting) "OWN_RESTART" else "OWN_START",
            before, evidence.current(), "UNKNOWN")
    }

    @Synchronized fun startOther(restarting: Boolean = false) {
        generation++
        latestCallbackReceipt = null
        val before = evidence.current()
        evidence.clear()
        lastClearer = "INPUT_START"
        append("INPUT_START_OTHER", if (restarting) "OTHER_RESTART" else "NO_OWN_EVIDENCE",
            before, null, "UNKNOWN")
    }

    @Synchronized fun finish() {
        val before = evidence.current()
        evidence.clear()
        latestCallbackReceipt = null
        lastClearer = "INPUT_FINISH"
        append("INPUT_FINISH", "EVIDENCE_CLEARED", before, null, "UNKNOWN")
    }

    @Synchronized fun update(start: Int, end: Int, candidatesStart: Int, candidatesEnd: Int,
        receipt: Long = clock()) {
        val before = evidence.current()
        // External callbacks have no replay evidence and are neither retained nor traced.
        if (before == null) return
        latestCallbackReceipt = receipt
        evidence.update(generation, start, end, candidatesStart, candidatesEnd)
        val after = evidence.current()
        val reason = when {
            before.generation != generation -> "GENERATION_MISMATCH"
            before.unresolvedMutation && after?.unresolvedMutation == false -> "CALLBACK_CLEARED_DIRTY"
            before.unresolvedMutation && after?.unresolvedMutation == true -> "DIRTY_RETAINED"
            else -> "CALLBACK_CURRENT_GEN"
        }
        if (before.unresolvedMutation && after?.unresolvedMutation == false)
            lastClearer = "INPUT_UPDATE"
        append("INPUT_UPDATE", reason, before, after, "UNKNOWN", receipt)
    }

    /** Mirrors the production package-only event filter; event source is never requested here. */
    fun event(event: AccessibilityEvent): Long? {
        if (event.packageName?.toString() != RelativeEmptyInsertMode.PACKAGE || !signedFixture()) return null
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) return textEvent(event.eventTime)
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED)
            selectionEvent(event.fromIndex, event.toIndex, event.eventTime)
        return null
    }

    @Synchronized fun latestSequence(): Long = sequence

    @Synchronized fun textEvent(eventTime: Long): Long {
        val before = evidence.current()
        val eventRelation = relation(eventTime)
        evidence.textChanged()
        if (before != null) lastDirtySetter = "TEXT_CHANGED"
        append("TEXT_CHANGED", if (before == null) "NO_OWN_EVIDENCE" else "TEXT_SET_DIRTY",
            before, evidence.current(), eventRelation)
        return sequence
    }

    @Synchronized fun selectionEvent(start: Int, end: Int, eventTime: Long) {
        val before = evidence.current()
        val eventRelation = relation(eventTime)
        val matched = before != null && start >= 0 && end >= 0 &&
            start == before.start && end == before.end
        evidence.selectionEvent(start, end)
        if (before != null && !matched) lastDirtySetter = "SELECTION_MISMATCH"
        append(if (before == null) "SELECTION_UNBOUND" else if (matched) "SELECTION_MATCH"
            else "SELECTION_MISMATCH", when {
            before == null -> "NO_OWN_EVIDENCE"
            matched -> "COMPATIBLE_NO_CHANGE"
            else -> "MISMATCH_SET_DIRTY"
        }, before, evidence.current(), eventRelation)
    }

    private fun relation(eventTime: Long): String = latestCallbackReceipt?.let { callback -> when {
            eventTime <= 0L -> "UNKNOWN"
            eventTime < callback -> "BEFORE"
            eventTime == callback -> "EQUAL"
            else -> "AFTER"
        } } ?: "UNKNOWN"

    @Synchronized fun interrupt() {
        val before = evidence.current()
        evidence.clear()
        latestCallbackReceipt = null
        lastClearer = "SERVICE_INTERRUPT"
        append("SERVICE_INTERRUPT", "EVIDENCE_CLEARED", before, null, "UNKNOWN")
    }

    @Synchronized fun status(effectSummary: String): String {
        val current = evidence.current()
        val header = "RELATIVE_EMPTY_REPLAY_V1 ARM=${if (RelativeEmptyReplayMode.enabled) "ON" else "OFF"}" +
            " GEN=$generation UPDATES=${current?.updates ?: "NA"}" +
            " CURRENT_SOURCE=${current?.source?.name ?: "NONE"}" +
            " SHAPE=${shape(current)} POSITION=${position(current)}" +
            " COMPOSITION=${current?.composition?.name ?: "NONE"}" +
            " UNRESOLVED=${dirty(current)} ADMIT=${yes(RelativeEmptyPolicy.admits(current))}" +
            " DIRTY_REASON=${if (current?.unresolvedMutation == true) lastDirtySetter else "NONE"}" +
            " LAST_DIRTY_SETTER=$lastDirtySetter LAST_CLEARER=$lastClearer" +
            " SIGNED_FIXTURE=${yes(signedFixture())}" + effectSummary +
            " TRACE_ROWS=${rows.size} DROPPED=$dropped"
        return if (rows.isEmpty()) header else header + "\n" + rows.joinToString("\n")
    }

    private fun append(kind: String, reason: String, before: RelativeEmptyPolicy.Selection?,
        after: RelativeEmptyPolicy.Selection?, eventRelation: String, receipt: Long = clock()) {
        sequence++
        val row = "ROW SEQ=$sequence KIND=$kind REASON=$reason GEN=$generation AT_MS=$receipt" +
            " SOURCE=${after?.source?.name ?: "NONE"}" +
            " SHAPE=${shape(after)} POSITION=${position(after)}" +
            " COMPOSITION=${after?.composition?.name ?: "NONE"}" +
            " UPDATES=${after?.updates ?: "NA"}" +
            " DIRTY_BEFORE=${dirty(before)} DIRTY_AFTER=${dirty(after)}" +
            " ADMIT=${yes(RelativeEmptyPolicy.admits(after))}" +
            " EVENT_VS_CALLBACK=$eventRelation"
        if (rows.size == 128) { rows.removeFirst(); dropped++ }
        rows.addLast(row)
    }

    private fun dirty(selection: RelativeEmptyPolicy.Selection?): String = when {
        selection == null -> "NA"
        selection.unresolvedMutation -> "YES"
        else -> "NO"
    }
    private fun yes(value: Boolean) = if (value) "YES" else "NO"
    private fun shape(selection: RelativeEmptyPolicy.Selection?): String = when {
        selection == null -> "UNKNOWN"
        selection.start < 0 || selection.end < 0 || selection.end < selection.start -> "INVALID"
        selection.start == selection.end -> "COLLAPSED"
        else -> "RANGE"
    }
    private fun position(selection: RelativeEmptyPolicy.Selection?): String = when {
        selection == null -> "UNKNOWN"
        selection.start < 0 || selection.end < 0 -> "NEGATIVE"
        selection.start == 0 && selection.end == 0 -> "ZERO"
        else -> "NONZERO"
    }
}
