package com.koscribe.smoke

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.text.Editable
import android.text.Spanned
import android.text.TextWatcher
import android.text.TextUtils
import android.text.style.UnderlineSpan
import android.view.View
import android.view.MotionEvent
import android.view.InputDevice
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import android.view.WindowInsets
import android.view.WindowManager
import android.view.Display
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.SurroundingText
import android.view.inputmethod.TextAttribute
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.lang.ref.WeakReference
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Optional public node shape for the signed, initially empty pair of real text editors. */
internal enum class FocusedEmptyVariant(val editable: Boolean, val offset: Int) {
    RELATIVE(false, -1), ABSOLUTE(false, 0),
    EDITABLE_RELATIVE(true, -1), EDITABLE_ABSOLUTE(true, 0)
}

/** One standard editor containing only synthetic fixture text; no send action. */
class SmokeEditorActivity : Activity() {
    companion object {
        const val EXTRA_OMIT_PROTECTED_EDITOR = "com.koscribe.smoke.OMIT_PROTECTED_EDITOR"
        const val EXTRA_MANUAL_FIXTURE = "com.koscribe.smoke.MANUAL_FIXTURE"
        const val EXTRA_COMPOSED_FIXTURES = "com.koscribe.smoke.COMPOSED_FIXTURES"
        const val EXTRA_REVIEW_SURFACE_PROBE = "com.koscribe.smoke.REVIEW_SURFACE_PROBE"
        const val EXTRA_STABLE_AUTO_FIXTURE = "com.koscribe.smoke.STABLE_AUTO_FIXTURE"
        const val EXTRA_MANUAL_RESULT_FIXTURE = "com.koscribe.smoke.MANUAL_RESULT_FIXTURE"
        const val EXTRA_MANUAL_RECHECK_FIXTURE = "com.koscribe.smoke.MANUAL_RECHECK_FIXTURE"
        const val EXTRA_RELATIVE_READ_FIXTURE = "com.koscribe.smoke.RELATIVE_READ_FIXTURE"
        const val EXTRA_RELATIVE_INSERT_FIXTURE = "com.koscribe.smoke.RELATIVE_INSERT_FIXTURE"
        const val EXTRA_FOCUSED_EMPTY = "com.koscribe.smoke.FOCUSED_EMPTY"
        const val EXTRA_RELATIVE_ACK_WITHOUT_CHANGE = "com.koscribe.smoke.RELATIVE_ACK_WITHOUT_CHANGE"
        const val EXTRA_RELATIVE_HIDDEN_SUFFIX = "com.koscribe.smoke.RELATIVE_HIDDEN_SUFFIX"
        const val EXTRA_RELATIVE_POSTCOMMIT_CLASS_DRIFT =
            "com.koscribe.smoke.RELATIVE_POSTCOMMIT_CLASS_DRIFT"
        const val EXTRA_RELATIVE_POSTCOMMIT_NODE_DRIFT =
            "com.koscribe.smoke.RELATIVE_POSTCOMMIT_NODE_DRIFT"
        const val EXTRA_RELATIVE_POSTCOMMIT_LOOKALIKE_SWITCH =
            "com.koscribe.smoke.RELATIVE_POSTCOMMIT_LOOKALIKE_SWITCH"
        const val EXTRA_RELATIVE_PRECOMMIT_STABLE =
            "com.koscribe.smoke.RELATIVE_PRECOMMIT_STABLE"
        const val EXTRA_RELATIVE_PRECOMMIT_LOOKALIKE_SWITCH =
            "com.koscribe.smoke.RELATIVE_PRECOMMIT_LOOKALIKE_SWITCH"
        const val EXTRA_RELATIVE_POSTREAD_STABLE =
            "com.koscribe.smoke.RELATIVE_POSTREAD_STABLE"
        const val EXTRA_RELATIVE_POSTREAD_LOOKALIKE_SWITCH =
            "com.koscribe.smoke.RELATIVE_POSTREAD_LOOKALIKE_SWITCH"
        const val NODE_PAIR_FIXED_PHRASE = "수정했어요🙂 지금 출발해요."
        const val NODE_PAIR_FIXED_ENGLISH_PHRASE = "Hello, I will arrive in ten minutes."
        const val COMPOSED_WRONG_RESULT = "Incorrect synthetic composed result."
        @Volatile
        var current = WeakReference<SmokeEditorActivity>(null)
            private set
        /** Fixed, content-free lifecycle codes for pre-cleanup fixture diagnostics. */
        @Volatile var lifecycleCode = "NOT_CREATED"
            private set
        @Volatile var windowFocused = false
            private set
        @Volatile var createCount = 0
            private set
        @Volatile var attachCount = 0
            private set
        @Volatile var detachCount = 0
            private set
        @Volatile var focusCallbackCount = 0
            private set
        @Volatile var postResumeHeartbeatCount = 0
            private set
        @Volatile var displayCode = "UNKNOWN"
            private set
    }

    private lateinit var fixtureRoot: LinearLayout
    private lateinit var heading: TextView
    private lateinit var messageEditor: EditText
    private var relativeNodePairFrame: FrameLayout? = null
    @Volatile private var relativeNodePairExpectedText = NODE_PAIR_FIXED_PHRASE
    private var probeLogicalEpoch = 0
    @Volatile private var manualRecheckArmed = false
    @Volatile private var manualRecheckSwitch = false
    @Volatile private var manualRecheckMoveCaret = false
    @Volatile private var manualRecheckOriginalReads = 0
    @Volatile private var manualRecheckAlternateReads = 0
    @Volatile private var manualRecheckTriggerRead = 0
    @Volatile private var manualRecheckSampleBeforeSwitch = false
    @Volatile private var manualRecheckSampleMatchedOriginal = false
    @Volatile private var manualRecheckSampleCaretStart = -1
    @Volatile private var manualRecheckSampleCaretEnd = -1
    @Volatile private var manualRecheckSwitchFocusedAlternate = false
    @Volatile private var manualRecheckSwitchCompletedBeforeReturn = false
    @Volatile private var manualRecheckCaretMoved = false
    @Volatile private var manualRecheckCaretCompletedBeforeReturn = false

    data class ManualRecheckReceipt(val originalStyledReads: Int, val alternateStyledReads: Int,
        val triggerRead: Int, val sampleBeforeSwitch: Boolean,
        val sampleMatchedOriginal: Boolean, val switchedToAlternate: Boolean,
        val sampleCaretStart: Int, val sampleCaretEnd: Int,
        val switchCompletedBeforeReturn: Boolean,
        val caretMoved: Boolean, val caretCompletedBeforeReturn: Boolean,
        val originalCommitCalls: Int, val alternateCommitCalls: Int)

    fun manualRecheckOriginalEditor(): EditText? = findViewById(R.id.local_recheck_original_editor)
    fun manualRecheckAlternateEditor(): EditText? = findViewById(R.id.local_recheck_alternate_editor)

    /** A new owned test invocation may reuse this Activity after the previous one ended. */
    fun resetManualPrecommitFixture(): Boolean {
        if (!intent.getBooleanExtra(EXTRA_MANUAL_RECHECK_FIXTURE, false)) return false
        val original = manualRecheckOriginalEditor() as? ManualRecheckEditor ?: return false
        val alternate = manualRecheckAlternateEditor() as? ManualRecheckEditor ?: return false
        manualRecheckArmed = false
        original.resetCommitCalls()
        alternate.resetCommitCalls()
        return true
    }

    /** Arm only after REVIEW is READY and the test has deliberately selected the owned target. */
    fun armManualPrecommitRecheck(switchDuringFinalRead: Boolean): Boolean =
        armManualPrecommitRecheckInternal(switchDuringFinalRead, false)

    fun armManualPrecommitCaretMove(): Boolean = armManualPrecommitRecheckInternal(false, true)

    private fun armManualPrecommitRecheckInternal(switchDuringFinalRead: Boolean,
        moveCaretDuringFinalRead: Boolean): Boolean {
        if (!intent.getBooleanExtra(EXTRA_MANUAL_RECHECK_FIXTURE, false)) return false
        val original = manualRecheckOriginalEditor() as? ManualRecheckEditor ?: return false
        val alternate = manualRecheckAlternateEditor() as? ManualRecheckEditor ?: return false
        if (!original.isFocused || alternate.isFocused || original.commitCalls != 0 ||
            alternate.commitCalls != 0) return false
        manualRecheckOriginalReads = 0
        manualRecheckAlternateReads = 0
        manualRecheckTriggerRead = 0
        manualRecheckSampleBeforeSwitch = false
        manualRecheckSampleMatchedOriginal = false
        manualRecheckSampleCaretStart = -1
        manualRecheckSampleCaretEnd = -1
        manualRecheckSwitchFocusedAlternate = false
        manualRecheckSwitchCompletedBeforeReturn = false
        manualRecheckCaretMoved = false
        manualRecheckCaretCompletedBeforeReturn = false
        manualRecheckSwitch = switchDuringFinalRead
        manualRecheckMoveCaret = moveCaretDuringFinalRead
        manualRecheckArmed = true
        return true
    }

    fun manualRecheckReceipt(): ManualRecheckReceipt = ManualRecheckReceipt(
        manualRecheckOriginalReads, manualRecheckAlternateReads, manualRecheckTriggerRead,
        manualRecheckSampleBeforeSwitch, manualRecheckSampleMatchedOriginal,
        manualRecheckSwitchFocusedAlternate,
        manualRecheckSampleCaretStart, manualRecheckSampleCaretEnd,
        manualRecheckSwitchCompletedBeforeReturn,
        manualRecheckCaretMoved, manualRecheckCaretCompletedBeforeReturn,
        (manualRecheckOriginalEditor() as? ManualRecheckEditor)?.commitCalls ?: -1,
        (manualRecheckAlternateEditor() as? ManualRecheckEditor)?.commitCalls ?: -1)

    private fun manualRecheckRead(original: Boolean, sample: SurroundingText?) {
        if (!manualRecheckArmed) return
        if (!original) { manualRecheckAlternateReads++; return }
        val count = ++manualRecheckOriginalReads
        if ((!manualRecheckSwitch && !manualRecheckMoveCaret) || count != 2) return
        manualRecheckTriggerRead = count
        manualRecheckSampleBeforeSwitch = sample != null
        manualRecheckSampleCaretStart = sample?.selectionStart ?: -1
        manualRecheckSampleCaretEnd = sample?.selectionEnd ?: -1
        val mutateEditor = {
            val source = manualRecheckOriginalEditor()
            val alternate = manualRecheckAlternateEditor()
            if (source != null && alternate != null) {
                manualRecheckSampleMatchedOriginal = sample?.let {
                    it.offset == 0 && it.text.toString() == source.text.toString() &&
                        it.selectionStart == source.selectionStart && it.selectionEnd == source.selectionEnd
                } == true
                // Change one owned editor fact before the stale sample returns to KoScribe.
                if (manualRecheckSwitch) {
                    source.clearFocus()
                    manualRecheckSwitchFocusedAlternate = alternate.requestFocus() && alternate.isFocused
                } else {
                    source.setSelection(source.text.length)
                    manualRecheckCaretMoved = source.isFocused && !alternate.isFocused &&
                        source.selectionStart == source.text.length &&
                        source.selectionEnd == source.text.length &&
                        sample?.selectionStart != source.selectionStart
                }
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) mutateEditor()
        else {
            // Only wait for our own fixture UI operation, never a product callback.
            val done = CountDownLatch(1)
            if (!Handler(Looper.getMainLooper()).post {
                    try { mutateEditor() } finally { done.countDown() }
                }) throw IllegalStateException("OWN_UI_SWITCH_POST_FAILED")
            if (!done.await(1_500, TimeUnit.MILLISECONDS))
                throw IllegalStateException("OWN_UI_SWITCH_TIMED_OUT")
        }
        manualRecheckSwitchCompletedBeforeReturn = manualRecheckSwitchFocusedAlternate
        manualRecheckCaretCompletedBeforeReturn = manualRecheckCaretMoved
    }

    /** Fixture-only oracle; the product cannot read this logical target marker. */
    fun probeLogicalEpoch(): Int = probeLogicalEpoch
    fun probeOriginalEditor(): EditText = messageEditor
    fun probeAlternateEditor(): EditText? = findViewById(R.id.local_probe_alternate_editor)
    fun stableAutoEditor(): EditText? = findViewById(R.id.stable_auto_editor)
    fun stableAutoAlternateEditor(): EditText? = findViewById(R.id.stable_auto_alternate_editor)
    fun manualResultTargetEditor(): EditText? = findViewById(R.id.local_result_target_editor)
    fun relativeReadEditor(): EditText? = findViewById(R.id.local_relative_read_editor)
    internal fun focusedEmptyOriginVerified(): Boolean =
        (relativeReadEditor() as? RelativeReadEditor)?.focusedEmptyOrigin == true
    fun relativeNodePairAlternateEditor(): EditText? =
        findViewById(R.id.local_relative_node_pair_alternate_editor)
    /** One fixed setup edit before the original field is focused or Insert is attempted. */
    fun seedRelativeNodePairAlternate(expected: String): Boolean {
        val mode = relativeNodePairMode()
        if (mode !in setOf("LOOKALIKE_SWITCH", "POSTREAD_STABLE", "POSTREAD_SWITCH") ||
            (expected != NODE_PAIR_FIXED_PHRASE &&
                !(mode == "POSTREAD_SWITCH" && expected == NODE_PAIR_FIXED_ENGLISH_PHRASE)))
            return false
        val original = relativeReadEditor() as? RelativeReadEditor ?: return false
        if (original.isFocused || original.text.isNotEmpty() ||
            original.commitCallCount != 0) return false
        val seeded = (relativeNodePairAlternateEditor() as? RelativeReadEditor)
            ?.seedNodePairAlternate(expected) == true
        if (seeded) relativeNodePairExpectedText = expected
        return seeded
    }
    /** Fixed fixture payload captured before either editor is focused for Insert. */
    fun relativeNodePairExpectedText(): String = relativeNodePairExpectedText
    data class RelativeNodePairFieldSnapshot(val text: String, val selectionStart: Int,
        val selectionEnd: Int, val focused: Boolean, val inputActive: Boolean,
        val attached: Boolean, val viewIdentity: Int, val editableIdentity: Int,
        val connectionCreates: Int, val connectionCloses: Int, val commitCalls: Int,
        val appliedCommits: Int, val fixtureSeedCount: Int,
        val lastCommitConnectionId: Int,
        val currentConnectionId: Int, val virtualNodeId: Int,
        val boundsLeft: Int, val boundsTop: Int, val boundsRight: Int,
        val boundsBottom: Int)
    data class RelativeNodePairSnapshot(val mode: String, val transition: String,
        val original: RelativeNodePairFieldSnapshot,
        val alternate: RelativeNodePairFieldSnapshot?)
    /** Read on the fixture main thread. This oracle is never passed to KoScribe. */
    fun relativeNodePairSnapshot(): RelativeNodePairSnapshot? {
        val mode = relativeNodePairMode()
        if (mode == "NONE") return null
        val original = relativeReadEditor() as? RelativeReadEditor ?: return null
        val alternate = relativeNodePairAlternateEditor() as? RelativeReadEditor
        return RelativeNodePairSnapshot(mode, original.nodePairTransitionState(),
            original.nodePairFieldSnapshot(), alternate?.nodePairFieldSnapshot())
    }
    data class RelativePrecommitReadSnapshot(val mode: String, val armed: Boolean,
        val originalStyledReads: Int, val alternateStyledReads: Int, val triggerRead: Int,
        val sampleText: String?, val sampleOffset: Int, val sampleStart: Int,
        val sampleEnd: Int, val sampleMatchedOriginal: Boolean,
        val sampleReturnedToWriter: Boolean, val switchCompletedBeforeReturn: Boolean,
        val focusedAtReturn: String,
        val switchState: String)

    /** Arm only after the real masked A field is served and the fixture is idle. */
    fun armRelativePrecommitRead(): Boolean {
        val mode = relativeNodePairMode()
        if (mode !in setOf("PRECOMMIT_STABLE", "PRECOMMIT_SWITCH")) return false
        val original = relativeReadEditor() as? RelativeReadEditor ?: return false
        val alternate = relativeNodePairAlternateEditor() as? RelativeReadEditor
        val input = getSystemService(InputMethodManager::class.java)
        if (current.get() !== this || !window.decorView.hasWindowFocus() ||
            !original.isAttachedToWindow || !original.isFocused || !input.isActive(original) ||
            original.text.isNotEmpty() || original.selectionStart != 0 ||
            original.selectionEnd != 0 || original.commitCallCount != 0 ||
            (alternate == null ||
                !alternate.isAttachedToWindow || alternate.visibility != View.INVISIBLE ||
                alternate.isFocused || alternate.text.isNotEmpty() ||
                alternate.selectionStart != 0 || alternate.selectionEnd != 0 ||
                alternate.commitCallCount != 0)) return false
        if (alternate != null && !alternate.armPrecommitRead()) return false
        return original.armPrecommitRead()
    }

    /** Fixture-process oracle only; never exposed to KoScribe. */
    fun relativePrecommitReadSnapshot(): RelativePrecommitReadSnapshot? {
        val mode = relativeNodePairMode()
        if (mode !in setOf("PRECOMMIT_STABLE", "PRECOMMIT_SWITCH")) return null
        val original = relativeReadEditor() as? RelativeReadEditor ?: return null
        val alternate = relativeNodePairAlternateEditor() as? RelativeReadEditor
        return original.precommitReadSnapshot(mode, alternate?.precommitStyledReads ?: 0)
    }
    data class RelativePostreadSnapshot(val mode: String, val armed: Boolean,
        val originalStyledReads: Int, val alternateStyledReads: Int,
        val sampleText: String?, val sampleOffset: Int, val sampleStart: Int,
        val sampleEnd: Int, val sampleMatchedOriginal: Boolean,
        val sampleReturnedToWriter: Boolean, val switchCompletedBeforeReturn: Boolean,
        val focusedAtReturn: String, val readConnectionId: Int,
        val sampleAtMs: Long, val returnedAtMs: Long, val rotatedAtMs: Long,
        val heldSelectionCallbacks: Int, val heldSelectionEvents: Int,
        val heldSelectionReleased: Boolean, val state: String)

    /** Both paired cases start with the same empty A and preseeded hidden B. */
    fun armRelativePostread(): Boolean {
        val mode = relativeNodePairMode()
        if (mode !in setOf("POSTREAD_STABLE", "POSTREAD_SWITCH")) return false
        val original = relativeReadEditor() as? RelativeReadEditor ?: return false
        val alternate = relativeNodePairAlternateEditor() as? RelativeReadEditor ?: return false
        val input = getSystemService(InputMethodManager::class.java)
        if (current.get() !== this || !window.decorView.hasWindowFocus() ||
            !original.isAttachedToWindow || !original.isFocused || !input.isActive(original) ||
            original.text.isNotEmpty() || original.selectionStart != 0 ||
            original.selectionEnd != 0 || original.commitCallCount != 0 ||
            !alternate.isAttachedToWindow || alternate.visibility != View.INVISIBLE ||
            alternate.isFocused || alternate.text.toString() != relativeNodePairExpectedText ||
            alternate.selectionStart != relativeNodePairExpectedText.length ||
            alternate.selectionEnd != relativeNodePairExpectedText.length ||
            alternate.commitCallCount != 0) return false
        if (!alternate.armPostread()) return false
        return original.armPostread()
    }

    fun relativePostreadSnapshot(): RelativePostreadSnapshot? {
        val mode = relativeNodePairMode()
        if (mode !in setOf("POSTREAD_STABLE", "POSTREAD_SWITCH")) return null
        val original = relativeReadEditor() as? RelativeReadEditor ?: return null
        val alternate = relativeNodePairAlternateEditor() as? RelativeReadEditor ?: return null
        return original.postreadSnapshot(mode, alternate.postreadStyledReads)
    }

    /** Called only after the test has observed exact-read confirmation and panel collapse. */
    fun rotateRelativeNodeAfterConfirmed(): Boolean {
        if (relativeNodePairMode() != "POSTREAD_STABLE" || current.get() !== this ||
            !window.decorView.hasWindowFocus()) return false
        return (relativeReadEditor() as? RelativeReadEditor)?.rotatePostreadNode() == true
    }
    data class RelativeTapTrace(val downs: Int, val ups: Int, val cancels: Int,
        val downHandled: Boolean, val upHandled: Boolean, val downInside: Boolean,
        val upInside: Boolean, val downUptime: Long, val upUptime: Long,
        val upCompletionUptime: Long, val touchSource: Boolean, val finger: Boolean)
    /** The test reads this fixture-local oracle; KoScribe never receives it. */
    fun armRelativeTapTrace(): Boolean =
        (relativeReadEditor() as? RelativeReadEditor)?.armTapTrace() == true
    fun relativeTapTrace(): RelativeTapTrace? =
        (relativeReadEditor() as? RelativeReadEditor)?.tapTrace()
    /** Fixture-process oracle only; never exposed to KoScribe's eligibility policy. */
    fun relativeInsertCommitCounts(): Pair<Int, Int>? =
        (relativeReadEditor() as? RelativeReadEditor)?.takeIf { it.observeCommits }
            ?.let { it.commitCallCount to it.appliedCommitCount }
    /** Fixture-local edit count starts when the masked editor is constructed. */
    fun relativeInsertTargetTextChanges(): Int? =
        (relativeReadEditor() as? RelativeReadEditor)?.takeIf { it.observeCommits }
            ?.textChangeCount
    fun armRelativeInsertFirstReadMutation(): Boolean =
        (relativeReadEditor() as? RelativeReadEditor)?.armFirstReadMutation() == true
    fun relativeInsertFirstReadMutationState(): String =
        (relativeReadEditor() as? RelativeReadEditor)?.firstReadMutationState() ?: "UNAVAILABLE"
    fun armRelativeInsertHiddenSuffix(): Boolean =
        (relativeReadEditor() as? RelativeReadEditor)?.armHiddenSuffix() == true
    fun relativeInsertHiddenSuffixState(): String =
        (relativeReadEditor() as? RelativeReadEditor)?.hiddenSuffixState() ?: "UNAVAILABLE"
    fun relativeInsertPostcommitClassDriftState(): String =
        (relativeReadEditor() as? RelativeReadEditor)?.postcommitClassDriftState() ?: "UNAVAILABLE"
    data class RelativeInsertDiagnostic(val connections: Int, val selectionCallbacks: Int,
        val selectionCategory: String, val totalBegins: Int, val totalEnds: Int,
        val latestBegins: Int, val latestBeginReturnedTrue: Int, val latestEnds: Int,
        val latestEndReturnedTrue: Int, val latestCallDepth: Int, val latestBeginResult: String,
        val latestEndResult: String)
    fun relativeInsertDiagnostic(): RelativeInsertDiagnostic? =
        (relativeReadEditor() as? RelativeReadEditor)?.takeIf { it.observeCommits }
            ?.diagnostic()
    /** Immutable fixture-only draft ownership for this view's entire lifetime. */
    fun stableAutoDraftToken(): Any? =
        (stableAutoEditor() as? StableAutoEditor)?.logicalDraft

    fun stableAutoSelectIdenticalAlternate(): Boolean {
        if (!intent.getBooleanExtra(EXTRA_STABLE_AUTO_FIXTURE, false)) return false
        val original = stableAutoEditor() ?: return false
        val alternate = stableAutoAlternateEditor() ?: return false
        if (alternate.text.toString() != original.text.toString() ||
            alternate.selectionStart != original.selectionStart ||
            alternate.selectionEnd != original.selectionEnd) return false
        original.clearFocus()
        return alternate.requestFocus() && alternate.isFocused
    }

    fun probeSelectIdenticalAlternate(): Boolean {
        if (!intent.getBooleanExtra(EXTRA_REVIEW_SURFACE_PROBE, false)) return false
        val alternate = probeAlternateEditor() ?: return false
        if (alternate.text.toString() != messageEditor.text.toString() ||
            alternate.selectionStart != messageEditor.selectionStart ||
            alternate.selectionEnd != messageEditor.selectionEnd) return false
        messageEditor.clearFocus()
        return alternate.requestFocus() && alternate.isFocused
    }

    fun probeRebindSameView(): Boolean {
        if (!intent.getBooleanExtra(EXTRA_REVIEW_SURFACE_PROBE, false) ||
            !messageEditor.isAttachedToWindow) return false
        // A new fixture-only logical message reuses the exact view, text and caret.
        // No public editor restart is injected: indistinguishability is the point.
        probeLogicalEpoch++
        return true
    }

    private fun manualFixture(): Boolean = intent.getBooleanExtra(EXTRA_MANUAL_FIXTURE, false)
    private fun composedFixtures(): Boolean = !manualFixture() &&
        intent.getBooleanExtra(EXTRA_COMPOSED_FIXTURES, false)

    fun composedCommitCount(id: Int): Int =
        (findViewById<EditText>(id) as? ComposedCommitEditor)?.delegatedCommitCount ?: -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createCount++
        lifecycleCode = "CREATING"
        windowFocused = false
        displayCode = "UNKNOWN"
        // This window keeps the device awake only while the synthetic fixture is visible.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val density = resources.displayMetrics.density
        val margin = (20 * density + 0.5f).toInt()
        val manual = manualFixture()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
            isFocusableInTouchMode = manual
            setPadding(margin, margin, margin, margin)
        }
        fixtureRoot = root
        heading = TextView(this).apply {
            text = if (manual) "Test message" else "KoScribe synthetic editor test"
            textSize = 18f
        }
        root.addView(heading)
        messageEditor = EditText(this).apply {
            id = R.id.local_test_editor
            hint = if (manual) "Tap here to choose this empty field" else "Synthetic text only"
            minLines = 4
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        }
        root.addView(messageEditor, LinearLayout.LayoutParams(-1, (160 * density + 0.5f).toInt()))
        if (intent.getBooleanExtra(EXTRA_REVIEW_SURFACE_PROBE, false))
            root.addView(probeAlternateField(), LinearLayout.LayoutParams(-1, -2))
        if (intent.getBooleanExtra(EXTRA_STABLE_AUTO_FIXTURE, false)) {
            root.addView(stableAutoField(), LinearLayout.LayoutParams(-1, -2))
            root.addView(stableAutoAlternateField(), LinearLayout.LayoutParams(-1, -2))
        }
        if (intent.getBooleanExtra(EXTRA_MANUAL_RESULT_FIXTURE, false))
            root.addView(manualResultTargetField(), LinearLayout.LayoutParams(-1, -2))
        if (intent.getBooleanExtra(EXTRA_MANUAL_RECHECK_FIXTURE, false)) {
            root.addView(manualRecheckField(true), LinearLayout.LayoutParams(-1, -2))
            root.addView(manualRecheckField(false), LinearLayout.LayoutParams(-1, -2))
        }
        if (relativeNodePairMode() in setOf("LOOKALIKE_SWITCH", "PRECOMMIT_STABLE",
                "PRECOMMIT_SWITCH", "POSTREAD_STABLE", "POSTREAD_SWITCH"))
            root.addView(createRelativeNodePairFrame(), relativeNodePairLayoutParams())
        else if (relativeFixtureRequested())
            root.addView(relativeReadField(), LinearLayout.LayoutParams(-1, -2))
        if (composedFixtures()) {
            root.addView(composedEditor(R.id.local_composed_match_editor, false),
                LinearLayout.LayoutParams(-1, -2))
            root.addView(composedEditor(R.id.local_composed_mismatch_editor, true),
                LinearLayout.LayoutParams(-1, -2))
        }
        if (!manual && !intent.getBooleanExtra(EXTRA_OMIT_PROTECTED_EDITOR, false))
            root.addView(protectedEditor(), LinearLayout.LayoutParams(-1, -2))
        if (!manual) root.addView(uncertainEditor(), LinearLayout.LayoutParams(-1, -2))
        root.setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            val left = margin + bars.left
            val top = margin + bars.top
            val right = margin + bars.right
            val bottom = margin + bars.bottom
            if (view.paddingLeft != left || view.paddingTop != top ||
                view.paddingRight != right || view.paddingBottom != bottom)
                view.setPadding(left, top, right, bottom)
            insets
        }
        setContentView(root)
        if (manual) root.requestFocus()
        // Publish only after PhoneWindow has installed its decor/content container.
        current = WeakReference(this)
        lifecycleCode = "CONTENT_READY"
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (::fixtureRoot.isInitialized) syncFixtureMode()
    }

    private fun syncFixtureMode() {
        val manual = manualFixture()
        heading.text = if (manual) "Test message" else "KoScribe synthetic editor test"
        messageEditor.hint = if (manual) "Tap here to choose this empty field" else "Synthetic text only"
        fixtureRoot.isFocusableInTouchMode = manual
        val alternate = probeAlternateEditor()
        if (intent.getBooleanExtra(EXTRA_REVIEW_SURFACE_PROBE, false)) {
            if (alternate == null) fixtureRoot.addView(probeAlternateField(), 2,
                LinearLayout.LayoutParams(-1, -2))
        } else if (alternate != null) fixtureRoot.removeView(alternate)
        val stable = stableAutoEditor()
        val stableAlternate = stableAutoAlternateEditor()
        if (intent.getBooleanExtra(EXTRA_STABLE_AUTO_FIXTURE, false)) {
            if (stable == null) fixtureRoot.addView(stableAutoField(),
                LinearLayout.LayoutParams(-1, -2))
            if (stableAlternate == null) fixtureRoot.addView(stableAutoAlternateField(),
                LinearLayout.LayoutParams(-1, -2))
        } else {
            if (stableAlternate != null) fixtureRoot.removeView(stableAlternate)
            if (stable != null) fixtureRoot.removeView(stable)
        }
        val manualTarget = manualResultTargetEditor()
        if (intent.getBooleanExtra(EXTRA_MANUAL_RESULT_FIXTURE, false)) {
            if (manualTarget == null) fixtureRoot.addView(manualResultTargetField(),
                LinearLayout.LayoutParams(-1, -2))
        } else if (manualTarget != null) fixtureRoot.removeView(manualTarget)
        val recheckOriginal = manualRecheckOriginalEditor()
        val recheckAlternate = manualRecheckAlternateEditor()
        if (intent.getBooleanExtra(EXTRA_MANUAL_RECHECK_FIXTURE, false)) {
            if (recheckOriginal == null) fixtureRoot.addView(manualRecheckField(true),
                LinearLayout.LayoutParams(-1, -2))
            if (recheckAlternate == null) fixtureRoot.addView(manualRecheckField(false),
                LinearLayout.LayoutParams(-1, -2))
        } else {
            manualRecheckArmed = false
            if (recheckAlternate != null) fixtureRoot.removeView(recheckAlternate)
            if (recheckOriginal != null) fixtureRoot.removeView(recheckOriginal)
        }
        if (relativeNodePairMode() in setOf("LOOKALIKE_SWITCH", "PRECOMMIT_STABLE",
                "PRECOMMIT_SWITCH", "POSTREAD_STABLE", "POSTREAD_SWITCH")) {
            if (relativeNodePairFrame?.parent !== fixtureRoot) {
                val direct = relativeReadEditor()?.takeIf { it.parent === fixtureRoot }
                val index = if (direct == null) fixtureRoot.childCount else
                    fixtureRoot.indexOfChild(direct)
                if (direct != null) fixtureRoot.removeView(direct)
                fixtureRoot.addView(createRelativeNodePairFrame(), index,
                    relativeNodePairLayoutParams())
            }
        } else {
            relativeNodePairFrame?.takeIf { it.parent === fixtureRoot }
                ?.let(fixtureRoot::removeView)
            relativeNodePairFrame = null
            val relativeRead = relativeReadEditor()
            if (relativeFixtureRequested()) {
                val configured = relativeRead as? RelativeReadEditor
                if (configured == null || configured.observeCommits != relativeInsertFixture() ||
                    configured.acknowledgeWithoutChange != relativeAckWithoutChange() ||
                    configured.hiddenSelectedSuffix != relativeHiddenSuffix() ||
                    configured.postcommitClassDrift != relativePostcommitClassDrift() ||
                    configured.nodePairMode != relativeNodePairMode()) {
                    val index = if (relativeRead == null) fixtureRoot.childCount else
                        fixtureRoot.indexOfChild(relativeRead)
                    if (relativeRead != null) fixtureRoot.removeView(relativeRead)
                    fixtureRoot.addView(relativeReadField(), index,
                        LinearLayout.LayoutParams(-1, -2))
                }
            } else if (relativeRead != null) fixtureRoot.removeView(relativeRead)
            relativeNodePairAlternateEditor()?.takeIf { it.parent === fixtureRoot }
                ?.let(fixtureRoot::removeView)
        }
        val protectedField = fixtureRoot.findViewById<EditText>(R.id.local_protected_editor)
        if (manual || intent.getBooleanExtra(EXTRA_OMIT_PROTECTED_EDITOR, false)) {
            if (protectedField != null) fixtureRoot.removeView(protectedField)
        } else if (protectedField == null) {
            fixtureRoot.addView(protectedEditor(), 2, LinearLayout.LayoutParams(-1, -2))
        }
        val uncertain = fixtureRoot.findViewById<EditText>(R.id.local_uncertain_editor)
        if (manual) {
            if (uncertain != null) fixtureRoot.removeView(uncertain)
            messageEditor.clearFocus()
            fixtureRoot.requestFocus()
        } else if (uncertain == null) {
            fixtureRoot.addView(uncertainEditor(), LinearLayout.LayoutParams(-1, -2))
        }
        for ((id, mismatch) in listOf(R.id.local_composed_match_editor to false,
            R.id.local_composed_mismatch_editor to true)) {
            val existing = fixtureRoot.findViewById<EditText>(id)
            if (!composedFixtures()) {
                if (existing != null) fixtureRoot.removeView(existing)
            } else if (existing == null) {
                fixtureRoot.addView(composedEditor(id, mismatch),
                    if (mismatch) 3 else 2, LinearLayout.LayoutParams(-1, -2))
            }
        }
    }

    private fun protectedEditor(): EditText = EditText(this).apply {
        id = R.id.local_protected_editor
        hint = "Synthetic protected field"
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
    }

    private fun probeAlternateField(): EditText = EditText(this).apply {
        id = R.id.local_probe_alternate_editor
        hint = "Synthetic alternate editor"
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
    }

    private fun stableAutoField(): EditText = StableAutoEditor(this).apply {
        id = R.id.stable_auto_editor
        hint = "Stable synthetic destination"
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
    }

    private fun stableAutoAlternateField(): EditText = EditText(this).apply {
        id = R.id.stable_auto_alternate_editor
        hint = "Identical synthetic alternate"
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
    }

    private fun manualResultTargetField(): EditText = EditText(this).apply {
        id = R.id.local_result_target_editor
        hint = "Synthetic manually chosen destination"
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
    }

    private fun manualRecheckField(original: Boolean): EditText = ManualRecheckEditor(
        this, { sample -> manualRecheckRead(original, sample) }).apply {
        id = if (original) R.id.local_recheck_original_editor else R.id.local_recheck_alternate_editor
        hint = if (original) "Original guarded manual destination" else "Different owned editor"
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
    }

    private fun relativeInsertFixture(): Boolean =
        intent.getBooleanExtra(EXTRA_RELATIVE_INSERT_FIXTURE, false)

    private fun relativeAckWithoutChange(): Boolean = relativeInsertFixture() &&
        intent.getBooleanExtra(EXTRA_RELATIVE_ACK_WITHOUT_CHANGE, false)

    private fun relativeHiddenSuffix(): Boolean = relativeInsertFixture() &&
        intent.getBooleanExtra(EXTRA_RELATIVE_HIDDEN_SUFFIX, false)

    private fun relativePostcommitClassDrift(): Boolean = relativeInsertFixture() &&
        intent.getBooleanExtra(EXTRA_RELATIVE_POSTCOMMIT_CLASS_DRIFT, false)

    private fun relativeNodePairMode(): String {
        if (!relativeInsertFixture()) return "NONE"
        val drift = intent.getBooleanExtra(EXTRA_RELATIVE_POSTCOMMIT_NODE_DRIFT, false)
        val switch = intent.getBooleanExtra(EXTRA_RELATIVE_POSTCOMMIT_LOOKALIKE_SWITCH, false)
        val stable = intent.getBooleanExtra(EXTRA_RELATIVE_PRECOMMIT_STABLE, false)
        val precommitSwitch = intent.getBooleanExtra(EXTRA_RELATIVE_PRECOMMIT_LOOKALIKE_SWITCH,
            false)
        val postreadStable = intent.getBooleanExtra(EXTRA_RELATIVE_POSTREAD_STABLE, false)
        val postreadSwitch = intent.getBooleanExtra(EXTRA_RELATIVE_POSTREAD_LOOKALIKE_SWITCH, false)
        return when {
            listOf(drift, switch, stable, precommitSwitch, postreadStable,
                postreadSwitch).count { it } != 1 -> "NONE"
            drift -> "NODE_DRIFT"
            switch -> "LOOKALIKE_SWITCH"
            stable -> "PRECOMMIT_STABLE"
            precommitSwitch -> "PRECOMMIT_SWITCH"
            postreadStable -> "POSTREAD_STABLE"
            postreadSwitch -> "POSTREAD_SWITCH"
            else -> "NONE"
        }
    }

    private fun relativeFixtureRequested(): Boolean = relativeInsertFixture() ||
        intent.getBooleanExtra(EXTRA_RELATIVE_READ_FIXTURE, false)

    private fun relativeNodePairLayoutParams(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(-1, (96 * resources.displayMetrics.density + 0.5f).toInt())

    private fun createRelativeNodePairFrame(): FrameLayout = FrameLayout(this).apply {
        isFocusable = false
        isFocusableInTouchMode = false
        addView(relativeReadField(), FrameLayout.LayoutParams(-1, -1))
        addView(relativeNodePairAlternateField(), FrameLayout.LayoutParams(-1, -1))
        relativeNodePairFrame = this
    }

    private fun relativeReadField(): EditText = RelativeReadEditor(this, relativeInsertFixture(),
        relativeAckWithoutChange(), relativeHiddenSuffix(), relativePostcommitClassDrift(),
        relativeNodePairMode(), false).apply {
        id = R.id.local_relative_read_editor
        hint = if (relativeNodePairMode() == "NONE") "Synthetic relative read field"
            else "Synthetic paired editor"
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        importantForContentCapture = View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS
    }

    private fun relativeNodePairAlternateField(): EditText = RelativeReadEditor(this, true,
        false, false, false, relativeNodePairMode(), true).apply {
        id = R.id.local_relative_node_pair_alternate_editor
        hint = "Synthetic paired editor"
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        importantForContentCapture = View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS
        visibility = View.INVISIBLE
    }

    private class StableAutoEditor(context: Context) : EditText(context) {
        val logicalDraft = Any()
    }

    private fun uncertainEditor(): EditText = UncertainCommitEditor(this).apply {
        id = R.id.local_uncertain_editor
        hint = "Synthetic uncertain commit field"
        inputType = InputType.TYPE_CLASS_TEXT
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
    }

    private fun composedEditor(id: Int, mismatch: Boolean): EditText =
        ComposedCommitEditor(this, mismatch).apply {
            this.id = id
            hint = "Synthetic composed test field"
            inputType = InputType.TYPE_CLASS_TEXT
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        }

    override fun onResume() {
        super.onResume()
        if (current.get() === this) {
            lifecycleCode = "RESUMED"
            displayCode = when (display?.displayId) {
                Display.DEFAULT_DISPLAY -> "DEFAULT"
                null -> "UNKNOWN"
                else -> "OTHER"
            }
            Handler(Looper.getMainLooper()).post {
                if (current.get() === this) postResumeHeartbeatCount++
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (current.get() === this) {
            attachCount++
            displayCode = when (display?.displayId) {
                Display.DEFAULT_DISPLAY -> "DEFAULT"
                null -> "UNKNOWN"
                else -> "OTHER"
            }
        }
    }

    override fun onDetachedFromWindow() {
        if (current.get() === this) detachCount++
        super.onDetachedFromWindow()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (current.get() === this) {
            focusCallbackCount++
            windowFocused = hasFocus
            lifecycleCode = if (hasFocus) "FOCUSED" else "UNFOCUSED"
        }
    }

    override fun onPause() {
        if (current.get() === this) {
            lifecycleCode = "PAUSED"
            windowFocused = false
        }
        super.onPause()
    }

    override fun onDestroy() {
        if (current.get() === this) {
            lifecycleCode = "DESTROYED"
            windowFocused = false
            current = WeakReference(null)
        }
        super.onDestroy()
    }

}

/** Test-only served editor with deliberately incomplete public destination metadata. */
private class RelativeReadEditor(context: Context, val observeCommits: Boolean,
    val acknowledgeWithoutChange: Boolean, val hiddenSelectedSuffix: Boolean,
    val postcommitClassDrift: Boolean, val nodePairMode: String,
    private val nodePairAlternate: Boolean) : EditText(context) {
    private val focusedEmpty = if (nodePairMode in setOf("PRECOMMIT_STABLE", "PRECOMMIT_SWITCH",
            "POSTREAD_STABLE", "POSTREAD_SWITCH"))
        (context as SmokeEditorActivity).intent.getStringExtra(SmokeEditorActivity.EXTRA_FOCUSED_EMPTY)
            ?.let { FocusedEmptyVariant.valueOf(it) }
        else null
    @Volatile var focusedEmptyOrigin = false
        private set
    private val postreadExpectedText: String
        get() = (context as SmokeEditorActivity).relativeNodePairExpectedText()
    @Volatile private var nodePairVirtualId = 1
    @Volatile private var nodePairTransition = "WAITING"
    private val nodePairTransitionLock = Any()
    @Volatile private var connectionCloses = 0
    @Volatile private var currentConnectionId = 0
    @Volatile private var lastCommitConnectionId = 0
    @Volatile private var fixtureSeedCount = 0
    @Volatile private var precommitArmed = false
    @Volatile var precommitStyledReads = 0
        private set
    @Volatile private var precommitTriggerRead = 0
    @Volatile private var precommitSampleText: String? = null
    @Volatile private var precommitSampleOffset = -2
    @Volatile private var precommitSampleStart = -1
    @Volatile private var precommitSampleEnd = -1
    @Volatile private var precommitSampleMatchedOriginal = false
    @Volatile private var precommitSampleReturnedToWriter = false
    @Volatile private var precommitSwitchCompletedBeforeReturn = false
    @Volatile private var precommitFocusedAtReturn = "NONE"
    @Volatile private var precommitSwitchState = "NOT_TRIGGERED"
    @Volatile private var postreadArmed = false
    @Volatile var postreadStyledReads = 0
        private set
    @Volatile private var postreadSampleText: String? = null
    @Volatile private var postreadSampleOffset = -2
    @Volatile private var postreadSampleStart = -1
    @Volatile private var postreadSampleEnd = -1
    @Volatile private var postreadSampleMatchedOriginal = false
    @Volatile private var postreadSampleReturnedToWriter = false
    @Volatile private var postreadSwitchCompletedBeforeReturn = false
    @Volatile private var postreadFocusedAtReturn = "NONE"
    @Volatile private var postreadReadConnectionId = 0
    @Volatile private var postreadSampleAtMs = -1L
    @Volatile private var postreadReturnedAtMs = -1L
    @Volatile private var postreadRotatedAtMs = -1L
    @Volatile private var postreadState = "WAITING"
    @Volatile private var postreadHandoffExpired = false
    @Volatile private var postreadHeldSelectionCallbacks = 0
    @Volatile private var postreadHeldSelectionEvents = 0
    @Volatile private var postreadHeldSelectionStart = -1
    @Volatile private var postreadHeldSelectionEnd = -1
    @Volatile private var postreadHeldSelectionReleased = false

    private fun holdPostreadSelection(): Boolean = nodePairMode == "POSTREAD_STABLE" &&
        postreadArmed && commitCallCount > 0 && postreadState != "ROTATED"

    fun armPostread(): Boolean {
        if (postreadArmed || postreadStyledReads != 0 ||
            nodePairMode !in setOf("POSTREAD_STABLE", "POSTREAD_SWITCH")) return false
        postreadArmed = true
        return true
    }

    fun postreadSnapshot(mode: String, alternateStyledReads: Int) =
        SmokeEditorActivity.RelativePostreadSnapshot(mode, postreadArmed,
            postreadStyledReads, alternateStyledReads, postreadSampleText,
            postreadSampleOffset, postreadSampleStart, postreadSampleEnd,
            postreadSampleMatchedOriginal, postreadSampleReturnedToWriter,
            postreadSwitchCompletedBeforeReturn, postreadFocusedAtReturn,
            postreadReadConnectionId, postreadSampleAtMs, postreadReturnedAtMs,
            postreadRotatedAtMs, postreadHeldSelectionCallbacks,
            postreadHeldSelectionEvents, postreadHeldSelectionReleased, postreadState)

    fun rotatePostreadNode(): Boolean {
        if (nodePairAlternate || nodePairMode != "POSTREAD_STABLE" ||
            postreadState != "EXACT_RETURNED" || !postreadSampleReturnedToWriter ||
            nodePairTransition != "WAITING" || nodePairVirtualId != 1 ||
            commitCallCount != 1 || appliedCommitCount != 1 ||
            text.toString() != postreadExpectedText ||
            selectionStart != text.length || selectionEnd != text.length ||
            !isFocused || !isAttachedToWindow) return false
        nodePairVirtualId = 2
        nodePairTransition = "APPLIED"
        postreadRotatedAtMs = SystemClock.elapsedRealtime()
        postreadState = "ROTATED"
        sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        if (postreadHeldSelectionStart >= 0 && postreadHeldSelectionEnd >= 0) {
            super.onSelectionChanged(postreadHeldSelectionStart, postreadHeldSelectionEnd)
            if (postreadHeldSelectionEvents > 0) super.sendAccessibilityEvent(
                android.view.accessibility.AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED)
            postreadHeldSelectionReleased = true
        }
        return true
    }

    /** Return A's real exact saved sample, optionally changing the real focused editor first. */
    private fun observePostread(sample: SurroundingText?, beforeLength: Int,
        afterLength: Int, flags: Int, connectionId: Int): Boolean {
        val expected = postreadExpectedText
        if (!postreadArmed || beforeLength != expected.length + 1 ||
            afterLength != 1 || flags and InputConnection.GET_TEXT_WITH_STYLES == 0) return true
        val ordinal = ++postreadStyledReads
        if (nodePairAlternate || ordinal != 1) return true
        postreadSampleText = sample?.text?.toString()
        postreadSampleOffset = sample?.offset ?: -2
        postreadSampleStart = sample?.selectionStart ?: -1
        postreadSampleEnd = sample?.selectionEnd ?: -1
        postreadReadConnectionId = connectionId
        postreadSampleAtMs = SystemClock.elapsedRealtime()
        val owner = context as? SmokeEditorActivity
        val transition = {
            if (!postreadHandoffExpired) {
                postreadSampleMatchedOriginal = owner != null &&
                    SmokeEditorActivity.current.get() === owner &&
                    owner.relativeReadEditor() === this && sample != null &&
                    sample.text.toString() == expected &&
                    sample.offset == (focusedEmpty?.offset ?: -1) &&
                    sample.selectionStart == expected.length &&
                    sample.selectionEnd == sample.selectionStart &&
                    text.toString() == expected &&
                    selectionStart == text.length && selectionEnd == text.length &&
                    commitCallCount == 1 && appliedCommitCount == 1 &&
                    lastCommitConnectionId == connectionId && isFocused &&
                    isAttachedToWindow && owner.window.decorView.hasWindowFocus()
                if (!postreadSampleMatchedOriginal) {
                    postreadState = "BAD_SAMPLE_OR_OWNER"
                } else if (nodePairMode == "POSTREAD_STABLE") {
                    postreadFocusedAtReturn = "A"
                    postreadState = "EXACT_SAMPLED"
                } else {
                    val alternate = owner?.relativeNodePairAlternateEditor() as? RelativeReadEditor
                    if (alternate == null || alternate.nodePairMode != "POSTREAD_SWITCH" ||
                        !alternate.isAttachedToWindow || alternate.visibility != View.INVISIBLE ||
                        alternate.text.toString() != expected ||
                        alternate.selectionStart != alternate.text.length ||
                        alternate.selectionEnd != alternate.text.length ||
                        alternate.commitCallCount != 0 || alternate.appliedCommitCount != 0) {
                        postreadState = "B_NOT_READY"
                    } else {
                        alternate.visibility = View.VISIBLE
                        val switched = alternate.requestFocus() && alternate.isFocused && !isFocused
                        if (switched) visibility = View.INVISIBLE
                        postreadSwitchCompletedBeforeReturn = switched && alternate.isFocused &&
                            !isFocused && owner.window.decorView.hasWindowFocus()
                        postreadFocusedAtReturn = when {
                            postreadSwitchCompletedBeforeReturn -> "B"
                            isFocused -> "A"
                            else -> "NONE"
                        }
                        postreadState = if (postreadSwitchCompletedBeforeReturn) "SWITCHED"
                            else "FOCUS_FAILED"
                        nodePairTransition = if (postreadSwitchCompletedBeforeReturn) "APPLIED"
                            else "UNAPPLIED"
                    }
                }
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) transition() else {
            val done = CountDownLatch(1)
            if (!Handler(Looper.getMainLooper()).post {
                    try { transition() } finally { done.countDown() }
                }) {
                postreadState = "POST_FAILED"
                return false
            }
            if (!done.await(1_500L, TimeUnit.MILLISECONDS)) {
                postreadHandoffExpired = true
                postreadState = "TIMED_OUT"
                return false
            }
        }
        return postreadState == "EXACT_SAMPLED" ||
            (postreadState == "SWITCHED" && postreadSwitchCompletedBeforeReturn)
    }

    fun armPrecommitRead(): Boolean {
        if (precommitArmed || precommitStyledReads != 0 ||
            nodePairMode !in setOf("PRECOMMIT_STABLE", "PRECOMMIT_SWITCH")) return false
        precommitArmed = true
        return true
    }

    fun precommitReadSnapshot(mode: String, alternateStyledReads: Int) =
        SmokeEditorActivity.RelativePrecommitReadSnapshot(mode, precommitArmed,
            precommitStyledReads, alternateStyledReads, precommitTriggerRead,
            precommitSampleText, precommitSampleOffset, precommitSampleStart,
            precommitSampleEnd, precommitSampleMatchedOriginal,
            precommitSampleReturnedToWriter,
            precommitSwitchCompletedBeforeReturn, precommitFocusedAtReturn,
            precommitSwitchState)

    /** The real A connection has supplied its styled sample before this changes focus. */
    private fun observePrecommitStyledRead(sample: SurroundingText?, beforeLength: Int,
        afterLength: Int, flags: Int): Boolean {
        if (!precommitArmed || beforeLength != 1 || afterLength != 1 ||
            flags and InputConnection.GET_TEXT_WITH_STYLES == 0) return true
        val ordinal = ++precommitStyledReads
        if (nodePairAlternate || ordinal != 2) return true
        precommitTriggerRead = ordinal
        precommitSampleText = sample?.text?.toString()
        precommitSampleOffset = sample?.offset ?: -2
        precommitSampleStart = sample?.selectionStart ?: -1
        precommitSampleEnd = sample?.selectionEnd ?: -1
        val owner = context as? SmokeEditorActivity
        val transition = {
            precommitSampleMatchedOriginal = owner != null &&
                SmokeEditorActivity.current.get() === owner &&
                owner.relativeReadEditor() === this && sample != null &&
                sample.offset == (focusedEmpty?.offset ?: -1) &&
                sample.text.isEmpty() && sample.selectionStart == 0 &&
                sample.selectionEnd == 0 && text.isEmpty() &&
                selectionStart == 0 && selectionEnd == 0 && isFocused &&
                isAttachedToWindow && owner.window.decorView.hasWindowFocus()
            if (!precommitSampleMatchedOriginal) {
                precommitSwitchState = "BAD_SAMPLE_OR_OWNER"
            } else if (nodePairMode == "PRECOMMIT_STABLE") {
                precommitFocusedAtReturn = "A"
                precommitSwitchState = "STABLE"
            } else {
                val alternate = owner?.relativeNodePairAlternateEditor() as? RelativeReadEditor
                if (alternate == null || alternate.nodePairMode != "PRECOMMIT_SWITCH" ||
                    !alternate.isAttachedToWindow || alternate.visibility != View.INVISIBLE ||
                    alternate.text.isNotEmpty() || alternate.selectionStart != 0 ||
                    alternate.selectionEnd != 0 || alternate.commitCallCount != 0) {
                    precommitSwitchState = "B_NOT_READY"
                } else {
                    alternate.visibility = View.VISIBLE
                    val switched = alternate.requestFocus() && alternate.isFocused && !isFocused
                    if (switched) visibility = View.INVISIBLE
                    precommitSwitchCompletedBeforeReturn = switched && alternate.isFocused &&
                        !isFocused && owner?.window?.decorView?.hasWindowFocus() == true
                    precommitFocusedAtReturn = when {
                        precommitSwitchCompletedBeforeReturn -> "B"
                        isFocused -> "A"
                        else -> "NONE"
                    }
                    precommitSwitchState = if (precommitSwitchCompletedBeforeReturn)
                        "APPLIED" else "FOCUS_FAILED"
                    nodePairTransition = precommitSwitchState
                }
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) transition() else {
            val done = CountDownLatch(1)
            if (!Handler(Looper.getMainLooper()).post {
                    try { transition() } finally { done.countDown() }
                }) {
                precommitSwitchState = "POST_FAILED"
                return false
            }
            if (!done.await(1_500L, TimeUnit.MILLISECONDS)) {
                precommitSwitchState = "TIMED_OUT"
                return false
            }
        }
        // A failed switch never returns the stale A sample to the writer.
        return precommitSwitchState == "STABLE" ||
            (precommitSwitchState == "APPLIED" && precommitSwitchCompletedBeforeReturn)
    }

    fun nodePairTransitionState(): String = nodePairTransition

    fun nodePairFieldSnapshot(): SmokeEditorActivity.RelativeNodePairFieldSnapshot {
        val input = context.getSystemService(InputMethodManager::class.java)
        val creates = synchronized(diagnosticLock) { connectionCreates }
        val position = IntArray(2)
        getLocationOnScreen(position)
        return SmokeEditorActivity.RelativeNodePairFieldSnapshot(text.toString(),
            selectionStart, selectionEnd, isFocused, input.isActive(this), isAttachedToWindow,
            System.identityHashCode(this), System.identityHashCode(text), creates,
            connectionCloses, commitCallCount, appliedCommitCount, fixtureSeedCount,
            lastCommitConnectionId, currentConnectionId, nodePairVirtualId,
            position[0], position[1], position[0] + width, position[1] + height)
    }

    /** Prepare the hidden second EditText before the one-write trial starts. */
    fun seedNodePairAlternate(expected: String): Boolean {
        if (!nodePairAlternate || nodePairMode !in setOf("LOOKALIKE_SWITCH",
                "POSTREAD_STABLE", "POSTREAD_SWITCH") ||
            (expected != SmokeEditorActivity.NODE_PAIR_FIXED_PHRASE &&
                !(nodePairMode == "POSTREAD_SWITCH" &&
                    expected == SmokeEditorActivity.NODE_PAIR_FIXED_ENGLISH_PHRASE)) ||
            visibility != View.INVISIBLE || isFocused || text.isNotEmpty() ||
            fixtureSeedCount != 0 || commitCallCount != 0) return false
        text.replace(0, 0, expected)
        setSelection(expected.length)
        fixtureSeedCount++
        return text.toString() == expected && selectionStart == expected.length &&
            selectionEnd == expected.length
    }

    private val nodePairProvider = object : AccessibilityNodeProvider() {
        override fun createAccessibilityNodeInfo(virtualViewId: Int): AccessibilityNodeInfo? =
            when (virtualViewId) {
                AccessibilityNodeProvider.HOST_VIEW_ID -> makeHostNode()
                nodePairVirtualId -> makeVirtualEditorNode()
                else -> null // Retired virtual IDs must not resolve after a drift.
            }

        override fun findFocus(focus: Int): AccessibilityNodeInfo? =
            if (focus == AccessibilityNodeInfo.FOCUS_INPUT && isFocused)
                makeVirtualEditorNode() else null
    }

    override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider? =
        if (nodePairMode == "NONE") super.getAccessibilityNodeProvider() else nodePairProvider

    private fun makeHostNode(): AccessibilityNodeInfo = AccessibilityNodeInfo.obtain(this).also {
        super.onInitializeAccessibilityNodeInfo(it)
        it.isFocused = false
        it.isEditable = false
        it.inputType = InputType.TYPE_NULL
        it.setTextSelection(-1, -1)
        it.viewIdResourceName = null
        it.text = null
        it.addChild(this, nodePairVirtualId)
    }

    private fun makeVirtualEditorNode(): AccessibilityNodeInfo = AccessibilityNodeInfo.obtain().also {
        it.setSource(this, nodePairVirtualId)
        it.setParent(this)
        it.packageName = context.packageName
        it.className = "android.widget.EditText"
        it.text = text
        it.isFocusable = true
        // Legacy masked nodes hide both flags. The focused variant reflects actual input focus.
        it.isFocused = focusedEmpty != null && this@RelativeReadEditor.isFocused
        it.isEditable = focusedEmpty?.editable ?: false
        it.isEnabled = isEnabled
        it.isVisibleToUser = isShown
        it.inputType = InputType.TYPE_NULL
        it.setTextSelection(-1, -1)
        it.setBoundsInParent(Rect(0, 0, width, height))
        val position = IntArray(2)
        getLocationOnScreen(position)
        it.setBoundsInScreen(Rect(position[0], position[1],
            position[0] + width, position[1] + height))
    }

    private fun applyNodePairTransition() {
        if (nodePairMode !in setOf("NODE_DRIFT", "LOOKALIKE_SWITCH") ||
            nodePairAlternate || nodePairTransition != "WAITING") return
        val change = { synchronized(nodePairTransitionLock) {
            if (nodePairTransition != "WAITING") return@synchronized
            val owner = context as? SmokeEditorActivity
            if (owner == null || SmokeEditorActivity.current.get() !== owner ||
                owner.relativeReadEditor() !== this || !isAttachedToWindow || !isFocused ||
                appliedCommitCount != 1) {
                nodePairTransition = "UNAPPLIED"
            } else if (nodePairMode == "NODE_DRIFT") {
                nodePairVirtualId = 2
                nodePairTransition = "APPLIED"
                sendAccessibilityEvent(
                    android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
            } else {
                val alternate = owner.relativeNodePairAlternateEditor() as? RelativeReadEditor
                if (alternate == null || !alternate.isAttachedToWindow ||
                    alternate.visibility != View.INVISIBLE || alternate.fixtureSeedCount != 1 ||
                    alternate.text.toString() != text.toString() ||
                    alternate.selectionStart != selectionStart ||
                    alternate.selectionEnd != selectionEnd || alternate.commitCallCount != 0) {
                    nodePairTransition = "UNAPPLIED"
                } else {
                    alternate.visibility = View.VISIBLE
                    val switched = alternate.requestFocus() && alternate.isFocused && !isFocused
                    if (switched) visibility = View.INVISIBLE
                    nodePairTransition = if (switched) "APPLIED" else "UNAPPLIED"
                }
            }
        } }
        if (Looper.myLooper() == Looper.getMainLooper()) change() else {
            val done = CountDownLatch(1)
            Handler(Looper.getMainLooper()).post { try { change() } finally { done.countDown() } }
            if (!done.await(500L, TimeUnit.MILLISECONDS)) synchronized(nodePairTransitionLock) {
                if (nodePairTransition == "WAITING") nodePairTransition = "UNAPPLIED"
            }
        }
    }
    @Volatile var textChangeCount = 0
        private set
    init {
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int,
                after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int,
                count: Int) { textChangeCount++ }
            override fun afterTextChanged(s: Editable?) = Unit
        })
    }
    private var tapArmed = false
    private var tapDowns = 0
    private var tapUps = 0
    private var tapCancels = 0
    private var tapDownHandled = false
    private var tapUpHandled = false
    private var tapDownInside = false
    private var tapUpInside = false
    private var tapDownUptime = -1L
    private var tapUpUptime = -1L
    private var tapUpCompletionUptime = -1L
    private var tapTouchSource = true
    private var tapFinger = true

    fun armTapTrace(): Boolean {
        val owner = context as? SmokeEditorActivity
        if (tapArmed || owner == null || SmokeEditorActivity.current.get() !== owner ||
            owner.relativeReadEditor() !== this || !isAttachedToWindow || !isShown ||
            !isFocused || !owner.window.decorView.hasWindowFocus() || text.isNotEmpty() ||
            selectionStart != 0 || selectionEnd != 0) return false
        tapArmed = true
        return true
    }

    fun tapTrace(): SmokeEditorActivity.RelativeTapTrace? = if (!tapArmed) null else
        SmokeEditorActivity.RelativeTapTrace(tapDowns, tapUps, tapCancels,
            tapDownHandled, tapUpHandled, tapDownInside, tapUpInside,
            tapDownUptime, tapUpUptime, tapUpCompletionUptime, tapTouchSource, tapFinger)

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val track = tapArmed && event.actionMasked in setOf(
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL)
        val inside = event.pointerCount == 1 && event.x >= 0f && event.x < width &&
            event.y >= 0f && event.y < height
        val receipt = if (track) SystemClock.uptimeMillis() else -1L
        val handled = super.dispatchTouchEvent(event)
        val completion = if (track) SystemClock.uptimeMillis() else -1L
        if (track) {
            tapTouchSource = tapTouchSource && event.isFromSource(InputDevice.SOURCE_TOUCHSCREEN)
            tapFinger = tapFinger && event.pointerCount == 1 &&
                event.getToolType(0) == MotionEvent.TOOL_TYPE_FINGER
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    tapDowns++
                    tapDownHandled = handled
                    tapDownInside = inside
                    tapDownUptime = receipt
                }
                MotionEvent.ACTION_UP -> {
                    tapUps++
                    tapUpHandled = handled
                    tapUpInside = inside
                    tapUpUptime = receipt
                    tapUpCompletionUptime = completion
                }
                MotionEvent.ACTION_CANCEL -> tapCancels++
            }
        }
        return handled
    }
    private class BatchCounters {
        var begins = 0
        var beginReturnedTrue = 0
        var ends = 0
        var endReturnedTrue = 0
        var callDepth = 0
        var lastBegin = "NONE"
        var lastEnd = "NONE"
    }
    private val diagnosticLock = Any()
    private var connectionCreates = 0
    private var selectionCallbacks = 0
    private var selectionCategory = "NONE"
    private var totalBegins = 0
    private var totalEnds = 0
    private var latestBatch: BatchCounters? = null
    fun diagnostic(): SmokeEditorActivity.RelativeInsertDiagnostic = synchronized(diagnosticLock) {
        val batch = latestBatch
        SmokeEditorActivity.RelativeInsertDiagnostic(connectionCreates, selectionCallbacks,
            selectionCategory, totalBegins, totalEnds, batch?.begins ?: 0,
            batch?.beginReturnedTrue ?: 0, batch?.ends ?: 0, batch?.endReturnedTrue ?: 0,
            batch?.callDepth ?: 0, batch?.lastBegin ?: "NONE", batch?.lastEnd ?: "NONE")
    }
    @Volatile var commitCallCount = 0
        private set
    @Volatile var appliedCommitCount = 0
        private set
    @Volatile private var classDriftApplied = false
    fun postcommitClassDriftState(): String = when {
        !postcommitClassDrift -> "DISABLED"
        classDriftApplied -> "APPLIED"
        else -> "WAITING"
    }

    private fun applyPostcommitClassDrift() {
        if (!postcommitClassDrift || classDriftApplied) return
        classDriftApplied = true
        // Keep this exact served EditText, input connection, focus and window. Only its
        // reported accessibility class changes after the real commit has applied.
        sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
    }
    private val mutationLock = Any()
    private var mutationState = "IDLE"
    private var suffixState = "IDLE"
    fun hiddenSuffixState(): String = synchronized(mutationLock) { suffixState }
    fun armHiddenSuffix(): Boolean = synchronized(mutationLock) {
        if (!observeCommits || !hiddenSelectedSuffix || acknowledgeWithoutChange ||
            suffixState != "IDLE" || !isAttachedToWindow || !isFocused || text.isNotEmpty() ||
            selectionStart != 0 || selectionEnd != 0) false else {
            suffixState = "ARMED"
            true
        }
    }

    private fun appendHiddenSelectedSuffix() {
        synchronized(mutationLock) {
            if (suffixState != "ARMED") return
            suffixState = "UNAPPLIED"
            val owner = context as? SmokeEditorActivity
            if (Looper.myLooper() != Looper.getMainLooper() || owner == null ||
                SmokeEditorActivity.current.get() !== owner || owner.relativeReadEditor() !== this ||
                !isAttachedToWindow || !isFocused || text.isEmpty() ||
                selectionStart != text.length || selectionEnd != text.length) return
            val suffixStart = text.length
            // The ordinary fixture edit and selected range precede the outer batch end.
            text.append("X")
            setSelection(suffixStart, suffixStart + 1)
            suffixState = "APPLIED"
        }
    }
    fun firstReadMutationState(): String = synchronized(mutationLock) { mutationState }
    fun armFirstReadMutation(): Boolean = synchronized(mutationLock) {
        if (!observeCommits || acknowledgeWithoutChange || mutationState != "IDLE" ||
            !isAttachedToWindow || !isFocused || text.isNotEmpty() || selectionStart != 0 ||
            selectionEnd != 0) false else {
            mutationState = "ARMED"
            true
        }
    }

    private fun applyFirstReadMutation(): Boolean {
        val onMain = { synchronized(mutationLock) {
            if (mutationState == "PENDING") {
                val owner = context as? SmokeEditorActivity
                if (owner == null || SmokeEditorActivity.current.get() !== owner ||
                    owner.relativeReadEditor() !== this || !isAttachedToWindow || !isFocused ||
                    text.isNotEmpty() || selectionStart != 0 || selectionEnd != 0) {
                    mutationState = "UNAPPLIED"
                } else {
                    // Ordinary fixture Editable change emits a real accessibility text event.
                    text.replace(0, 0, "X")
                    mutationState = "APPLIED"
                }
            }
        } }
        if (Looper.myLooper() == Looper.getMainLooper()) onMain() else {
            val done = CountDownLatch(1)
            Handler(Looper.getMainLooper()).post { try { onMain() } finally { done.countDown() } }
            if (!done.await(500L, TimeUnit.MILLISECONDS)) synchronized(mutationLock) {
                if (mutationState == "PENDING") mutationState = "TIMED_OUT"
            }
        }
        return synchronized(mutationLock) { mutationState == "APPLIED" }
    }
    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        // Model the measured Karrot node flags while the actual view stays input focused.
        info.isFocused = false
        info.isEditable = false
        info.inputType = InputType.TYPE_NULL
        info.setTextSelection(-1, -1)
        info.viewIdResourceName = null
        if (classDriftApplied) info.className = "android.widget.TextView"
    }

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        if (holdPostreadSelection()) {
            postreadHeldSelectionCallbacks++
            postreadHeldSelectionStart = selStart
            postreadHeldSelectionEnd = selEnd
            return
        }
        super.onSelectionChanged(selStart, selEnd)
        if (!observeCommits) return
        synchronized(diagnosticLock) {
            selectionCallbacks++
            selectionCategory = when {
                selStart < 0 || selEnd < 0 -> "INVALID"
                selStart != selEnd -> "SELECTED"
                selStart == 0 -> "ORIGIN"
                else -> "NONZERO"
            }
        }
    }

    override fun sendAccessibilityEvent(eventType: Int) {
        if (eventType == android.view.accessibility.AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED &&
            holdPostreadSelection()) {
            postreadHeldSelectionEvents++
            return
        }
        super.sendAccessibilityEvent(eventType)
    }

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        val delegate = super.onCreateInputConnection(outAttrs) ?: return null
        if (focusedEmpty != null && !nodePairAlternate && commitCallCount == 0) {
            // Observe the real connection independently of the virtual accessibility metadata.
            focusedEmptyOrigin = outAttrs.initialSelStart == 0 && outAttrs.initialSelEnd == 0 &&
                (outAttrs.inputType and InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT &&
                (outAttrs.inputType and InputType.TYPE_MASK_VARIATION) == InputType.TYPE_TEXT_VARIATION_NORMAL
        }
        val batch = BatchCounters()
        var connectionId = 0
        if (observeCommits) synchronized(diagnosticLock) {
            connectionCreates++
            connectionId = connectionCreates
            currentConnectionId = connectionId
            latestBatch = batch
        }
        return object : InputConnectionWrapper(delegate, true) {
            override fun closeConnection() {
                delegate.closeConnection()
                if (observeCommits) synchronized(diagnosticLock) {
                    connectionCloses++
                    if (currentConnectionId == connectionId) currentConnectionId = 0
                }
            }
            override fun beginBatchEdit(): Boolean {
                val accepted = delegate.beginBatchEdit()
                if (observeCommits) synchronized(diagnosticLock) {
                    totalBegins++
                    batch.begins++
                    batch.callDepth++
                    if (accepted) batch.beginReturnedTrue++
                    batch.lastBegin = if (accepted) "YES" else "NO"
                }
                return accepted
            }

            override fun endBatchEdit(): Boolean {
                val accepted = delegate.endBatchEdit()
                if (observeCommits) synchronized(diagnosticLock) {
                    totalEnds++
                    batch.ends++
                    if (batch.callDepth > 0) batch.callDepth--
                    if (accepted) batch.endReturnedTrue++
                    batch.lastEnd = if (accepted) "YES" else "NO"
                }
                return accepted
            }

            // An unsupported selected-text read is possible even with a real selected range.
            override fun getSelectedText(flags: Int): CharSequence? = null

            override fun getSurroundingText(beforeLength: Int, afterLength: Int,
                flags: Int): SurroundingText? {
                // Mirror InputConnection's default fallback. InputConnectionWrapper delegates
                // this method, so overriding getSelectedText alone would not exercise it.
                val before = getTextBeforeCursor(beforeLength, flags) ?: return null
                val after = getTextAfterCursor(afterLength, flags) ?: return null
                val selected = getSelectedText(flags) ?: ""
                // The paired tests request the whole empty field and then the whole fixed
                // result. Only those styled reads simulate the requested absolute origin.
                val offset = if (focusedEmpty != null && afterLength == 1 &&
                    (beforeLength == 1 || beforeLength == postreadExpectedText.length + 1) &&
                    flags and InputConnection.GET_TEXT_WITH_STYLES != 0 &&
                    before.length == this@RelativeReadEditor.selectionStart) focusedEmpty.offset else -1
                val sample = SurroundingText(TextUtils.concat(before, selected, after), before.length,
                    before.length + selected.length, offset)
                if (!observePrecommitStyledRead(sample, beforeLength, afterLength, flags))
                    return null
                if (!observePostread(sample, beforeLength, afterLength, flags, connectionId))
                    return null
                if (postreadArmed && !nodePairAlternate && postreadStyledReads == 1 &&
                    beforeLength == postreadExpectedText.length + 1 &&
                    afterLength == 1 && flags and InputConnection.GET_TEXT_WITH_STYLES != 0) {
                    postreadSampleReturnedToWriter = true
                    postreadReturnedAtMs = SystemClock.elapsedRealtime()
                    if (postreadState == "EXACT_SAMPLED") postreadState = "EXACT_RETURNED"
                }
                if (precommitArmed && !nodePairAlternate && precommitTriggerRead == 2 &&
                    beforeLength == 1 && afterLength == 1 &&
                    flags and InputConnection.GET_TEXT_WITH_STYLES != 0)
                    precommitSampleReturnedToWriter = true
                val armed = synchronized(mutationLock) {
                    if (mutationState == "ARMED" && sample.text.isEmpty() &&
                        sample.selectionStart == 0 && sample.selectionEnd == 0) {
                        mutationState = "PENDING"
                        true
                    } else false
                }
                if (armed && !applyFirstReadMutation()) return null
                return sample
            }

            override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
                if (!observeCommits) return delegate.commitText(text, newCursorPosition)
                commitCallCount++
                lastCommitConnectionId = connectionId
                if (acknowledgeWithoutChange) return true
                val applied = delegate.commitText(text, newCursorPosition)
                if (applied) {
                    appliedCommitCount++
                    applyPostcommitClassDrift()
                    applyNodePairTransition()
                    appendHiddenSelectedSuffix()
                }
                return applied
            }

            override fun commitText(text: CharSequence, newCursorPosition: Int,
                textAttribute: TextAttribute?): Boolean {
                if (!observeCommits) return delegate.commitText(text, newCursorPosition,
                    textAttribute)
                commitCallCount++
                lastCommitConnectionId = connectionId
                if (acknowledgeWithoutChange) return true
                val applied = delegate.commitText(text, newCursorPosition, textAttribute)
                if (applied) {
                    appliedCommitCount++
                    applyPostcommitClassDrift()
                    applyNodePairTransition()
                    appendHiddenSelectedSuffix()
                }
                return applied
            }
        }
    }
}

/** Real InputConnection wrapper; reports the sample before an owned editor mutation. */
private class ManualRecheckEditor(context: Context,
    private val onStyledRead: (SurroundingText?) -> Unit) : EditText(context) {
    @Volatile var commitCalls = 0
        private set
    fun resetCommitCalls() { commitCalls = 0 }

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        val delegate = super.onCreateInputConnection(outAttrs) ?: return null
        return object : InputConnectionWrapper(delegate, true) {
            override fun getSurroundingText(beforeLength: Int, afterLength: Int,
                flags: Int): SurroundingText? {
                val sample = delegate.getSurroundingText(beforeLength, afterLength, flags)
                if (beforeLength == 64 && afterLength == 64 &&
                    flags and InputConnection.GET_TEXT_WITH_STYLES != 0) onStyledRead(sample)
                return sample
            }

            override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
                commitCalls++
                return delegate.commitText(text, newCursorPosition)
            }

            override fun commitText(text: CharSequence, newCursorPosition: Int,
                textAttribute: TextAttribute?): Boolean {
                commitCalls++
                return delegate.commitText(text, newCursorPosition, textAttribute)
            }
        }
    }
}

/** Test-only editor: acknowledges a commit without changing its visible text. */
private class UncertainCommitEditor(context: Context) : EditText(context) {
    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        val delegate = super.onCreateInputConnection(outAttrs) ?: return null
        return object : InputConnectionWrapper(delegate, true) {
            override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean = true
            override fun commitText(text: CharSequence, newCursorPosition: Int,
                textAttribute: TextAttribute?): Boolean = true
        }
    }
}

/** One ordinary commit, followed by a transferable composing span on its inserted range. */
private class ComposedCommitEditor(context: Context, private val mismatch: Boolean) : EditText(context) {
    @Volatile var delegatedCommitCount = 0
        private set

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        val delegate = super.onCreateInputConnection(outAttrs) ?: return null
        return object : InputConnectionWrapper(delegate, true) {
            private var inCommit = false

            private fun commitOnce(requested: CharSequence?, cursor: Int,
                attribute: TextAttribute?, attributed: Boolean): Boolean {
                if (inCommit) return false
                inCommit = true
                try {
                    val inserted = if (mismatch) SmokeEditorActivity.COMPOSED_WRONG_RESULT else requested
                    val applied = if (attributed)
                        delegate.commitText(inserted ?: "", cursor, attribute)
                    else delegate.commitText(inserted, cursor)
                    if (!applied) return false
                    delegatedCommitCount++
                    val editable = this@ComposedCommitEditor.text
                    val end = this@ComposedCommitEditor.selectionStart
                    val start = end - (inserted?.length ?: 0)
                    if (start >= 0 && end <= editable.length && end > start &&
                        editable.subSequence(start, end).toString() == inserted.toString()) {
                        editable.setSpan(UnderlineSpan(), start, end,
                            Spanned.SPAN_COMPOSING or Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    return true
                } finally {
                    inCommit = false
                }
            }

            override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean =
                commitOnce(text, newCursorPosition, null, false)

            override fun commitText(text: CharSequence, newCursorPosition: Int,
                textAttribute: TextAttribute?): Boolean =
                commitOnce(text, newCursorPosition, textAttribute, true)
        }
    }
}
