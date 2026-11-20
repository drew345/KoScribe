package com.koscribe.prototype

import android.accessibilityservice.InputMethod
import android.app.KeyguardManager
import android.os.Handler
import android.os.PowerManager
import android.os.SystemClock
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.view.inputmethod.EditorInfo
import java.util.concurrent.atomic.AtomicBoolean

internal object RelativeEmptyCompareMode {
    const val ARM_COMMAND = "--relative-empty-compare-arm"
    const val TAP_ARM_COMMAND = "--relative-empty-tap-arm"
    const val TAP_CHECK_COMMAND = "--relative-empty-tap-check"
    val enabled: Boolean get() = RelativeEmptyReplayMode.enabled && BuildConfig.RELATIVE_EMPTY_COMPARE
}

internal enum class RelativeEmptyComparisonResult {
    REPORTED_EMPTY_AT_ZERO, REPORTED_NONEMPTY, INCONCLUSIVE, UNAVAILABLE;

    companion object {
        /** A relative snapshot can hide selected text and cannot identify a mutation. */
        fun classify(length: Int, offset: Int, start: Int, end: Int): RelativeEmptyComparisonResult =
            when {
                length !in 0..2 || offset < -1 || start !in 0..length ||
                    end !in start..length -> INCONCLUSIVE
                length > 0 -> REPORTED_NONEMPTY
                offset == 0 || offset == -1 -> REPORTED_EMPTY_AT_ZERO
                else -> INCONCLUSIVE
            }
    }
}

/** Separate diagnostic. No sample feeds the replay evidence or any destination transaction. */
internal class RelativeEmptyComparison(
    private val service: KoScribeService,
    private val main: Handler,
    private val signedFixture: () -> Boolean,
    private val input: () -> Input?,
    private val safeType: (Int) -> Boolean,
    private val replaySequence: () -> Long,
    private val evidence: () -> RelativeEmptyPolicy.Selection?
) {
    data class Input(val generation: Int, val info: EditorInfo,
        val connection: InputMethod.AccessibilityInputConnection)

    // Framework handles are retained only for the bounded signed-fixture arm/read to compare
    // identity. The observer never accesses node/event text or retains connection response text.
    private data class Frame(val input: Input, val window: Int, val root: AccessibilityNodeInfo,
        val node: AccessibilityNodeInfo, val field: Int, val type: Int)
    private data class Arm(val generation: Int, val field: Int, val window: Int,
        val root: AccessibilityNodeInfo, val node: AccessibilityNodeInfo, val expires: Long) {
        fun matches(frame: Frame): Boolean = frame.input.generation == generation &&
            frame.window == window && frame.root == root && frame.node == node
    }
    private data class Trigger(val seq: Long, val generation: Int, val eventTime: Long,
        val receipt: Long, val cachedZero: Boolean)
    private class Ticket(val deadline: Long) {
        val live = AtomicBoolean(true)
        @Volatile var readStart = 0L
        @Volatile var readEnd = 0L
    }
    private data class Pending(val ticket: Ticket, val trigger: Trigger, val frame: Frame,
        val beforeSeq: Long, val contextEpoch: Long)
    private data class Read(val end: Long, val result: RelativeEmptyComparisonResult,
        val reason: String)
    private data class TapLease(val original: Arm, val frame: Frame)

    companion object {
        private const val PACKAGE = RelativeEmptyInsertMode.PACKAGE
        private const val FIELD_RESOURCE = "$PACKAGE:id/local_relative_read_editor"
        private const val ACTIVE_MS = 15_000L
        private const val PROBE_MS = 750L
        private const val MAX_READS = 12
        private const val MAX_EVENTS = 24
    }

    // Only the UI thread mutates diagnostic state. The dump thread reads a published snapshot.
    private val armQueued = AtomicBoolean(false)
    private val tapQueued = AtomicBoolean(false)
    private val tapCheckQueued = AtomicBoolean(false)
    private val workerBusy = AtomicBoolean(false)
    private var arm: Arm? = null
    private var pending: Pending? = null
    private var lastArmedGeneration: Int? = null
    private var state = "IDLE"
    private var contextEpoch = 0L
    private var requests = 0
    private var reads = 0
    private var skips = 0
    private val rows = sortedMapOf<Long, String>()
    @Volatile private var published = header()
    private var tapLease: TapLease? = null
    private var tapArmConsumed = false
    private var tapState = "IDLE"
    private var tapCheck = "UNOBSERVED"
    private var tapCallbacks = 0
    private var tapArmSeq = 0L
    private var tapArmUpdates = 0L
    private var tapGeneration = -1
    private val tapRows = ArrayList<String>()
    @Volatile private var publishedTap = tapHeader()

    fun status(): String = published + "\n" + publishedTap

    fun requestTapArm(): String {
        if (!tapQueued.compareAndSet(false, true)) return "ALREADY_QUEUED"
        if (!main.post {
                try { startTap() } finally { tapQueued.set(false) }
            }) {
            tapQueued.set(false)
            return "SERVICE_UNAVAILABLE"
        }
        return "QUEUED"
    }

    fun requestTapCheck(): String {
        if (!tapCheckQueued.compareAndSet(false, true)) return "ALREADY_QUEUED"
        if (!main.post {
                try { checkTap() } finally { tapCheckQueued.set(false) }
            }) {
            tapCheckQueued.set(false)
            return "SERVICE_UNAVAILABLE"
        }
        return "QUEUED"
    }

    private fun checkTap() {
        val lease = tapLease ?: return
        val current = SystemClock.uptimeMillis()
        val match = arm === lease.original && current < lease.original.expires &&
            runCatching {
                stillBound(lease.frame, minOf(lease.original.expires, current + PROBE_MS))
            }.getOrDefault(false)
        tapCheck = if (match) "MATCH" else "CHANGED"
        if (!match) endTap("TARGET_OR_SESSION_CHANGED") else publishTap()
    }

    private fun startTap() {
        val original = arm
        if (tapArmConsumed) return // One observation per comparison arm.
        if (original == null || SystemClock.uptimeMillis() >= original.expires) {
            tapState = "COMPARE_NOT_ACTIVE"
            publishTap()
            return
        }
        val frame = runCatching {
            if (!deviceReady() || !signedFixture()) return@runCatching null
            capture(original.field, minOf(original.expires, SystemClock.uptimeMillis() + PROBE_MS))
                ?.takeIf(original::matches)
        }.getOrNull()
        val cached = evidence()
        if (frame == null || cached == null || cached.generation != original.generation ||
            cached.source != RelativeEmptyPolicy.Source.CALLBACK_CURRENT_GEN ||
            cached.start != 0 || cached.end != 0 ||
            cached.composition != RelativeEmptyPolicy.Composition.NONE_REPORTED ||
            !cached.unresolvedMutation) {
            tapState = "BLOCKED_TARGET_UNVERIFIED"
            publishTap()
            return
        }
        tapArmSeq = replaySequence()
        tapArmUpdates = cached.updates
        tapGeneration = original.generation
        tapCallbacks = 0
        tapCheck = "UNOBSERVED"
        tapRows.clear()
        tapLease = TapLease(original, frame)
        tapArmConsumed = true
        tapState = "ARMED"
        publishTap()
    }

    /** Called only after replay receives a real input-method callback. No editor text is read. */
    fun tapSelectionCallback(receipt: Long, start: Int, end: Int,
        candidatesStart: Int, candidatesEnd: Int) {
        val lease = tapLease ?: return
        val identity = if (arm !== lease.original || receipt >= lease.original.expires) false
            else runCatching {
                stillBound(lease.frame, minOf(lease.original.expires, receipt + PROBE_MS))
            }.getOrDefault(false)
        val after = evidence()
        tapCallbacks++
        tapRows.add("TAP_CB RECEIPT_UPTIME=$receipt REPLAY_SEQ=${replaySequence()}" +
            " GEN=${after?.generation ?: -1} UPDATES=${after?.updates ?: -1}" +
            " SHAPE=${if (start == end && start >= 0) "COLLAPSED" else "OTHER"}" +
            " POSITION=${if (start == 0 && end == 0) "ZERO" else "OTHER"}" +
            " COMPOSITION=${after?.composition?.name ?: "UNKNOWN"}" +
            " CANDIDATES=${if (candidatesStart == -1 && candidatesEnd == -1) "NONE_REPORTED" else "OTHER"}" +
            " IDENTITY=${if (identity) "MATCH" else "CHANGED"}" +
            " UNRESOLVED=${if (after?.unresolvedMutation == true) "YES" else "NO"}")
        if (!identity) endTap("TARGET_OR_SESSION_CHANGED")
        else if (tapCallbacks >= 16) endTap("CALLBACK_LIMIT")
        else publishTap()
    }

    private fun endTap(reason: String) {
        if (tapLease == null) return
        tapLease = null
        tapState = reason
        publishTap()
    }

    private fun tapHeader(): String =
        "TAP_V1 TAP_STATE=$tapState TAP_GEN=${if (tapGeneration < 0) "NA" else tapGeneration}" +
            " TAP_ARM_SEQ=$tapArmSeq TAP_ARM_UPDATES=$tapArmUpdates TAP_CALLBACKS=$tapCallbacks" +
            " TAP_CHECK=$tapCheck"

    private fun publishTap() {
        publishedTap = if (tapRows.isEmpty()) tapHeader()
            else tapHeader() + "\n" + tapRows.joinToString("\n")
    }

    fun requestArm(): String {
        if (!armQueued.compareAndSet(false, true)) return "ALREADY_QUEUED"
        if (!main.post {
                try { start() } finally { armQueued.set(false) }
            }) {
            armQueued.set(false)
            return "SERVICE_UNAVAILABLE"
        }
        return "QUEUED"
    }

    private fun start() {
        if (arm != null) return
        val deadline = SystemClock.uptimeMillis() + PROBE_MS
        val frame = runCatching {
            if (!deviceReady() || !signedFixture()) return@runCatching null
            val served = input() ?: return@runCatching null
            if (served.info.packageName != PACKAGE || !safeType(served.info.inputType))
                return@runCatching null
            val field = served.info.fieldId
            val resources = service.packageManager.getResourcesForApplication(PACKAGE)
            if (resources.getResourceName(field) != FIELD_RESOURCE) return@runCatching null
            capture(field, deadline)?.takeIf { it.input.generation == served.generation &&
                it.input.info === served.info }
        }.getOrNull()
        if (frame == null) {
            state = "TARGET_REJECTED"
            publish()
            return
        }
        if (frame.input.generation == lastArmedGeneration) return
        tapArmConsumed = false
        tapLease = null
        tapState = "IDLE"
        tapCheck = "UNOBSERVED"
        tapCallbacks = 0
        tapArmSeq = 0
        tapArmUpdates = 0
        tapGeneration = -1
        tapRows.clear()
        publishTap()
        val lease = Arm(frame.input.generation, frame.field, frame.window, frame.root, frame.node,
            SystemClock.uptimeMillis() + ACTIVE_MS)
        arm = lease
        lastArmedGeneration = lease.generation
        state = "ACTIVE"
        rows.clear()
        contextEpoch = 0
        requests = 0
        reads = 0
        skips = 0
        publish()
        val generation = lease.generation
        main.postAtTime({ if (arm?.generation == generation) end("EXPIRED") }, lease.expires)
    }

    fun end(reason: String) {
        endTap(reason)
        if (arm == null) return
        arm = null
        pending?.let {
            it.ticket.live.set(false)
            record(it.trigger, "MATCH", RelativeEmptyComparisonResult.INCONCLUSIVE, reason,
                beforeSeq = it.beforeSeq, ticket = it.ticket)
        }
        pending = null
        state = reason
        publish()
    }

    fun contextEvent(event: AccessibilityEvent) {
        val lease = arm ?: return
        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_FOCUSED -> {
                // A focus notification from the exact tapped field is compatible with this
                // diagnostic; callback receipt still requires fresh root/node/session proof.
                val sameTapField = tapLease?.let {
                    event.packageName?.toString() == PACKAGE && event.windowId == lease.window &&
                        event.getSource(0) == it.frame.node
                } == true
                if (!sameTapField) end("FOCUS_CHANGED")
            }
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> contextEpoch++
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> {
                contextEpoch++
                val changes = AccessibilityEvent.WINDOWS_CHANGE_FOCUSED or
                    AccessibilityEvent.WINDOWS_CHANGE_REMOVED
                if (event.windowId == lease.window && event.windowChanges and changes != 0)
                    end("WINDOW_CHANGED")
            }
        }
    }

    fun textEvent(event: AccessibilityEvent, seq: Long, receipt: Long) {
        val lease = arm ?: return
        if (receipt >= lease.expires || requests >= MAX_EVENTS) {
            end(if (receipt >= lease.expires) "EXPIRED" else "EVENT_LIMIT")
            return
        }
        requests++
        val cached = evidence()
        val trigger = Trigger(seq, lease.generation, event.eventTime, receipt,
            cached != null && cached.generation == lease.generation &&
                cached.source == RelativeEmptyPolicy.Source.CALLBACK_CURRENT_GEN &&
                cached.start == 0 && cached.end == 0 &&
                cached.composition == RelativeEmptyPolicy.Composition.NONE_REPORTED)
        when {
            event.windowId != lease.window -> skip(trigger, "WINDOW_MISMATCH")
            trigger.eventTime <= 0 || trigger.eventTime > receipt -> skip(trigger, "EVENT_TIME_INVALID")
            pending != null || workerBusy.get() -> skip(trigger, "BUSY")
            reads >= MAX_READS -> skip(trigger, "READ_LIMIT")
            else -> prepare(event, lease, trigger)
        }
        publish()
    }

    private fun prepare(event: AccessibilityEvent, lease: Arm, trigger: Trigger) {
        val deadline = minOf(lease.expires, trigger.receipt + PROBE_MS)
        var sourceCode = "UNCHECKED"
        val frame = runCatching {
            if (!signedFixture() || !deviceReady()) return@runCatching null
            val current = capture(lease.field, deadline)
                ?.takeIf(lease::matches)
                ?: return@runCatching null
            val source = event.getSource(0)
            sourceCode = when {
                source == null -> "MISSING"
                source == current.node && nodeValid(source, current.window) -> "MATCH"
                else -> "OTHER"
            }
            current
        }.getOrNull()
        if (frame == null || sourceCode != "MATCH" ||
            !runCatching { stillBound(frame, deadline) }.getOrDefault(false)) {
            skip(trigger, if (frame == null) "TARGET_UNVERIFIED" else if (sourceCode != "MATCH")
                "SOURCE_UNVERIFIED" else "PREFLIGHT_CHANGED", sourceCode)
            return
        }
        val ticket = Ticket(deadline)
        pending = Pending(ticket, trigger, frame, replaySequence(), contextEpoch)
        reads++
        launchRead(ticket, frame.input.connection)
        main.postAtTime({
            val current = pending
            if (current != null && current.ticket === ticket) {
                ticket.live.set(false)
                pending = null
                record(current.trigger, "MATCH", RelativeEmptyComparisonResult.INCONCLUSIVE,
                    "DEADLINE", beforeSeq = current.beforeSeq, ticket = ticket)
                publish()
            }
        }, deadline)
    }

    private fun launchRead(ticket: Ticket, connection: InputMethod.AccessibilityInputConnection) {
        workerBusy.set(true)
        Thread({
            val response = try { read(ticket, connection) } finally { workerBusy.set(false) }
            main.post { complete(ticket, response) }
        }, "KoScribeFixtureRead").apply { isDaemon = true; start() }
    }

    private fun read(ticket: Ticket, connection: InputMethod.AccessibilityInputConnection): Read? {
        val start = SystemClock.uptimeMillis()
        if (!ticket.live.get() || start >= ticket.deadline) return null
        ticket.readStart = start
        val sample = runCatching { connection.getSurroundingText(1, 1, 0) }.getOrNull()
        val end = SystemClock.uptimeMillis()
        ticket.readEnd = end
        if (sample == null) return Read(end, RelativeEmptyComparisonResult.UNAVAILABLE, "NO_SAMPLE")
        return Read(end, RelativeEmptyComparisonResult.classify(
            sample.text.length, sample.offset, sample.selectionStart, sample.selectionEnd), "SAMPLED")
    }

    private fun complete(ticket: Ticket, response: Read?) {
        val current = pending?.takeIf { it.ticket === ticket } ?: return
        pending = null
        val afterSeq = replaySequence()
        val reason = when {
            response == null || response.end >= ticket.deadline ||
                SystemClock.uptimeMillis() >= ticket.deadline -> "DEADLINE"
            contextEpoch != current.contextEpoch -> "CONTEXT_CHANGED"
            arm?.matches(current.frame) != true ||
                !runCatching { stillBound(current.frame, ticket.deadline) }.getOrDefault(false) -> "TARGET_CHANGED"
            else -> response.reason
        }
        val result = if (reason == "SAMPLED" || reason == "NO_SAMPLE") response!!.result
            else RelativeEmptyComparisonResult.INCONCLUSIVE
        record(current.trigger, "MATCH", result, reason, current.beforeSeq, afterSeq, ticket)
        publish()
    }

    private fun deviceReady(): Boolean =
        service.getSystemService(PowerManager::class.java)?.isInteractive == true &&
            service.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == false

    private fun capture(field: Int, deadline: Long): Frame? {
        if (field == 0 || SystemClock.uptimeMillis() >= deadline) return null
        val served = input() ?: return null
        val type = served.info.inputType
        if (served.info.packageName != PACKAGE || served.info.fieldId != field || !safeType(type))
            return null
        val window = focusedWindow() ?: return null
        val root = window.getRoot(0) ?: return null
        if (SystemClock.uptimeMillis() >= deadline || !rootValid(root, window.id)) return null
        val node = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return null
        if (SystemClock.uptimeMillis() >= deadline || !node.refresh() || !nodeValid(node, window.id))
            return null
        val frame = Frame(served, window.id, root, node, field, type)
        return frame.takeIf { SystemClock.uptimeMillis() < deadline && inputMatches(it) }
    }

    private fun stillBound(frame: Frame, deadline: Long): Boolean {
        if (!deviceReady() || !signedFixture() || SystemClock.uptimeMillis() >= deadline) return false
        val now = capture(frame.field, deadline) ?: return false
        return now.window == frame.window && now.root == frame.root && now.node == frame.node &&
            inputMatches(frame) && SystemClock.uptimeMillis() < deadline
    }

    private fun inputMatches(frame: Frame): Boolean {
        val now = input() ?: return false
        // The SDK accessor may return a new wrapper for the same served connection.
        return now.generation == frame.input.generation && now.info === frame.input.info &&
            now.info.fieldId == frame.field && now.info.inputType == frame.type && now.info.packageName == PACKAGE
    }

    private fun focusedWindow(): AccessibilityWindowInfo? = service.windows.filter {
        it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.isFocused
    }.singleOrNull()?.takeIf { it.displayId == Display.DEFAULT_DISPLAY }

    private fun rootValid(root: AccessibilityNodeInfo, window: Int): Boolean =
        root.windowId == window && root.packageName?.toString() == PACKAGE && root.refresh() &&
            root.windowId == window && root.packageName?.toString() == PACKAGE

    private fun nodeValid(node: AccessibilityNodeInfo, window: Int): Boolean =
        node.windowId == window && node.packageName?.toString() == PACKAGE && node.isEnabled &&
            node.isVisibleToUser && !node.isPassword && node.className?.toString() == "android.widget.EditText" &&
            (node.inputType == 0 || safeType(node.inputType))

    private fun skip(trigger: Trigger, reason: String, source: String = "UNCHECKED") {
        skips++
        record(trigger, source, RelativeEmptyComparisonResult.UNAVAILABLE, reason)
    }

    private fun record(trigger: Trigger, source: String, result: RelativeEmptyComparisonResult,
        reason: String, beforeSeq: Long? = null, afterSeq: Long = replaySequence(), ticket: Ticket? = null) {
        val interleaving = when {
            beforeSeq == null -> "UNKNOWN"
            beforeSeq != afterSeq -> "YES"
            else -> "NO"
        }
        rows[trigger.seq] = "OBS EVENT_SEQ=${trigger.seq} GEN=${trigger.generation}" +
            " EVENT_UPTIME=${trigger.eventTime} RECEIPT_UPTIME=${trigger.receipt}" +
            " BEFORE_SEQ=${beforeSeq ?: "NA"} AFTER_SEQ=$afterSeq INTERLEAVED=$interleaving" +
            " READ_START_UPTIME=${ticket?.readStart?.takeIf { it > 0 } ?: "NA"}" +
            " READ_END_UPTIME=${ticket?.readEnd?.takeIf { it > 0 } ?: "NA"}" +
            " SOURCE=$source RESULT=$result REASON=$reason" +
            " CACHED=${if (trigger.cachedZero) "CALLBACK_ZERO_NO_COMPOSITION" else "OTHER"}" +
            " CACHED_BASIS=RECEIPT COMPOSITION_AT_READ=UNOBSERVED"
    }

    private fun header(): String =
        "COMPARE_MODE=ON COMPARE_STATE=$state COMPARE_GEN=${lastArmedGeneration ?: "NA"}" +
            " COMPARE_PENDING=${if (pending != null) "YES" else "NO"}" +
            " COMPARE_REQUESTS=$requests COMPARE_READS=$reads COMPARE_SKIPS=$skips"

    private fun publish() {
        published = if (rows.isEmpty()) header() else header() + "\n" + rows.values.joinToString("\n")
    }
}
