package com.koscribe.prototype

import android.accessibilityservice.InputMethod
import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.os.UserHandle
import android.text.InputType
import android.text.Spanned
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection

internal object RelativeEmptyInsertMode {
    const val PACKAGE = "com.koscribe.smoke"
    val enabled: Boolean get() = BuildConfig.DEBUG && BuildConfig.RELATIVE_EMPTY_INSERT
}

/** Empty-editor observer. The service owns the shared single commit path. */
internal class RelativeEmptyInsert(
    private val service: KoScribeService,
    private val input: () -> Input?,
    private val evidence: () -> RelativeEmptyPolicy.Selection?,
    private val safeType: (Int) -> Boolean,
    val targetPackage: String = RelativeEmptyInsertMode.PACKAGE,
    private val requireSignature: Boolean = true,
    private val session: (() -> SessionSnapshot?)? = null,
    private val reviewedMode: Boolean = false,
    val focusedEmpty: Boolean = false
) {
    private fun reviewedEnabled(): Boolean = reviewedMode &&
        requireSignature == ReviewedKarrotInsertMode.fixture &&
        if (focusedEmpty) FocusedEmptyPolicy.enabledFor(targetPackage, service.packageName)
        else ReviewedKarrotInsertMode.supportsPackage(BuildConfig.KARROT_REVIEWED_INSERT_TARGET,
            BuildConfig.DEBUG, targetPackage)
    private fun signedFixtureTrace(): Boolean = requireSignature &&
        (RelativeEmptyInsertMode.enabled || (reviewedEnabled() && ReviewedKarrotInsertMode.fixture))
    private companion object {
        const val PRECOMMIT_NOT_CAPTURED = "PRECOMMIT_TRACE=ON SECOND_READ=NOT_REACHED" +
            " FIRST_SITE=NONE FIRST_REASON=NONE CAPTURE_GEN=NA FAIL_GEN=NA" +
            " FAIL_STARTED=NA FAIL_INFO=NA OLD_SESSION=INCONCLUSIVE" +
            " EARLY_START=NONE EARLY_FINISH=NONE EVIDENCE=INCONCLUSIVE"
    }
    /** Metadata only; this diagnostic never retrieves a new connection or editor contents. */
    data class SessionSnapshot(val generation: Int, val started: Boolean, val info: EditorInfo?)
    data class Input(val generation: Int, val info: EditorInfo,
        val connection: InputMethod.AccessibilityInputConnection)
    data class Frame(val input: Input, val root: AccessibilityNodeInfo, val node: AccessibilityNodeInfo,
        val window: Int, val field: Int, val type: Int, val autofill: Any?,
        val nodeClass: String, val nodeViewId: String?, val nodeUnique: String?,
        val proof: RelativeEmptyPolicy.Attempt) {
        val trace = RelativePostcommitTrace(input.generation)
        val precommitTrace = RelativePrecommitTrace(input.generation)
    }
    /** Arm-time metadata only. A later manual tap must still take two fresh styled reads. */
    data class Binding(val input: Input, val root: AccessibilityNodeInfo, val node: AccessibilityNodeInfo,
        val window: Int, val field: Int, val type: Int, val autofill: Any?,
        val nodeClass: String, val nodeViewId: String?, val nodeUnique: String?)
    @Volatile private var outcome = "STATE=IDLE REASON=NONE ORIGIN=NONE"
    @Volatile private var reads = 0
    @Volatile private var preReadCalls = 0
    @Volatile private var postReadCalls = 0
    private val statusLock = Any()
    @Volatile private var statusTrace: RelativePostcommitTrace? = null
    @Volatile private var statusPrecommitTrace: RelativePrecommitTrace? = null
    @Volatile private var statusDispatchUptime: Long? = null
    @Volatile private var eventWitness = RelativeEmptyPolicy.EventWitness.NONE
    @Volatile private var confirmationSource = RelativeEmptyPolicy.ConfirmationSource.NONE
    @Volatile var lastCaptureFailure = "NONE"
        private set
    @Volatile var firstPrecommitSite = "NONE"
        private set
    @Volatile var firstPrecommitReason = "NONE"
        private set
    fun recordPostRead(frame: Frame, sample: RelativeEmptyPolicy.Sample?) {
        synchronized(statusLock) {
            if (statusTrace !== frame.trace) return
            val classification = frame.proof.classifyPostRead(sample)
            frame.trace.classified(classification.name,
                frame.proof.dispatchElapsed(SystemClock.uptimeMillis()))
        }
    }
    fun readReceipt(): String {
        val trace = statusTrace
        return "PRE_READ_CALLS=$preReadCalls POST_READ_CALLS=$postReadCalls" +
            " LAST_POSTREAD=${trace?.lastPostRead() ?: "NONE"} " + diagnosticReceipt(trace)
    }
    fun readCounts(): String = "PRE_READ_CALLS=$preReadCalls POST_READ_CALLS=$postReadCalls"
    private fun diagnosticReceipt(trace: RelativePostcommitTrace?): String =
        trace?.summary() ?: RelativePostcommitTrace().summary()
    /** Passive signed-fixture callback timeline, including a short interval after terminal stop. */
    fun noteCommitDispatch(frame: Frame, at: Long) {
        if (!requireSignature) return
        synchronized(statusLock) {
            if (statusTrace === frame.trace) statusDispatchUptime = at
        }
    }
    fun inputStarted(before: Int, after: Int, info: EditorInfo, restarting: Boolean, at: Long) {
        if (!requireSignature) return
        synchronized(statusLock) {
            if (signedFixtureTrace())
                statusPrecommitTrace?.inputStarted(before, after,
                    info.packageName == targetPackage, restarting)
            val dispatch = statusDispatchUptime ?: return
            statusTrace?.inputStarted(before, after,
                if (info.packageName == targetPackage) "FIXTURE_PACKAGE" else "OTHER", restarting,
                (at - dispatch).takeIf { it >= 0 })
        }
    }
    fun inputFinished(generation: Int, at: Long) {
        if (!requireSignature) return
        synchronized(statusLock) {
            if (signedFixtureTrace()) statusPrecommitTrace?.inputFinished(generation)
            val dispatch = statusDispatchUptime ?: return
            statusTrace?.inputFinished(generation, (at - dispatch).takeIf { it >= 0 })
        }
    }
    fun record(state: String, reason: String, frame: Frame? = null) {
        synchronized(statusLock) {
            if (frame != null && statusTrace !== frame.trace) return
            if (frame != null) recordEvent(frame)
            if (frame != null && state in setOf("REFUSED", "CONFIRMED", "UNCERTAIN")) frame.trace.freeze()
            outcome = "STATE=$state REASON=$reason ORIGIN=${frame?.proof?.admissionSource ?: "NONE"}"
        }
    }
    fun recordEvent(frame: Frame) {
        synchronized(statusLock) {
            if (statusTrace !== frame.trace) return
            eventWitness = frame.proof.eventWitness
            confirmationSource = frame.proof.confirmationSource
        }
    }
    fun status(): String {
        val (trace, precommitTrace) = synchronized(statusLock) {
            statusTrace to statusPrecommitTrace
        }
        val latest = evidence()
        val shape = when {
            latest == null || (latest.start == -1 && latest.end == -1) -> "UNKNOWN"
            latest.start < 0 || latest.end < 0 -> "INVALID"
            latest.start == latest.end -> "COLLAPSED"
            else -> "SELECTED"
        }
        val position = when {
            latest == null || latest.start < 0 || latest.end < 0 -> "UNKNOWN"
            latest.start != latest.end -> "RANGE"
            latest.start == 0 -> "ORIGIN"
            else -> "NONZERO"
        }
        return "RELATIVE_EMPTY_V1 ${if (RelativeEmptyInsertMode.enabled || KarrotManualTrialMode.enabled || reviewedEnabled()) outcome else "STATE=DISABLED REASON=FLAG_OFF ORIGIN=NONE"}" +
            " READS=$reads CURRENT_SOURCE=${latest?.source ?: "NONE"} CURRENT_SHAPE=$shape" +
            " CURRENT_POSITION=$position CURRENT_COMPOSITION=${latest?.composition ?: "UNKNOWN"}" +
            " GENERATION=${latest?.generation ?: -1} UPDATES=${latest?.updates ?: 0}" +
            " UNRESOLVED=${if (latest?.unresolvedMutation == true) "YES" else "NO"}" +
            " LAST_POSTREAD=${trace?.lastPostRead() ?: "NONE"} " + diagnosticReceipt(trace) +
            " EVENT_WITNESS=$eventWitness CONFIRMATION_SOURCE=$confirmationSource" +
            " SCOPE=${when { reviewedEnabled() && ReviewedKarrotInsertMode.fixture -> "SIGNED_FIXTURE_REVIEWED"; reviewedEnabled() && focusedEmpty -> "FOCUSED_EMPTY_DAILY"; reviewedEnabled() && ReviewedKarrotInsertMode.daily && targetPackage == ReviewedKarrotInsertMode.CHATGPT_PACKAGE -> "CHATGPT_DAILY"; reviewedEnabled() && ReviewedKarrotInsertMode.daily -> "KARROT_DAILY"; reviewedEnabled() && ReviewedKarrotInsertMode.chatGpt -> "CHATGPT_REVIEWED_ONLY"; reviewedEnabled() -> "KARROT_REVIEWED_ONLY"; requireSignature -> "SIGNED_FIXTURE_ONLY"; else -> "KARROT_MANUAL_TRIAL_ONLY" }}" +
            (if (signedFixtureTrace())
                " " + (precommitTrace?.summary() ?: PRECOMMIT_NOT_CAPTURED)
            else "")
    }
    private fun ready(): Boolean = (RelativeEmptyInsertMode.enabled || RelativeEmptyReplayMode.enabled ||
        reviewedEnabled() ||
        (KarrotManualTrialMode.enabled && targetPackage == KarrotManualTrialMode.PACKAGE && !requireSignature)) &&
        (!focusedEmpty || !requireSignature ||
            service.packageManager.checkSignatures(service.packageName, targetPackage) ==
                PackageManager.SIGNATURE_MATCH) &&
        Process.myUserHandle() == UserHandle.getUserHandleForUid(Process.ROOT_UID) &&
        (service.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive &&
        !(service.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isKeyguardLocked
    private fun autofill(info: EditorInfo): Any? = if (Build.VERSION.SDK_INT >= 36) info.autofillId else null
    private fun focusedPattern(node: AccessibilityNodeInfo): Boolean = FocusedEmptyPolicy.matches(
        node.inputType, node.isFocused, node.isVisibleToUser, node.isEnabled, node.isPassword)
    private fun nodeSafe(node: AccessibilityNodeInfo, window: Int): Boolean = node.windowId == window &&
        node.packageName?.toString() == targetPackage &&
        if (focusedEmpty) focusedPattern(node) else node.isEnabled &&
            node.isVisibleToUser && !node.isPassword && (node.inputType == 0 || safeType(node.inputType))
    private fun nodeSelectionSafe(node: AccessibilityNodeInfo): Boolean = (requireSignature && !focusedEmpty) ||
        KarrotEmptyReadPolicy.permitsPreReadSelection(node.textSelectionStart, node.textSelectionEnd)
    private fun focusedWindow(): AccessibilityWindowInfo? = service.windows.filter {
        it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.isFocused
    }.singleOrNull()?.takeIf { it.displayId == Display.DEFAULT_DISPLAY }

    fun capture(result: String, bound: Binding? = null, active: (() -> Boolean)? = null): Frame? {
        lastCaptureFailure = "NONE"
        firstPrecommitSite = "NONE"
        firstPrecommitReason = "NONE"
        synchronized(statusLock) {
            statusTrace = null; statusPrecommitTrace = null; statusDispatchUptime = null
        }
        eventWitness = RelativeEmptyPolicy.EventWitness.NONE
        confirmationSource = RelativeEmptyPolicy.ConfirmationSource.NONE
        return runCatching { captureFrame(result, bound, active) }.getOrElse {
            refuseCapture("METADATA_UNAVAILABLE")
            null
        }
    }

    private fun refuseCapture(reason: String): Frame? {
        lastCaptureFailure = reason
        record("REFUSED", reason)
        return null
    }

    fun bind(): Binding? = runCatching { captureBinding() }.getOrNull()

    private fun captureBinding(): Binding? {
        if (!ready()) return null
        if (requireSignature && service.packageManager.checkSignatures(service.packageName, targetPackage) !=
            PackageManager.SIGNATURE_MATCH) return null
        val served = input() ?: return null
        if (served.info.packageName != targetPackage || !safeType(served.info.inputType)) return null
        val selection = evidence()?.takeIf { it.generation == served.generation } ?: return null
        if (!RelativeEmptyPolicy.admits(selection)) return null
        val window = focusedWindow() ?: return null
        val root = window.getRoot(0) ?: return null
        if (!root.refresh() || root.windowId != window.id || root.packageName?.toString() != targetPackage)
            return null
        val node = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return null
        if (!node.refresh() || !nodeSafe(node, window.id) || !nodeSelectionSafe(node)) return null
        val nodeClass = node.className?.toString()?.takeIf { it.isNotBlank() } ?: return null
        return Binding(served, root, node, window.id, served.info.fieldId, served.info.inputType,
            autofill(served.info), nodeClass, node.viewIdResourceName, node.uniqueId)
    }

    fun stable(binding: Binding, precommit: Boolean = true, diagnosticFrame: Frame? = null): Boolean {
        fun fail(reason: String): Boolean = if (diagnosticFrame == null) false
            else failed(diagnosticFrame, precommit, "DIRECT_BINDING", reason)
        if (!ready()) return fail("DEVICE_NOT_READY")
        val now = input() ?: return fail("INPUT_MISSING")
        if (now.generation != binding.input.generation) return fail("INPUT_GENERATION")
        if (now.info !== binding.input.info) return fail("INPUT_INFO_INSTANCE")
        if (now.info.packageName != targetPackage) return fail("INPUT_PACKAGE")
        if (now.info.fieldId != binding.field) return fail("INPUT_FIELD")
        if (now.info.inputType != binding.type) return fail("INPUT_TYPE")
        if (!safeType(now.info.inputType)) return fail("INPUT_TYPE_UNSAFE")
        if (autofill(now.info) != binding.autofill) return fail("INPUT_AUTOFILL")
        val window = focusedWindow() ?: return fail("WINDOW_MISSING")
        val root = window.getRoot(0) ?: return fail("ROOT_MISSING")
        if (window.id != binding.window) return fail("WINDOW_ID")
        if (root != binding.root) return fail("ROOT_IDENTITY")
        if (!root.refresh()) return fail("ROOT_REFRESH")
        if (root.windowId != binding.window) return fail("ROOT_WINDOW")
        if (root.packageName?.toString() != targetPackage) return fail("ROOT_PACKAGE")
        val node = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return fail("NODE_MISSING")
        if (node != binding.node) return fail("NODE_IDENTITY")
        if (!node.refresh()) return fail("NODE_REFRESH")
        if (node.windowId != binding.window) return fail("NODE_WINDOW")
        if (node.packageName?.toString() != targetPackage) return fail("NODE_PACKAGE")
        if (!node.isEnabled) return fail("NODE_DISABLED")
        if (!node.isVisibleToUser) return fail("NODE_HIDDEN")
        if (node.isPassword) return fail("NODE_PASSWORD")
        if (focusedEmpty && !node.isFocused) return fail("NODE_NOT_FOCUSED")
        if (focusedEmpty && node.inputType != InputType.TYPE_NULL) return fail("NODE_TYPE_CHANGED")
        if (node.inputType != 0 && !safeType(node.inputType)) return fail("NODE_TYPE_UNSAFE")
        if (precommit && !nodeSelectionSafe(node)) return fail("NODE_SELECTION")
        if (node.className?.toString() != binding.nodeClass) return fail("NODE_CLASS")
        if (node.viewIdResourceName != binding.nodeViewId) return fail("NODE_VIEW_ID")
        if (node.uniqueId != binding.nodeUnique) return fail("NODE_UNIQUE_ID")
        return true
    }

    private fun captureFrame(result: String, bound: Binding?, active: (() -> Boolean)?): Frame? {
        val started = SystemClock.uptimeMillis()
        record("REFUSED", "CAPTURE")
        if (focusedEmpty && !reviewedEnabled()) return refuseCapture("MODE_DISABLED")
        if (!ready()) return refuseCapture("DEVICE_NOT_READY")
        if (!RelativeEmptyPolicy.resultAllowed(result)) return refuseCapture("RESULT_UNSAFE")
        if (requireSignature && service.packageManager.checkSignatures(service.packageName, targetPackage) !=
            PackageManager.SIGNATURE_MATCH) return refuseCapture("SIGNATURE_MISMATCH")
        val served = input() ?: return refuseCapture("INPUT_UNAVAILABLE")
        if (served.info.packageName != targetPackage)
            return refuseCapture(if (focusedEmpty) "INPUT_PACKAGE" else "INPUT_IDENTITY_OR_TYPE")
        if (!safeType(served.info.inputType))
            return refuseCapture(if (focusedEmpty) "INPUT_TYPE_UNSAFE" else "INPUT_IDENTITY_OR_TYPE")
        val field = served.info.fieldId
        val type = served.info.inputType
        val autofill = autofill(served.info)
        val selection = evidence()?.takeIf { it.generation == served.generation }
            ?: return refuseCapture("SELECTION_GENERATION")
        if (!RelativeEmptyPolicy.admits(selection)) return refuseCapture("SELECTION_EVIDENCE")
        val frame = if (focusedEmpty) {
            // The explicit tap already refreshed and pinned this root and node. Use that
            // identity for every check, starting with read()'s live check before the IPC.
            val tap = bound ?: return refuseCapture("BINDING_REQUIRED")
            if (served.generation != tap.input.generation) return refuseCapture("INPUT_GENERATION")
            if (served.info !== tap.input.info) return refuseCapture("INPUT_INFO_INSTANCE")
            if (field != tap.field) return refuseCapture("INPUT_FIELD")
            if (type != tap.type) return refuseCapture("INPUT_TYPE")
            if (autofill != tap.autofill) return refuseCapture("INPUT_AUTOFILL")
            Frame(tap.input, tap.root, tap.node, tap.window, tap.field, tap.type, tap.autofill,
                tap.nodeClass, tap.nodeViewId, tap.nodeUnique,
                RelativeEmptyPolicy.Attempt(selection, result, started, allowAbsoluteZero = true))
        } else {
            val window = focusedWindow() ?: return refuseCapture("FOCUSED_WINDOW")
            val root = window.getRoot(0) ?: return refuseCapture("FOCUSED_ROOT")
            if (!root.refresh() || root.windowId != window.id || root.packageName?.toString() != targetPackage)
                return refuseCapture("ROOT_IDENTITY")
            val node = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return refuseCapture("FOCUSED_NODE")
            if (!node.refresh() || !nodeSafe(node, window.id) || !nodeSelectionSafe(node))
                return refuseCapture("NODE_UNSAFE")
            Frame(served, root, node, window.id, field, type,
                autofill, node.className?.toString()?.takeIf { it.isNotBlank() }
                    ?: return refuseCapture("NODE_CLASS"),
                node.viewIdResourceName, node.uniqueId, RelativeEmptyPolicy.Attempt(selection, result, started))
        }
        synchronized(statusLock) {
            statusTrace = frame.trace
            statusPrecommitTrace = if (signedFixtureTrace())
                frame.precommitTrace else null
            statusDispatchUptime = null
        }
        if (active?.invoke() == false) return refuseCapture("SESSION_CANCELLED")
        if (!focusedEmpty && bound != null && (!stable(bound) || bound.input.generation != served.generation ||
                bound.input.info !== served.info ||
                bound.root != frame.root || bound.node != frame.node || bound.window != frame.window))
            return refuseCapture("ARM_BINDING_CHANGED")
        val first = read(frame, 1, 1, precommit = true, active = active)
        if (!frame.proof.captureFirst(first, SystemClock.uptimeMillis())) {
            lastCaptureFailure = if (focusedEmpty && firstPrecommitReason != "NONE")
                firstPrecommitReason else "FIRST_READ"
            record("REFUSED", lastCaptureFailure, frame)
            return null
        }
        record("CAPTURED", "EMPTY_RELATIVE", frame)
        return frame
    }

    private fun failed(frame: Frame, precommit: Boolean, site: String, reason: String,
        eventKind: String = "NONE"): Boolean {
        if (statusTrace === frame.trace) {
            if (precommit) recordReviewedPrecommitFailure(frame, site, reason)
            if (precommit && signedFixtureTrace() &&
                statusPrecommitTrace === frame.precommitTrace)
                frame.precommitTrace.fail(site, reason, precommitWitness(frame))
            // Sample only service-owned session metadata at the first postcommit node mismatch.
            val witness = if (!precommit && reason == "NODE_IDENTITY" && requireSignature) {
                val observed = runCatching { session?.invoke() }.getOrNull()
                RelativePostcommitTrace.InputWitness(observed?.generation, observed?.started,
                    when {
                        observed?.info == null -> "MISSING"
                        observed?.info === frame.input.info -> "SAME"
                        else -> "OTHER"
                    })
            } else null
            frame.trace.fail(site, reason, eventKind, frame.proof.dispatchElapsed(SystemClock.uptimeMillis()),
                witness)
        }
        return false
    }

    /** Metadata-only sample at an existing service-side precommit refusal. */
    fun notePrecommitDecision(frame: Frame, site: String, reason: String) {
        recordReviewedPrecommitFailure(frame, site, reason)
        if (signedFixtureTrace() &&
            statusTrace === frame.trace && statusPrecommitTrace === frame.precommitTrace)
            frame.precommitTrace.fail(site, reason, precommitWitness(frame))
    }

    private fun recordReviewedPrecommitFailure(frame: Frame, site: String, reason: String) {
        if (!reviewedEnabled()) return
        synchronized(statusLock) {
            if (statusTrace !== frame.trace || firstPrecommitSite != "NONE") return
            firstPrecommitSite = site
            firstPrecommitReason = reason
        }
    }

    private fun precommitWitness(frame: Frame): RelativePrecommitTrace.InputWitness {
        val observed = runCatching { session?.invoke() }.getOrNull()
        return RelativePrecommitTrace.InputWitness(observed?.generation, observed?.started, when {
            observed == null -> "NA"
            observed.info == null -> "MISSING"
            observed.info === frame.input.info -> "SAME"
            else -> "OTHER"
        })
    }

    fun notePostFailure(frame: Frame, site: String, reason: String, eventKind: String = "NONE") {
        failed(frame, false, site, reason, eventKind)
    }

    private fun currentMatches(frame: Frame, precommit: Boolean, site: String,
        eventKind: String): Boolean {
        if (!ready()) return failed(frame, precommit, site, "DEVICE_NOT_READY", eventKind)
        val now = input() ?: return failed(frame, precommit, site, "INPUT_MISSING", eventKind)
        if (now.generation != frame.input.generation)
            return failed(frame, precommit, site, "INPUT_GENERATION", eventKind)
        if (now.info !== frame.input.info)
            return failed(frame, precommit, site, "INPUT_INFO_INSTANCE", eventKind)
        if (now.info.packageName != targetPackage)
            return failed(frame, precommit, site, "INPUT_PACKAGE", eventKind)
        if (now.info.fieldId != frame.field)
            return failed(frame, precommit, site, "INPUT_FIELD", eventKind)
        if (now.info.inputType != frame.type)
            return failed(frame, precommit, site, "INPUT_TYPE", eventKind)
        if (!safeType(now.info.inputType))
            return failed(frame, precommit, site, "INPUT_TYPE_UNSAFE", eventKind)
        if (autofill(now.info) != frame.autofill)
            return failed(frame, precommit, site, "INPUT_AUTOFILL", eventKind)
        return true
    }
    fun stable(frame: Frame, precommit: Boolean = true, site: String = "DIRECT",
        eventKind: String = "NONE"): Boolean {
        if (!currentMatches(frame, precommit, site, eventKind)) return false
        val window = focusedWindow() ?: return failed(frame, precommit, site, "WINDOW_MISSING", eventKind)
        val root = window.getRoot(0) ?: return failed(frame, precommit, site, "ROOT_MISSING", eventKind)
        if (window.id != frame.window) return failed(frame, precommit, site, "WINDOW_ID", eventKind)
        if (root != frame.root) return failed(frame, precommit, site, "ROOT_IDENTITY", eventKind)
        if (!root.refresh()) return failed(frame, precommit, site, "ROOT_REFRESH", eventKind)
        if (root.windowId != frame.window) return failed(frame, precommit, site, "ROOT_WINDOW", eventKind)
        if (root.packageName?.toString() != targetPackage)
            return failed(frame, precommit, site, "ROOT_PACKAGE", eventKind)
        val node = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: return failed(frame, precommit, site, "NODE_MISSING", eventKind)
        if (node != frame.node) return failed(frame, precommit, site, "NODE_IDENTITY", eventKind)
        if (!node.refresh()) return failed(frame, precommit, site, "NODE_REFRESH", eventKind)
        if (node.windowId != frame.window) return failed(frame, precommit, site, "NODE_WINDOW", eventKind)
        if (node.packageName?.toString() != targetPackage)
            return failed(frame, precommit, site, "NODE_PACKAGE", eventKind)
        if (!node.isEnabled) return failed(frame, precommit, site, "NODE_DISABLED", eventKind)
        if (!node.isVisibleToUser) return failed(frame, precommit, site, "NODE_HIDDEN", eventKind)
        if (node.isPassword) return failed(frame, precommit, site, "NODE_PASSWORD", eventKind)
        if (focusedEmpty && !node.isFocused)
            return failed(frame, precommit, site, "NODE_NOT_FOCUSED", eventKind)
        if (focusedEmpty && node.inputType != InputType.TYPE_NULL)
            return failed(frame, precommit, site, "NODE_TYPE_CHANGED", eventKind)
        if (node.inputType != 0 && !safeType(node.inputType))
            return failed(frame, precommit, site, "NODE_TYPE_UNSAFE", eventKind)
        if (precommit && !nodeSelectionSafe(node))
            return failed(frame, precommit, site, "NODE_SELECTION", eventKind)
        if (node.className?.toString() != frame.nodeClass)
            return failed(frame, precommit, site, "NODE_CLASS", eventKind)
        if (node.viewIdResourceName != frame.nodeViewId)
            return failed(frame, precommit, site, "NODE_VIEW_ID", eventKind)
        if (node.uniqueId != frame.nodeUnique)
            return failed(frame, precommit, site, "NODE_UNIQUE_ID", eventKind)
        return currentMatches(frame, precommit, site, eventKind)
    }

    /** Current source identity only; never inspect event text or treat a parent as the field. */
    fun eventBinding(frame: Frame, event: AccessibilityEvent): RelativeEmptyPolicy.EventBinding {
        val eventKind = when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> "TEXT_CHANGED"
            AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED -> "SELECTION_CHANGED"
            else -> "OTHER"
        }
        var site = "EVENT_BEFORE_SOURCE"
        return runCatching {
            if (event.packageName?.toString() != targetPackage || event.windowId != frame.window)
                return RelativeEmptyPolicy.EventBinding.OTHER_SOURCE
            if (!frame.proof.postcommitLive(SystemClock.uptimeMillis())) {
                notePostFailure(frame, site, frame.proof.postcommitFailure(SystemClock.uptimeMillis()), eventKind)
                return RelativeEmptyPolicy.EventBinding.TARGET_CHANGED
            }
            if (!stable(frame, false, site, eventKind)) return RelativeEmptyPolicy.EventBinding.TARGET_CHANGED
            if (!frame.proof.postcommitLive(SystemClock.uptimeMillis())) {
                notePostFailure(frame, site, frame.proof.postcommitFailure(SystemClock.uptimeMillis()), eventKind)
                return RelativeEmptyPolicy.EventBinding.TARGET_CHANGED
            }
            val source = event.getSource(0)
            site = "EVENT_AFTER_SOURCE"
            if (!frame.proof.postcommitLive(SystemClock.uptimeMillis())) {
                notePostFailure(frame, site, frame.proof.postcommitFailure(SystemClock.uptimeMillis()), eventKind)
                return RelativeEmptyPolicy.EventBinding.TARGET_CHANGED
            }
            if (!stable(frame, false, site, eventKind)) return RelativeEmptyPolicy.EventBinding.TARGET_CHANGED
            if (!frame.proof.postcommitLive(SystemClock.uptimeMillis())) {
                notePostFailure(frame, site, frame.proof.postcommitFailure(SystemClock.uptimeMillis()), eventKind)
                return RelativeEmptyPolicy.EventBinding.TARGET_CHANGED
            }
            when {
                source == null -> RelativeEmptyPolicy.EventBinding.NO_SOURCE
                source == frame.node && source.windowId == frame.window &&
                    source.packageName?.toString() == targetPackage -> RelativeEmptyPolicy.EventBinding.MATCH
                else -> RelativeEmptyPolicy.EventBinding.OTHER_SOURCE
            }
        }.getOrElse {
            notePostFailure(frame, site, "QUERY_EXCEPTION", eventKind)
            RelativeEmptyPolicy.EventBinding.TARGET_CHANGED
        }
    }

    fun read(frame: Frame, before: Int, after: Int, precommit: Boolean,
        active: (() -> Boolean)? = null): RelativeEmptyPolicy.Sample? {
        val secondPrecommit = if (precommit && signedFixtureTrace() &&
            statusPrecommitTrace === frame.precommitTrace) frame.precommitTrace.beginRead() else false
        var site = "READ_BEFORE_IPC"
        fun fail(reason: String): Boolean = failed(frame, precommit, site, reason)
        fun live(): Boolean {
            if (active?.invoke() == false) return fail("ACTIVE_FALSE")
            val now = SystemClock.uptimeMillis()
            if (if (precommit) !frame.proof.precommitLive(now) else !frame.proof.postcommitLive(now))
                return fail(frame.proof.postcommitFailure(now))
            return true
        }
        if (!precommit && statusTrace === frame.trace)
            frame.trace.started(frame.proof.dispatchElapsed(SystemClock.uptimeMillis()))
        return try {
            if (!live() || !stable(frame, precommit, site) || !live()) return null
            reads++
            if (precommit) preReadCalls++ else postReadCalls++
            site = "READ_IPC"
            if (secondPrecommit) frame.precommitTrace.ipcEntered(true)
            if (!precommit && statusTrace === frame.trace)
                frame.trace.ipc("ENTERED", frame.proof.dispatchElapsed(SystemClock.uptimeMillis()))
            val surrounding = frame.input.connection.getSurroundingText(before, after,
                InputConnection.GET_TEXT_WITH_STYLES)
            if (secondPrecommit) frame.precommitTrace.ipcReturned(true)
            if (!precommit && statusTrace === frame.trace)
                frame.trace.ipc(if (surrounding == null) "NULL" else "RETURNED",
                    frame.proof.dispatchElapsed(SystemClock.uptimeMillis()))
            if (surrounding == null) {
                fail("READ_IPC_NULL")
                return null
            }
            site = "READ_AFTER_IPC"
            if (!live() || !stable(frame, precommit, site) || !live()) return null
            val text = surrounding.text
            // Selected text can exceed the requested bounds. Never retain oversized context.
            if (text.length > 514 || (precommit && text.isNotEmpty())) {
                fail("READ_CONTEXT_UNSAFE")
                return null
            }
            val composing = (text as? Spanned)?.let { styled -> styled.getSpans(0, styled.length, Any::class.java)
                .any { styled.getSpanFlags(it) and Spanned.SPAN_COMPOSING != 0 } } ?: false
            RelativeEmptyPolicy.Sample(text.toString(), surrounding.offset, surrounding.selectionStart,
                surrounding.selectionEnd, composing).also {
                    if (secondPrecommit) frame.precommitTrace.sampleReady(true)
                }
        } catch (_: Throwable) {
            if (!precommit && site == "READ_IPC" && statusTrace === frame.trace)
                frame.trace.ipc("EXCEPTION", frame.proof.dispatchElapsed(SystemClock.uptimeMillis()))
            fail("QUERY_EXCEPTION")
            null
        }
    }
}
