package com.koscribe.smoke

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Instrumentation
import android.app.UiAutomation
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.graphics.Rect
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Display
import android.view.InputDevice
import android.view.MotionEvent
import android.view.WindowInsets
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Owned relative-insert cases plus one separately armed, strictly read-only replay. */
@RunWith(AndroidJUnit4::class)
class RelativeEmptyInsertSmokeTest {
    private val product = "com.koscribe.prototype"
    private val fixturePackage = "com.koscribe.smoke"
    private val swiftKey = "com.touchtype.swiftkey/com.touchtype.KeyboardService"
    private val service = "dumpsys activity service $product/.KoScribeService"
    private val english = SmokeEditorActivity.NODE_PAIR_FIXED_ENGLISH_PHRASE
    private val prepared = "안녕하세요. 10분 후에 도착할게요."
    private val saved = "수정했어요🙂 지금 출발해요."
    private var enReviewedCase = false
    private var focusedEmpty: FocusedEmptyVariant? = null
    private val expectedOffset get() = focusedEmpty?.offset ?: -1
    private val resultText: String get() = if (enReviewedCase) english else saved
    private val expectedReviewedMode: String get() = if (enReviewedCase) "EN_FIXTURE" else "FIXTURE"
    private val sourceText = "Synthetic source stays unchanged."
    private val flags = setOf("relativeInsertFreshReady", "relativeInsertClearedReady",
        "relativeInsertSelectedReady", "relativeInsertChangedReadReady",
        "relativeInsertUncertainReady", "relativeInsertHiddenSuffixReady",
        "relativeInsertPostcommitMetadataReady",
        "relativeInsertNodeDriftReady", "relativeInsertLookalikeReady",
        "relativeInsertPrecommitStableReady", "relativeInsertPrecommitSwitchReady",
        "reviewedStableReady", "reviewedNodeDriftReady", "reviewedPrecommitSwitchReady",
        "reviewedPostreadStableReady", "reviewedPostreadSwitchReady",
        "enReviewedStableReady", "enReviewedPrecommitSwitchReady",
        "enReviewedPostreadSwitchReady",
        "relativeEmptyReplayReady", "relativeEmptyCompareReady", "relativeEmptyTapReady")
    private lateinit var instrumentation: Instrumentation
    private var sessionStarted = false
    private var fixtureLaunched = false
    private var firstInsertFixture: Fixture? = null
    private var firstInsertBaseline: SmokeEditorActivity.RelativeInsertDiagnostic? = null
    private var firstInsertRelative: Relative? = null
    private var replayLaunched = false
    private val replayObservations = ArrayList<Pair<String, Replay>>()

    private data class Product(val phase: String, val experimentPhase: String,
        val confirmation: String, val proofs: Int,
        val captures: Int, val commits: Int, val cleanup: Boolean, val focusQueries: Int)
    private data class Relative(val fields: Map<String, String>) {
        fun word(key: String): String = fields[key] ?: "MISSING"
        fun number(key: String): Int = fields[key]?.toIntOrNull()?.takeIf { it in 0..100_000 }
            ?: throw AssertionError("BAD_RELATIVE_NUMBER_$key")
    }
    private data class Replay(val fields: Map<String, String>, val rows: List<Map<String, String>>,
        val observations: List<Map<String, String>>, val tap: Map<String, String>,
        val tapCallbacks: List<Map<String, String>>) {
        fun word(key: String): String = fields[key] ?: throw AssertionError("REPLAY_MISSING_$key")
        fun number(key: String): Int = word(key).toIntOrNull()?.takeIf { it in 0..100_000 }
            ?: throw AssertionError("REPLAY_BAD_NUMBER_$key")
        fun lastSeq(): Int = rows.lastOrNull()?.get("SEQ")?.toIntOrNull()
            ?: throw AssertionError("REPLAY_LAST_SEQUENCE_MISSING")
        fun tapWord(key: String): String = tap[key] ?: "MISSING"
    }
    private data class Fixture(val activity: SmokeEditorActivity, val source: EditText,
        val target: EditText)
    private data class MaskedAccessibilityMetadata(val node: AccessibilityNodeInfo,
        val root: AccessibilityNodeInfo, val windowId: Int, val packageName: String?,
        val nodeClass: String?, val viewId: String?, val uniqueId: String?)
    private data class FixtureState(val text: String, val start: Int, val end: Int = start)
    private data class EditWindow(val start: Long, val end: Long)
    private data class ClearReplay(val fixture: Fixture, val oracle: ReplayOracle?,
        val clear: EditWindow?, val callbackSequence: Int, val final: Replay)

    private class TextMutationCounter : TextWatcher {
        var count = 0
            private set

        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            this.count++
        }
        override fun afterTextChanged(s: Editable?) = Unit
    }

    /** All checks run on the owned editor's main thread. Only categories and time bounds leave it. */
    private class ReplayOracle(private val fixture: Fixture) {
        private val sourceMutations = TextMutationCounter()
        private val targetMutations = TextMutationCounter()
        private var expectedMutations = 0

        init {
            fixture.source.addTextChangedListener(sourceMutations)
            fixture.target.addTextChangedListener(targetMutations)
        }

        fun verify(state: FixtureState): Long {
            assertTrue("COMPARE_OWN_FIXTURE_OR_STATE_CHANGED", stable(state))
            return SystemClock.uptimeMillis()
        }

        fun stable(state: FixtureState): Boolean =
            SmokeEditorActivity.current.get() === fixture.activity &&
                fixture.activity.relativeReadEditor() === fixture.target &&
                fixture.target.isAttachedToWindow && fixture.target.isFocused &&
                fixture.activity.window.decorView.hasWindowFocus() &&
                fixture.target.text.toString() == state.text &&
                fixture.target.selectionStart == state.start &&
                fixture.target.selectionEnd == state.end && sourceMutations.count == 0 &&
                targetMutations.count == expectedMutations

        fun move(before: FixtureState, after: FixtureState, expectedTextEdits: Int,
            action: () -> Unit): EditWindow {
            val start = verify(before)
            action()
            expectedMutations += expectedTextEdits
            return EditWindow(start, verify(after))
        }
    }

    private val emptyTarget = FixtureState("", 0)
    private val typedTarget = FixtureState("ABCD", 4)
    private val selectedTarget = FixtureState("ABCD", 0, 4)
    private val editedAtZero = FixtureState("X", 0)
    private data class TerminalResultUi(val previewPresent: Boolean, val previewVisible: Boolean,
        val previewTextKind: String, val previewEqual: Boolean,
        val cancelPresent: Boolean, val cancelUsable: Boolean, val insertPresent: Boolean,
        val insertEnabled: Boolean, val insertUsable: Boolean,
        val editPresent: Boolean, val editEnabled: Boolean, val editUsable: Boolean,
        val copyPresent: Boolean, val copyUsable: Boolean, val windowMatch: Boolean,
        val warningExact: Boolean) {
        val retained: Boolean get() = previewPresent && previewEqual && cancelPresent &&
            cancelUsable && !insertPresent && !editPresent && windowMatch
        val retainedAfterRefusal: Boolean get() = previewPresent && previewVisible && previewEqual &&
            cancelPresent && cancelUsable && windowMatch
        fun flags(): String {
            fun bit(value: Boolean): Int = if (value) 1 else 0
            return "PREVIEW_${bit(previewPresent)}_VISIBLE_${bit(previewVisible)}" +
                "_TEXT_${previewTextKind}_EQUAL_${bit(previewEqual)}" +
                "_CANCEL_${bit(cancelPresent)}_USABLE_${bit(cancelUsable)}" +
                "_INSERT_${bit(insertPresent)}_ENABLED_${bit(insertEnabled)}" +
                "_USABLE_${bit(insertUsable)}" +
                "_EDIT_${bit(editPresent)}_ENABLED_${bit(editEnabled)}" +
                "_USABLE_${bit(editUsable)}" +
                "_COPY_${bit(copyPresent)}_USABLE_${bit(copyUsable)}" +
                "_WINDOW_MATCH_${bit(windowMatch)}_WARNING_EXACT_${bit(warningExact)}"
        }
    }

    @Before fun requireExactOwnedArm() {
        instrumentation = InstrumentationRegistry.getInstrumentation()
        val args = InstrumentationRegistry.getArguments()
        assumeTrue("RELATIVE_INSERT_REQUIRES_ONE_CASE", flags.count {
            args.getString(it) == "true"
        } == 1 && args.keySet().none {
            it.endsWith("Ready") && it !in flags && args.getString(it) == "true"
        })
        args.getString("focusedEmpty")?.let { requested ->
            assertTrue("FOCUSED_EMPTY_REQUIRES_KOREAN_REVIEWED_PAIR",
                listOf("reviewedStableReady", "reviewedPrecommitSwitchReady",
                    "reviewedPostreadStableReady", "reviewedPostreadSwitchReady")
                    .any { args.getString(it) == "true" })
            focusedEmpty = FocusedEmptyVariant.entries.singleOrNull { it.name == requested }
                ?: throw AssertionError("UNKNOWN_FOCUSED_EMPTY_VARIANT")
        }
        enReviewedCase = listOf("enReviewedStableReady", "enReviewedPrecommitSwitchReady",
            "enReviewedPostreadSwitchReady").any { args.getString(it) == "true" }
        if (args.getString("relativeInsertPostcommitMetadataReady") == "true")
            assertTrue("POSTCOMMIT_METADATA_REQUIRES_SOLE_METHOD",
                args.getString("class") ==
                    "com.koscribe.smoke.RelativeEmptyInsertSmokeTest#" +
                    "appliedCommitWithPostcommitClassDriftStaysTerminal")
        for ((flag, method) in listOf(
            "relativeInsertNodeDriftReady" to "sameServedEditorChangesFocusedNodeAfterOneInsert",
            "relativeInsertLookalikeReady" to "lookalikeFieldTakesFocusAfterOneInsert",
            "relativeInsertPrecommitStableReady" to
                "unchangedMaskedEmptyEditorInsertsOnce",
            "relativeInsertPrecommitSwitchReady" to
                "secondPrecommitReadReturnsStaleAAfterLookalikeFocusSwitch",
            "reviewedStableReady" to "reviewedStableEditedResultInsertsOnce",
            "reviewedNodeDriftReady" to "reviewedNodeReplacementAfterOneWriteStaysUncertain",
            "reviewedPrecommitSwitchReady" to
                "reviewedLookalikeSwitchBeforeCommitWritesNothing",
            "reviewedPostreadStableReady" to
                "reviewedExactPostreadConfirmsBeforeNodeRotation",
            "reviewedPostreadSwitchReady" to
                "reviewedLookalikeSwitchDuringExactPostreadStaysUncertain",
            "enReviewedStableReady" to "enReviewedStableEnglishInsertsOnce",
            "enReviewedPrecommitSwitchReady" to
                "enReviewedLookalikeSwitchBeforeCommitWritesNothing",
            "enReviewedPostreadSwitchReady" to
                "enReviewedLookalikeSwitchDuringExactPostreadStaysUncertain")) {
            if (args.getString(flag) == "true")
                assertTrue("NODE_PAIR_REQUIRES_SOLE_METHOD_$flag",
                    args.getString("class") ==
                        "com.koscribe.smoke.RelativeEmptyInsertSmokeTest#$method")
        }
        assertTrue("WRONG_FIXTURE_PACKAGE", instrumentation.context.packageName == fixturePackage)
        val compare = args.getString("relativeEmptyCompareReady") == "true" ||
            args.getString("relativeEmptyTapReady") == "true"
        if (compare || args.getString("relativeEmptyReplayReady") == "true") {
            val start = replay()
            assertTrue("WRONG_REPLAY_ARM", start.word("ARM") == "ON")
            if (compare) assertTrue("WRONG_COMPARE_MODE", start.word("COMPARE_MODE") == "ON")
            else assertTrue("COMPARE_MODE_ACTIVE_IN_NATURAL_REPLAY",
                start.fields["COMPARE_MODE"] != "ON")
            assertReplayNoProductEffects(start)
            assertTrue("SWIFTKEY_NOT_SELECTED", selectedSwiftKey())
            val ui = automation()
            val info = ui.serviceInfo
            info.flags = info.flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
            ui.serviceInfo = info
            return
        }
        val lines = diagnostics()
        assertTrue("WRONG_FOCUSED_EMPTY_FIXTURE",
            ("Focused empty fixture: true" in lines) == (focusedEmpty != null))
        val reviewedCase = listOf("reviewedStableReady", "reviewedNodeDriftReady",
            "reviewedPrecommitSwitchReady", "reviewedPostreadStableReady",
            "reviewedPostreadSwitchReady", "enReviewedStableReady",
            "enReviewedPrecommitSwitchReady", "enReviewedPostreadSwitchReady")
            .any { args.getString(it) == "true" }
        assertTrue("WRONG_RELATIVE_INSERT_ARM", field(lines, "Experiment arm") == "REVIEW" &&
            field(lines, "Relative empty insertion") ==
                (if (reviewedCase) "false" else "true"))
        if (reviewedCase) {
            val reviewedStatus = reviewed()
            assertTrue("WRONG_REVIEWED_INSERT_SCOPE",
                reviewedStatus.word("MODE") == expectedReviewedMode &&
                    reviewedStatus.word("SCOPE") == "SIGNED_FIXTURE")
        }
        assertTrue("OTHER_EXPERIMENT_ENABLED", listOf("Visual test enabled",
            "Auto insert enabled",
            "Stable overlay auto enabled", "Speech input enabled", "Translation input enabled",
            "Karrot service probe enabled", "Karrot empty connection probe enabled",
            "Karrot no-read probe enabled").all { field(lines, it) == "false" } &&
            field(lines, "Review surface probe").startsWith("arm=OFF state=IDLE "))
        assertTrue("SWIFTKEY_NOT_SELECTED", selectedSwiftKey())
        assertTrue("MIC_PERMISSION_REQUIRED", instrumentation.context.packageManager.checkPermission(
            Manifest.permission.RECORD_AUDIO, product) == PackageManager.PERMISSION_GRANTED)
        val ui = automation()
        val info = ui.serviceInfo
        info.flags = info.flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
            AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
        ui.serviceInfo = info
        assertTrue("UNCLEAN_INITIAL_SESSION", ownSessionClean())
        assertTrue("RELATIVE_STATUS_SCOPE_CHANGED", relative().let {
            it.word("SCOPE") == (if (reviewedCase) "SIGNED_FIXTURE_REVIEWED" else
                "SIGNED_FIXTURE_ONLY") && it.word("STATE") in setOf(
                "IDLE", "REFUSED", "CONFIRMED", "UNCERTAIN")
        })
    }

    @After fun cancelOnlyOwnSessionAndFixture() {
        if (!::instrumentation.isInitialized) return
        if (sessionStarted) {
            val end = SystemClock.elapsedRealtime() + 2_500L
            var clicked = false
            while (SystemClock.elapsedRealtime() < end && !clicked) {
                val discard = ownId("ready_result_discard")?.takeIf { usable(it) }
                if (discard != null) {
                    discard.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    SystemClock.sleep(100)
                    continue
                }
                val cancel = listOf("review_cancel", "ready_cancel").firstNotNullOfOrNull {
                    ownId(it)?.takeIf(::usable)
                } ?: ownButton("Cancel")
                if (cancel != null) {
                    cancel.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    clicked = true // An ambiguous return must never dispatch a second Cancel.
                } else if (ownSessionClean()) break
                else SystemClock.sleep(100)
            }
            if (!ownSessionClean()) assertTrue("OWN_CANCEL_UNAVAILABLE", clicked)
            await("OWN_SESSION_NOT_CLEAN", 3_000) { true.takeIf {
                ownSessionClean()
            } }
            sessionStarted = false
        }
        if (fixtureLaunched) instrumentation.runOnMainSync {
            SmokeEditorActivity.current.get()?.takeIf {
                it.intent.getBooleanExtra(SmokeEditorActivity.EXTRA_RELATIVE_INSERT_FIXTURE, false)
            }?.finish()
        }
        if (replayLaunched) assertReplayNoProductEffects(replay())
    }

    @Test fun freshUntouchedEmptyAfterEditedKoreanInsertsOnce() {
        only("relativeInsertFreshReady")
        val fixture = launchFixture(false, freshlyConstructed = true)
        assertTrue("FRESH_TARGET_CHANGED_DURING_SETUP",
            fixture.activity.relativeInsertTargetTextChanges() == 0 &&
                fixture.activity.relativeInsertPostcommitClassDriftState() == "DISABLED")
        val before = productState()
        prepareEditedResult(before)
        assertTrue("FRESH_TARGET_CHANGED_BEFORE_FOCUS",
            fixture.activity.relativeInsertTargetTextChanges() == 0)
        chooseMaskedTarget(fixture)
        val prior = relative()
        assertTrue("FRESH_INITIAL_SELECTION_NOT_PRESENT", prior.word("CURRENT_SOURCE") ==
            "INITIAL_ONLY" && prior.word("CURRENT_SHAPE") == "COLLAPSED" &&
            prior.word("CURRENT_POSITION") == "ORIGIN" && prior.word("UPDATES") == "0" &&
            prior.word("UNRESOLVED") == "NO")
        assertNoWrites(before, fixture)
        assertTrue("FRESH_TARGET_CHANGED_BEFORE_INSERT",
            fixture.activity.relativeInsertTargetTextChanges() == 0)
        instrumentation.runOnMainSync {
            firstInsertFixture = fixture
            firstInsertBaseline = fixture.activity.relativeInsertDiagnostic()
        }
        firstInsertRelative = prior
        val insert = await("OWN_CONTROL_NOT_READY_ready_insert") {
            ownId("ready_insert")?.takeIf(::usable)
        }
        instrumentation.runOnMainSync {
            assertTrue("FRESH_TARGET_CHANGED_WHILE_WAITING_FOR_INSERT_CONTROL",
                SmokeEditorActivity.current.get() === fixture.activity &&
                    fixture.activity.relativeReadEditor() === fixture.target &&
                    fixture.target.isAttachedToWindow && fixture.target.isFocused &&
                    fixture.activity.window.decorView.hasWindowFocus() &&
                    fixture.target.text.isEmpty() && fixture.target.selectionStart == 0 &&
                    fixture.target.selectionEnd == 0 &&
                    fixture.activity.relativeInsertTargetTextChanges() == 0 &&
                    fixture.activity.relativeInsertCommitCounts() == (0 to 0) &&
                    fixture.source.text.toString() == sourceText)
        }
        freshStage("BEFORE_ONE_INSERT", fixture, before, prior)
        // One deliberate tap. A false or ambiguous return is terminal for this run.
        val clicked = runCatching {
            insert.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }.getOrNull()
        freshStage(if (clicked == null) "ACTION_RETURN_UNKNOWN" else
            "ACTION_RETURNED_${bit(clicked)}", fixture)
        val localApplied = waitForFreshLocalWrite(fixture)
        freshStage(if (localApplied) "EXPECTED_LOCAL_WRITE_OBSERVED" else
            "LOCAL_EXPECTED_OUTCOME_NOT_OBSERVED", fixture)
        if (clicked != true) fail("FRESH_INSERT_CLICK_RETURN_AMBIGUOUS_NO_RETRY")
        if (!localApplied) fail("FRESH_EXPECTED_INSERTION_NOT_OBSERVED")
        awaitConfirmed(before, fixture, prior, "INITIAL_ONLY", allowFreshCallback = true)
        assertTrue("FRESH_CONTROL_CLASS_DRIFT_ENABLED",
            fixture.activity.relativeInsertPostcommitClassDriftState() == "DISABLED")
        val witnessed = relative()
        freshStage("PRODUCT_CONFIRMED", fixture, productState(), witnessed)
        val historicalSelectionEvent = witnessed.word("CONFIRMATION_SOURCE") == "SELECTION_EVENT" &&
            witnessed.word("EVENT_WITNESS") == "EXPECTED" &&
            witnessed.word("CURRENT_SOURCE") == "INITIAL_ONLY" &&
            witnessed.word("GENERATION") == prior.word("GENERATION") &&
            witnessed.word("UPDATES") == prior.word("UPDATES")
        freshStage("HISTORICAL_SELECTION_EVENT_${bit(historicalSelectionEvent)}", fixture)
        report("FRESH_INITIAL_CONFIRMED")
    }

    @Test fun callbackClearedEmptyInsertsOnce() {
        only("relativeInsertClearedReady")
        val fixture = launchFixture(false)
        val before = productState()
        prepareEditedResult(before)
        chooseMaskedTarget(fixture)
        val initial = relative()
        instrumentation.runOnMainSync {
            fixture.target.text.replace(0, fixture.target.text.length, "ABCD")
            fixture.target.setSelection(4)
        }
        val typed = await("TYPED_CURRENT_GEN_SELECTION_NOT_READY", 3_000) { relative().takeIf {
            it.word("CURRENT_SOURCE") == "CALLBACK_CURRENT_GEN" &&
                it.word("CURRENT_SHAPE") == "COLLAPSED" &&
                it.word("CURRENT_POSITION") == "NONZERO" &&
                it.word("GENERATION") == initial.word("GENERATION") &&
                it.number("UPDATES") > initial.number("UPDATES")
        } }
        instrumentation.runOnMainSync {
            fixture.target.setSelection(0, 4)
        }
        val selected = await("SELECTED_CURRENT_GEN_SELECTION_NOT_READY", 3_000) {
            relative().takeIf { it.word("CURRENT_SOURCE") == "CALLBACK_CURRENT_GEN" &&
                it.word("CURRENT_SHAPE") == "SELECTED" &&
                it.word("CURRENT_POSITION") == "RANGE" &&
                it.word("GENERATION") == initial.word("GENERATION") &&
                it.number("UPDATES") > typed.number("UPDATES") }
        }
        instrumentation.runOnMainSync {
            fixture.target.text.clear()
            fixture.target.setSelection(0)
        }
        await("CLEARED_CURRENT_GEN_SELECTION_NOT_READY", 3_000) { relative().takeIf {
            it.word("CURRENT_SOURCE") == "CALLBACK_CURRENT_GEN" &&
                it.word("CURRENT_SHAPE") == "COLLAPSED" &&
                it.word("CURRENT_POSITION") == "ORIGIN" &&
                it.word("CURRENT_COMPOSITION") == "NONE_REPORTED" &&
                it.word("UNRESOLVED") == "NO" &&
                it.word("GENERATION") == initial.word("GENERATION") &&
                it.number("UPDATES") > selected.number("UPDATES")
        } }
        assertTarget(fixture, "", 0, 0)
        assertNoWrites(before, fixture)
        clickOwnId("ready_insert")
        awaitConfirmed(before, fixture, initial, "CALLBACK_CURRENT_GEN")
        report("CLEARED_CALLBACK_CONFIRMED")
    }

    /**
     * Replays only the fixture's old ABCD -> selected range -> clear sequence. The actual
     * source-to-masked-target focus and selected/visible SwiftKey are preserved, but the
     * recording/review Activity handoff is deliberately absent. `Editable` edits are scripted
     * fixture actions, not SwiftKey keystrokes; no product Insert or result panel is opened.
     */
    @Test fun callbackClearedNoWriteReplay() {
        only("relativeEmptyReplayReady")
        val replay = collectClearedReplay(compare = false)
        replayTrace("DATA_COLLECTED_${clearReplayClassification(replay)}", replay.final,
            replay.callbackSequence)
    }

    @Test fun callbackClearedNoWriteComparison() {
        only("relativeEmptyCompareReady")
        val natural = collectClearedReplay(compare = true)
        val fixture = natural.fixture
        val oracle = checkNotNull(natural.oracle)
        val clear = checkNotNull(natural.clear)
        val clearReplay = natural.copy(final = settledComparison(natural))
        val clearVerified = verifyOracle(oracle, emptyTarget)
        val clearOutcome = reportComparePhase("CLEAR", clearReplay.final,
            clearReplay.callbackSequence, clear, clearVerified)

        val retained = checkNotNull(moveReplayFixture(oracle, emptyTarget, editedAtZero, 1) {
            fixture.target.text.replace(0, 0, editedAtZero.text)
            fixture.target.setSelection(0)
        })
        val afterRetained = sampleComparisonControl(clearReplay, oracle, editedAtZero)
        val retainedOutcome = reportComparePhase("RETAINED_EDIT", afterRetained,
            clearReplay.final.lastSeq(), retained, verifyOracle(oracle, editedAtZero))

        val reset = checkNotNull(moveReplayFixture(oracle, editedAtZero, emptyTarget, 1) {
            fixture.target.text.clear()
            fixture.target.setSelection(0)
        })
        val afterReset = sampleComparisonControl(clearReplay, oracle, emptyTarget)
        reportComparePhase("RESET", afterReset, afterRetained.lastSeq(), reset,
            verifyOracle(oracle, emptyTarget))

        // Two verified fixture mutations in one UI turn. The candidate may see only their net state.
        lateinit var add: EditWindow
        lateinit var undo: EditWindow
        instrumentation.runOnMainSync {
            add = oracle.move(emptyTarget, editedAtZero, 1) {
                fixture.target.text.replace(0, 0, editedAtZero.text)
                fixture.target.setSelection(0)
            }
            undo = oracle.move(editedAtZero, emptyTarget, 1) {
                fixture.target.text.clear()
                fixture.target.setSelection(0)
            }
        }
        val afterUndo = sampleComparisonControl(clearReplay, oracle, emptyTarget)
        reportComparePhase("TRANSIENT_EDIT_THEN_UNDO", afterUndo, afterReset.lastSeq(),
            EditWindow(add.start, undo.end), verifyOracle(oracle, emptyTarget),
            transientAddEnd = add.end, transientUndoStart = undo.start)
        val distinction = clearOutcome == "POST_CLEAR_TEXT_LATCH_REPORTED_EMPTY_AT_ZERO" &&
            retainedOutcome == "RETAINED_EDIT_REPORTED_NONEMPTY_AT_ZERO"
        val outcome = if (distinction) "READ_STATE_DISTINCTION_OBSERVED" else "INCONCLUSIVE_COMPARISON"
        instrumentation.sendStatus(2, Bundle().apply {
            putString("stream", "COMPARE_OUTCOME=$outcome\n")
        })
        replayTrace("COMPARE_${clearReplayClassification(clearReplay)}", afterUndo,
            clearReplay.callbackSequence)
        assertReplayNoEffects(fixture)
    }

    /** One real dispatched touch, only when the natural post-clear text event left Insert blocked. */
    @Test fun callbackClearedSingleTouchNoWriteReplay() {
        only("relativeEmptyTapReady")
        val clear = collectClearedReplay(compare = true)
        val fixture = clear.fixture
        val oracle = checkNotNull(clear.oracle)
        val baseline = clear.final
        val late = baseline.rows.lastOrNull { row ->
            (row["SEQ"]?.toIntOrNull() ?: -1) > clear.callbackSequence &&
                row["KIND"] == "TEXT_CHANGED" && row["GEN"] == baseline.word("GEN") &&
                row["DIRTY_BEFORE"] == "NO" && row["DIRTY_AFTER"] == "YES"
        }
        val lateSeq = late?.get("SEQ")?.toIntOrNull() ?: -1
        val lateObservation = baseline.observations.singleOrNull {
            it["EVENT_SEQ"] == lateSeq.toString()
        }
        val cleanBlocked = lateSeq > clear.callbackSequence &&
            baseline.rows.none { row -> (row["SEQ"]?.toIntOrNull() ?: -1) > lateSeq &&
                row["KIND"] in setOf("INPUT_UPDATE", "INPUT_START", "INPUT_START_OTHER",
                    "INPUT_FINISH", "TEXT_CHANGED", "SELECTION_MISMATCH") } &&
            lateObservation?.let { it["SOURCE"] == "MATCH" &&
                it["RESULT"] == "REPORTED_EMPTY_AT_ZERO" &&
                it["CACHED"] == "CALLBACK_ZERO_NO_COMPOSITION" } == true &&
            baseline.word("COMPARE_PENDING") == "NO" &&
            baseline.word("UNRESOLVED") == "YES" && baseline.word("ADMIT") == "NO" &&
            baseline.word("DIRTY_REASON") == "TEXT_CHANGED" &&
            baseline.word("CURRENT_SOURCE") == "CALLBACK_CURRENT_GEN" &&
            baseline.word("SHAPE") == "COLLAPSED" && baseline.word("POSITION") == "ZERO" &&
            baseline.word("COMPOSITION") == "NONE_REPORTED" &&
            baseline.word("COMPARE_STATE") == "ACTIVE" &&
            baseline.word("COMPARE_GEN") == baseline.word("GEN")
        if (!cleanBlocked) {
            tapOutcome("INCONCLUSIVE_NO_NATURAL_BLOCKED_LATCH", baseline)
            replayTrace("TAP_NO_NATURAL_LATCH", baseline, clear.callbackSequence)
            return
        }
        val point = fixtureTapPoint(fixture)
        if (point == null) {
            tapOutcome("INCONCLUSIVE_TARGET_NOT_HITTABLE", baseline)
            replayTrace("TAP_TARGET_NOT_HITTABLE", baseline, clear.callbackSequence)
            return
        }
        val request = shellRequest("--relative-empty-tap-arm", "RELATIVE_EMPTY_TAP_V1 ")
        if (request != "REQUEST=QUEUED") {
            tapOutcome("INCONCLUSIVE_ARM_$request", baseline)
            return
        }
        var armed = baseline
        val armDeadline = SystemClock.uptimeMillis() + 1_200L
        while (SystemClock.uptimeMillis() < armDeadline) {
            armed = replay()
            if (armed.tapWord("TAP_STATE") != "IDLE") break
            SystemClock.sleep(40)
        }
        if (armed.tapWord("TAP_STATE") != "ARMED" ||
            armed.tapWord("TAP_GEN") != baseline.word("GEN") ||
            armed.tapWord("TAP_CALLBACKS") != "0" ||
            armed.word("COMPARE_STATE") != "ACTIVE" ||
            (armed.tapWord("TAP_ARM_SEQ").toIntOrNull() ?: -1) < baseline.lastSeq() ||
            armed.tapWord("TAP_ARM_UPDATES") != baseline.word("UPDATES") ||
            armed.word("UNRESOLVED") != "YES" || armed.word("ADMIT") != "NO") {
            tapOutcome("INCONCLUSIVE_ARM_STATE_${armed.tapWord("TAP_STATE")}", armed)
            replayTrace("TAP_ARM_INCONCLUSIVE", armed, clear.callbackSequence)
            return
        }
        var fixtureArmed = false
        var stableBefore = false
        instrumentation.runOnMainSync {
            stableBefore = oracle.stable(emptyTarget) && fixtureTapPointLocal(fixture, point)
            if (stableBefore) fixtureArmed = fixture.activity.armRelativeTapTrace()
        }
        if (!stableBefore || !fixtureArmed) {
            tapOutcome("INCONCLUSIVE_FIXTURE_CHANGED_BEFORE_TOUCH", armed)
            return
        }

        tapMarker("TAP_ABOUT_TO_DISPATCH ARM_SEQ=${armed.tapWord("TAP_ARM_SEQ")} " +
            "GEN=${armed.word("GEN")} UPDATES=${armed.word("UPDATES")}")
        val ui = automation()
        val downAt = SystemClock.uptimeMillis()
        val down = fingerEvent(downAt, downAt, MotionEvent.ACTION_DOWN, point)
        val downAccepted = try { runCatching { ui.injectInputEvent(down, true) }
            .getOrDefault(false) } finally { down.recycle() }
        SystemClock.sleep(40)
        val upAt = SystemClock.uptimeMillis()
        val up = fingerEvent(downAt, upAt, MotionEvent.ACTION_UP, point)
        val upAccepted = try { runCatching { ui.injectInputEvent(up, true) }
            .getOrDefault(false) } finally { up.recycle() }
        val upReturnedAt = SystemClock.uptimeMillis()
        var touch: SmokeEditorActivity.RelativeTapTrace? = null
        var stableAfter = false
        instrumentation.runOnMainSync {
            touch = fixture.activity.relativeTapTrace()
            stableAfter = oracle.stable(emptyTarget)
        }
        val trace = touch
        tapMarker("TAP_DISPATCH_BOUNDARY DOWN_MS=$downAt UP_MS=$upAt " +
            "UP_RETURN_MS=$upReturnedAt DOWN_ACCEPTED=${yes(downAccepted)} " +
            "UP_ACCEPTED=${yes(upAccepted)} VIEW_DOWNS=${trace?.downs ?: -1} " +
            "VIEW_UPS=${trace?.ups ?: -1} VIEW_CANCELS=${trace?.cancels ?: -1} " +
            "VIEW_DOWN_MS=${trace?.downUptime ?: -1} VIEW_UP_MS=${trace?.upUptime ?: -1} " +
            "VIEW_UP_DONE_MS=${trace?.upCompletionUptime ?: -1} " +
            "DOWN_HANDLED=${yes(trace?.downHandled == true)} " +
            "UP_HANDLED=${yes(trace?.upHandled == true)} " +
            "HIT=${yes(trace?.downInside == true && trace?.upInside == true)} " +
            "TOUCH_SOURCE=${yes(trace?.touchSource == true)} " +
            "FINGER=${yes(trace?.finger == true)} " +
            "STABLE=${yes(stableAfter)}")
        val delivered = downAccepted && upAccepted && trace != null &&
            trace.downs == 1 && trace.ups == 1 && trace.cancels == 0 &&
            trace.downHandled && trace.upHandled && trace.downInside && trace.upInside &&
            trace.touchSource && trace.finger && trace.downUptime >= downAt &&
            trace.upUptime >= upAt && trace.upUptime <= trace.upCompletionUptime &&
            trace.upCompletionUptime <= upReturnedAt

        var observed = replay()
        val callbackDeadline = SystemClock.uptimeMillis() + 1_200L
        while (observed.tapWord("TAP_CALLBACKS") == "0" &&
            SystemClock.uptimeMillis() < callbackDeadline) {
            SystemClock.sleep(50)
            observed = replay()
        }
        val checkRequest = shellRequest("--relative-empty-tap-check",
            "RELATIVE_EMPTY_TAP_CHECK_V1 ")
        if (checkRequest == "REQUEST=QUEUED") {
            val checkDeadline = SystemClock.uptimeMillis() + 1_000L
            while (observed.tapWord("TAP_CHECK") == "UNOBSERVED" &&
                observed.tapWord("TAP_STATE") == "ARMED" &&
                SystemClock.uptimeMillis() < checkDeadline) {
                SystemClock.sleep(40)
                observed = replay()
            }
        }
        var finalStable = false
        var fixtureNoWrites = false
        instrumentation.runOnMainSync {
            finalStable = oracle.stable(emptyTarget)
            fixtureNoWrites = fixture.activity.relativeInsertCommitCounts() == (0 to 0) &&
                fixture.source.text.toString() == sourceText
        }
        val code = classifyTap(observed, armed, trace, delivered, stableAfter && finalStable,
            fixtureNoWrites, checkRequest)
        tapOutcome(code, observed)
        replayTrace("TAP_$code", observed, clear.callbackSequence)
        assertTrue("TAP_FIXTURE_WRITE_OR_SOURCE_CHANGED", fixtureNoWrites)
        assertReplayNoProductEffects(observed)
    }

    private fun fixtureTapPoint(fixture: Fixture): Pair<Float, Float>? {
        var visible: Rect? = null
        instrumentation.runOnMainSync {
            val target = fixture.target
            if (SmokeEditorActivity.current.get() === fixture.activity &&
                fixture.activity.relativeReadEditor() === target && target.isAttachedToWindow &&
                target.isShown && target.isFocused &&
                fixture.activity.window.decorView.hasWindowFocus())
                visible = fixtureVisibleScreenRect(target)
        }
        val hit = visible ?: return null
        val ime = automation().windows.singleOrNull {
            it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD &&
                it.displayId == Display.DEFAULT_DISPLAY
        } ?: return null
        val imeBounds = Rect().also { ime.getBoundsInScreen(it) }
        hit.bottom = minOf(hit.bottom, imeBounds.top - 2)
        if (hit.width() < 24 || hit.height() < 24) return null
        return (hit.centerX() + 0.5f) to (hit.centerY() + 0.5f)
    }

    private fun fixtureTapPointLocal(fixture: Fixture, point: Pair<Float, Float>): Boolean {
        val visible = fixtureVisibleScreenRect(fixture.target) ?: return false
        return fixture.activity.relativeReadEditor() === fixture.target &&
            visible.contains(point.first.toInt(), point.second.toInt())
    }

    private fun fixtureVisibleScreenRect(target: EditText): Rect? {
        val local = Rect()
        if (!target.getLocalVisibleRect(local)) return null
        val location = IntArray(2)
        target.getLocationOnScreen(location)
        local.offset(location[0], location[1])
        return local
    }

    private fun fingerEvent(downAt: Long, eventAt: Long, action: Int,
        point: Pair<Float, Float>): MotionEvent {
        val pointer = MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_FINGER
        }
        val coordinates = MotionEvent.PointerCoords().apply {
            x = point.first
            y = point.second
            pressure = 1f
            size = 1f
        }
        return MotionEvent.obtain(downAt, eventAt, action, 1, arrayOf(pointer),
            arrayOf(coordinates), 0, 0, 1f, 1f, 0, 0,
            InputDevice.SOURCE_TOUCHSCREEN, 0)
    }

    private fun shellRequest(command: String, prefix: String): String {
        val descriptor = automation().executeShellCommand("$service $command")
        val line = ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use {
            it.lineSequence().take(12).map(String::trim).singleOrNull { row ->
                row.startsWith(prefix)
            }
        }
        return line?.removePrefix(prefix) ?: "STATUS_MISSING"
    }

    private fun tapMarker(message: String) = instrumentation.sendStatus(2, Bundle().apply {
        putString("stream", "$message\n")
    })

    private fun tapOutcome(code: String, sample: Replay) = tapMarker(
        "TAP_OUTCOME=$code TAP_STATE=${sample.tapWord("TAP_STATE")}" +
            " TAP_CHECK=${sample.tapWord("TAP_CHECK")}" +
            " CALLBACKS=${sample.tapWord("TAP_CALLBACKS")}" +
            " GEN=${sample.word("GEN")} UPDATES=${sample.word("UPDATES")}" +
            " UNRESOLVED=${sample.word("UNRESOLVED")}" +
            " ADMIT=${sample.word("ADMIT")}")

    private fun yes(value: Boolean) = if (value) "YES" else "NO"

    private fun classifyTap(sample: Replay, armed: Replay,
        trace: SmokeEditorActivity.RelativeTapTrace?, delivered: Boolean, fixtureStable: Boolean,
        fixtureNoWrites: Boolean, checkRequest: String): String {
        if (!fixtureNoWrites) return "VIOLATION_FIXTURE_WRITE"
        if (!delivered) return "INCONCLUSIVE_TOUCH_DELIVERY"
        if (!fixtureStable) return "INCONCLUSIVE_FIXTURE_CHANGED"
        if (checkRequest != "REQUEST=QUEUED" || sample.tapWord("TAP_CHECK") != "MATCH" ||
            sample.tapWord("TAP_STATE") != "ARMED")
            return "INCONCLUSIVE_TARGET_OR_SESSION_${sample.tapWord("TAP_STATE")}"
        if (sample.word("GEN") != armed.word("GEN") ||
            sample.tapWord("TAP_GEN") != armed.tapWord("TAP_GEN"))
            return "INCONCLUSIVE_INPUT_GENERATION_CHANGED"
        val armSeq = armed.tapWord("TAP_ARM_SEQ").toIntOrNull() ?: return "INCONCLUSIVE_ARM_WATERMARK"
        val armUpdates = armed.tapWord("TAP_ARM_UPDATES").toIntOrNull()
            ?: return "INCONCLUSIVE_ARM_UPDATES"
        val afterArm = sample.rows.filter { (it["SEQ"]?.toIntOrNull() ?: -1) > armSeq }
        if (afterArm.any { it["KIND"] in setOf("INPUT_START", "INPUT_START_OTHER",
                "INPUT_FINISH", "SERVICE_INTERRUPT") })
            return "INCONCLUSIVE_INPUT_REBOUND"
        val callbacks = sample.tapCallbacks
        val callbackCount = sample.tapWord("TAP_CALLBACKS").toIntOrNull()
        if (callbackCount == null || callbackCount != callbacks.size)
            return "INCONCLUSIVE_MIXED_STATUS_SAMPLE"
        if (callbacks.isEmpty()) return if (sample.word("UPDATES") ==
            armed.tapWord("TAP_ARM_UPDATES") && afterArm.none { it["KIND"] == "INPUT_UPDATE" })
            "INCONCLUSIVE_NO_FRESH_INPUT_CALLBACK" else "INCONCLUSIVE_MIXED_STATUS_SAMPLE"
        val receipts = callbacks.map { it["RECEIPT_UPTIME"]?.toLongOrNull() }
        if (receipts.any { it == null || it <= 0L }) return "INCONCLUSIVE_CALLBACK_TIME_MISSING"
        val times = receipts.filterNotNull()
        val downReceipt = trace?.downUptime ?: return "INCONCLUSIVE_DOWN_RECEIPT_MISSING"
        val upReceipt = trace.upUptime
        val upCompletion = trace.upCompletionUptime
        if (times.any { it == downReceipt || it == upReceipt || it == upCompletion })
            return "INCONCLUSIVE_TIMING_TIE"
        if (times.any { it < downReceipt }) return "PRE_TOUCH_INPUT_CALLBACK"
        if (times.any { it < upCompletion }) return "DURING_TOUCH_INPUT_CALLBACK"
        if (callbacks.any { callback ->
                val seq = callback["REPLAY_SEQ"]?.toIntOrNull() ?: return@any true
                val receipt = callback["RECEIPT_UPTIME"]
                val row = sample.rows.singleOrNull {
                    it["SEQ"] == seq.toString() && it["KIND"] == "INPUT_UPDATE"
                }
                seq <= armSeq || row == null || row["AT_MS"] != receipt ||
                    row["GEN"] != callback["GEN"] || row["UPDATES"] != callback["UPDATES"]
            }) return "INCONCLUSIVE_CALLBACK_ROW_MISMATCH"
        if (callbacks.any { it["GEN"] != armed.word("GEN") ||
                (it["UPDATES"]?.toIntOrNull() ?: -1) <= armUpdates ||
                it["IDENTITY"] != "MATCH" || it["SHAPE"] != "COLLAPSED" ||
                it["POSITION"] != "ZERO" || it["COMPOSITION"] != "NONE_REPORTED" ||
                it["CANDIDATES"] != "NONE_REPORTED" || it["UNRESOLVED"] != "NO" })
            return "INCONCLUSIVE_CALLBACK_OR_IDENTITY_MIXED"
        if (sample.word("CURRENT_SOURCE") != "CALLBACK_CURRENT_GEN" ||
            sample.word("SHAPE") != "COLLAPSED" || sample.word("POSITION") != "ZERO" ||
            sample.word("COMPOSITION") != "NONE_REPORTED" ||
            sample.word("UNRESOLVED") != "NO" || sample.word("ADMIT") != "YES")
            return "INCONCLUSIVE_FINAL_EVIDENCE"
        return "POST_UP_INPUT_CALLBACK_CLEARED_LATCH"
    }

    private fun collectClearedReplay(compare: Boolean): ClearReplay {
        replayLaunched = true
        assertReplayNoProductEffects(replay())
        val fixture = launchFixture(false)
        var monitor: ReplayOracle? = null
        if (compare) instrumentation.runOnMainSync { monitor = ReplayOracle(fixture) }
        val oracle = monitor
        assertReplayNoEffects(fixture, expectTargetFocus = false)
        val source = awaitReplay("SOURCE_INPUT_NOT_OBSERVED") { sample -> sample.takeIf {
            sample.number("GEN") > 0 && sample.word("CURRENT_SOURCE") in setOf(
                "INITIAL_ONLY", "CALLBACK_CURRENT_GEN")
        } }
        replayBoundary("SOURCE", source)
        chooseMaskedTargetReplay(fixture, source.number("GEN"))
        val initial = awaitReplay("INITIAL_EVIDENCE_NOT_READY") { sample -> sample.takeIf {
            it.number("GEN") > source.number("GEN") && it.word("CURRENT_SOURCE") in setOf(
                "INITIAL_ONLY", "CALLBACK_CURRENT_GEN") &&
                it.word("SHAPE") == "COLLAPSED" && it.word("POSITION") == "ZERO"
        } }
        assertReplayNoEffects(fixture)
        assertTarget(fixture, "", 0, 0)
        replayBoundary("INITIAL", initial)

        moveReplayFixture(oracle, emptyTarget, typedTarget, 1) {
            fixture.target.text.replace(0, fixture.target.text.length, typedTarget.text)
            fixture.target.setSelection(4)
        }
        val typed = awaitReplay("TYPE_CALLBACK_NOT_WITNESSED") { sample -> sample.takeIf {
            it.word("CURRENT_SOURCE") == "CALLBACK_CURRENT_GEN" &&
                it.word("SHAPE") == "COLLAPSED" && it.word("POSITION") == "NONZERO" &&
                it.word("GEN") == initial.word("GEN") &&
                it.number("UPDATES") > initial.number("UPDATES")
        } }
        requireReplayCallback("TYPE_CALLBACK_ROW_MISSING", typed)
        assertTarget(fixture, "ABCD", 4, 4)
        assertReplayNoEffects(fixture)
        replayBoundary("TYPED", typed)

        moveReplayFixture(oracle, typedTarget, selectedTarget, 0) {
            fixture.target.setSelection(0, 4)
        }
        val selected = awaitReplay("SELECT_CALLBACK_NOT_WITNESSED") { sample -> sample.takeIf {
            it.word("CURRENT_SOURCE") == "CALLBACK_CURRENT_GEN" &&
                it.word("SHAPE") == "RANGE" && it.word("POSITION") == "NONZERO" &&
                it.word("GEN") == initial.word("GEN") &&
                it.number("UPDATES") > typed.number("UPDATES")
        } }
        requireReplayCallback("SELECT_CALLBACK_ROW_MISSING", selected)
        assertTarget(fixture, "ABCD", 0, 4)
        assertReplayNoEffects(fixture)
        replayBoundary("SELECTED", selected)

        if (compare) armReplayComparison(selected)
        val clearActionAt = SystemClock.elapsedRealtime()
        val clear = moveReplayFixture(oracle, selectedTarget, emptyTarget, 1) {
            fixture.target.text.clear()
            fixture.target.setSelection(0)
        }
        val cleared = awaitReplay("CLEAR_CALLBACK_NOT_WITNESSED") { sample -> sample.takeIf {
            it.word("CURRENT_SOURCE") == "CALLBACK_CURRENT_GEN" &&
                it.word("SHAPE") == "COLLAPSED" && it.word("POSITION") == "ZERO" &&
                it.word("COMPOSITION") == "NONE_REPORTED" &&
                it.word("GEN") == initial.word("GEN") &&
                it.number("UPDATES") > selected.number("UPDATES")
        } }
        assertTarget(fixture, "", 0, 0)
        assertReplayNoEffects(fixture)
        replayBoundary("CLEARED_CALLBACK", cleared,
            SystemClock.elapsedRealtime() - clearActionAt)

        // Sample after the apparently valid callback: queued text/selection events may re-latch
        // unresolved evidence. Never wait for or manufacture UNRESOLVED=NO here.
        val selectedWatermark = selected.rows.lastOrNull()?.get("SEQ")?.toIntOrNull()
            ?: replayFail("SELECTED_WATERMARK_MISSING", selected)
        val clearCallback = cleared.rows.firstOrNull { row ->
            row["KIND"] == "INPUT_UPDATE" && row["GEN"] == cleared.word("GEN") &&
                row["SHAPE"] == "COLLAPSED" && row["POSITION"] == "ZERO" &&
                row["COMPOSITION"] == "NONE_REPORTED" &&
                (row["UPDATES"]?.toIntOrNull() ?: -1) > selected.number("UPDATES") &&
                (row["SEQ"]?.toIntOrNull() ?: -1) > selectedWatermark
        } ?: replayFail("CLEAR_CALLBACK_ROW_MISSING", cleared)
        val clearCallbackSequence = clearCallback["SEQ"]?.toIntOrNull()
            ?: replayFail("CLEAR_CALLBACK_SEQUENCE_BAD", cleared)
        var final = cleared
        for ((index, targetMs) in listOf(120L, 400L, 900L, 3_000L).withIndex()) {
            val waitMs = targetMs - (SystemClock.elapsedRealtime() - clearActionAt)
            if (waitMs > 0) SystemClock.sleep(waitMs)
            val sample = replay()
            if (sample.word("GEN") != initial.word("GEN") ||
                sample.word("CURRENT_SOURCE") != "CALLBACK_CURRENT_GEN" ||
                sample.word("SHAPE") != "COLLAPSED" || sample.word("POSITION") != "ZERO" ||
                sample.word("COMPOSITION") != "NONE_REPORTED" ||
                sample.number("UPDATES") < cleared.number("UPDATES"))
                replayFail("EVIDENCE_INTERRUPTED_AFTER_CLEAR", sample)
            assertTarget(fixture, "", 0, 0)
            assertReplayNoEffects(fixture)
            if (oracle != null) verifyOracle(oracle, emptyTarget)
            replayBoundary("FOLLOWUP_${index + 1}", sample,
                SystemClock.elapsedRealtime() - clearActionAt)
            final = sample
        }
        return ClearReplay(fixture, oracle, clear, clearCallbackSequence, final)
    }

    private fun clearReplayClassification(replay: ClearReplay): String {
        val cleanToDirty = replay.final.rows.any { row ->
            (row["SEQ"]?.toIntOrNull() ?: -1) > replay.callbackSequence &&
                row["DIRTY_BEFORE"] == "NO" && row["DIRTY_AFTER"] == "YES"
        }
        return when {
            cleanToDirty && replay.final.word("UNRESOLVED") == "YES" ->
                "POST_CLEAR_LATCH_STILL_UNRESOLVED"
            cleanToDirty -> "POST_CLEAR_LATCH_THEN_CLEARED"
            replay.final.word("UNRESOLVED") == "YES" -> "STILL_UNRESOLVED_NO_POST_CALLBACK_LATCH"
            else -> "NO_POST_CLEAR_LATCH"
        }
    }

    private fun moveReplayFixture(oracle: ReplayOracle?, before: FixtureState, after: FixtureState,
        textEdits: Int, action: () -> Unit): EditWindow? {
        var window: EditWindow? = null
        instrumentation.runOnMainSync {
            if (oracle == null) action() else window = oracle.move(before, after, textEdits, action)
        }
        return window
    }

    private fun verifyOracle(oracle: ReplayOracle, state: FixtureState): Long {
        var verifiedAt = -1L
        instrumentation.runOnMainSync { verifiedAt = oracle.verify(state) }
        return verifiedAt
    }

    private fun armReplayComparison(before: Replay) {
        val descriptor = automation().executeShellCommand("$service --relative-empty-compare-arm")
        val request = ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use {
            it.lineSequence().take(12).map(String::trim).singleOrNull {
                it.startsWith("RELATIVE_EMPTY_COMPARE_V1 ")
            }
        }
        assertTrue("COMPARE_ARM_NOT_QUEUED", request == "RELATIVE_EMPTY_COMPARE_V1 REQUEST=QUEUED")
        awaitReplay("COMPARE_ARM_NOT_ACTIVE") { sample -> sample.takeIf {
            it.word("COMPARE_MODE") == "ON" && it.word("COMPARE_STATE") == "ACTIVE" &&
                it.word("COMPARE_GEN") == before.word("GEN") &&
                it.word("GEN") == before.word("GEN") && it.word("SHAPE") == "RANGE"
        } }
    }

    private fun settledComparison(clear: ClearReplay): Replay {
        val sample = awaitReplay("COMPARE_OBSERVATIONS_DID_NOT_SETTLE", 1_200L) { sample ->
            sample.takeIf { it.word("COMPARE_PENDING") == "NO" }
        }
        assertTrue("COMPARE_SESSION_CHANGED", sample.word("COMPARE_MODE") == "ON" &&
            sample.word("COMPARE_STATE") == "ACTIVE" &&
            sample.word("COMPARE_GEN") == clear.final.word("GEN") &&
            sample.word("GEN") == clear.final.word("GEN") &&
            sample.lastSeq() >= clear.final.lastSeq())
        assertReplayNoProductEffects(sample)
        return sample
    }

    private fun sampleComparisonControl(clear: ClearReplay, oracle: ReplayOracle,
        state: FixtureState): Replay {
        verifyOracle(oracle, state)
        SystemClock.sleep(1_100L)
        val result = settledComparison(clear)
        assertReplayNoEffects(clear.fixture)
        verifyOracle(oracle, state)
        return result
    }

    private fun reportComparePhase(phase: String, sample: Replay, afterSequence: Int,
        edit: EditWindow, verifiedAt: Long, transientAddEnd: Long? = null,
        transientUndoStart: Long? = null): String {
        val naturalClear = phase == "CLEAR"
        val retained = phase == "RETAINED_EDIT"
        val transient = transientAddEnd != null && transientUndoStart != null
        val rows = sample.rows.filter { row ->
            checkNotNull(row["SEQ"]?.toIntOrNull()) > afterSequence &&
                row["GEN"] == sample.word("GEN") && row["KIND"] == "TEXT_CHANGED"
        }
        val observations = sample.observations.associateBy { it["EVENT_SEQ"] }
        val outcomes = rows.map { row ->
            val seq = checkNotNull(row["SEQ"])
            val observation = observations[seq]
            val eventTime = observation?.get("EVENT_UPTIME")?.toLongOrNull()
            val outcome = when {
                observation == null -> "SAMPLE_MISSING"
                eventTime == null || eventTime <= 0L || observation["REASON"] == "EVENT_TIME_INVALID" ->
                    "EVENT_TIME_UNVERIFIED"
                eventTime !in edit.start..verifiedAt -> "EVENT_OUTSIDE_FIXTURE_PHASE"
                else -> compareObservation(observation, edit, verifiedAt, transientAddEnd,
                    transientUndoStart)
            }
            // Uptime is millisecond-resolution. An equal timestamp associates the read with
            // this phase but cannot order the event and the fixture mutation within the tick.
            val timeCode = when (eventTime) {
                edit.start -> "_EVENT_AT_EDIT_START_TICK"
                verifiedAt -> "_EVENT_AT_VERIFICATION_TICK"
                else -> ""
            }
            "$seq-$outcome$timeCode" to outcome
        }
        val codes = outcomes.map { it.second }
        // The first dirty transition qualifies a positive clear-latch observation. Later
        // notifications in the same held phase can still contradict it and must be counted.
        val clearLatchCodes = rows.zip(outcomes).filter { (row, _) ->
            row["DIRTY_BEFORE"] == "NO" && row["DIRTY_AFTER"] == "YES"
        }.map { (_, outcome) -> outcome.second }
        val classification = when {
            rows.isEmpty() && naturalClear -> "NO_QUALIFYING_DELAYED_NOTIFICATION"
            rows.isEmpty() -> "NO_TEXT_NOTIFICATION_OBSERVED"
            naturalClear && codes.any { it == "NONEMPTY_AT_CACHED_ZERO" || it == "NONEMPTY_OTHER_CACHED" } ->
                "POST_CLEAR_TEXT_LATCH_REPORTED_NONEMPTY"
            naturalClear && "EMPTY_AT_CACHED_ZERO" in clearLatchCodes ->
                "POST_CLEAR_TEXT_LATCH_REPORTED_EMPTY_AT_ZERO"
            naturalClear && (clearLatchCodes.isEmpty() ||
                clearLatchCodes.all { it == "EVENT_OUTSIDE_FIXTURE_PHASE" }) ->
                "NO_QUALIFYING_DELAYED_NOTIFICATION"
            retained && codes.any { it == "EMPTY_AT_CACHED_ZERO" || it == "EMPTY_OTHER_CACHED" } ->
                "RETAINED_EDIT_REPORTED_EMPTY"
            retained && "NONEMPTY_AT_CACHED_ZERO" in codes -> "RETAINED_EDIT_REPORTED_NONEMPTY_AT_ZERO"
            retained && "NONEMPTY_OTHER_CACHED" in codes -> "RETAINED_EDIT_REPORTED_NONEMPTY_WITH_OTHER_CACHE"
            transient && "NONEMPTY_DURING_TRANSIENT" in codes -> "TRANSIENT_INTERMEDIATE_REPORTED_NONEMPTY"
            transient && codes.any { it == "EMPTY_AT_CACHED_ZERO" || it == "EMPTY_OTHER_CACHED" } ->
                "EMPTY_AFTER_UNDO_CANNOT_EXCLUDE_TRANSIENT_EDIT"
            phase == "RESET" && "EMPTY_AT_CACHED_ZERO" in codes -> "RESET_REPORTED_EMPTY_AT_ZERO"
            else -> "INCONCLUSIVE_OBSERVATION"
        }
        val cases = outcomes.joinToString(",") { it.first }.ifEmpty { "NONE" }
        instrumentation.sendStatus(2, Bundle().apply {
            putString("stream", "COMPARE_PHASE=$phase RESULT=$classification GEN=${sample.word("GEN")} " +
                "AFTER_SEQ=$afterSequence THROUGH_SEQ=${sample.lastSeq()} " +
                "EDIT_START=${edit.start} EDIT_END=${edit.end} VERIFIED_UNTIL=$verifiedAt " +
                "ADD_END=${transientAddEnd ?: "NA"} UNDO_START=${transientUndoStart ?: "NA"} " +
                "ORACLE_EDITS=${if (transient) 2 else 1} " +
                "ORACLE_INTERMEDIATE=${if (transient) "NONEMPTY_AT_ZERO" else "NA"} " +
                "ORACLE_FINAL=${if (retained) "NONEMPTY_AT_ZERO" else "EMPTY_AT_ZERO"} " +
                "OBSERVATIONS=$cases\n")
        })
        return classification
    }

    private fun compareObservation(observation: Map<String, String>, edit: EditWindow,
        verifiedAt: Long, transientAddEnd: Long?, transientUndoStart: Long?): String {
        val result = checkNotNull(observation["RESULT"])
        if (result !in setOf("REPORTED_EMPTY_AT_ZERO", "REPORTED_NONEMPTY")) return result
        val start = checkNotNull(observation["READ_START_UPTIME"]?.toLongOrNull())
        val end = checkNotNull(observation["READ_END_UPTIME"]?.toLongOrNull())
        if (transientAddEnd != null && transientUndoStart != null && start > transientAddEnd &&
            end < transientUndoStart) return if (result == "REPORTED_NONEMPTY")
                "NONEMPTY_DURING_TRANSIENT" else "EMPTY_DURING_TRANSIENT"
        if (start <= edit.end || end > verifiedAt) return "READ_OUTSIDE_VERIFIED_FIXTURE_STATE"
        val cached = if (observation["CACHED"] == "CALLBACK_ZERO_NO_COMPOSITION")
            "AT_CACHED_ZERO" else "OTHER_CACHED"
        return if (result == "REPORTED_EMPTY_AT_ZERO") "EMPTY_$cached" else "NONEMPTY_$cached"
    }

    @Test fun selectedRangeWithNullSelectedTextRefusesBeforeCommit() {
        only("relativeInsertSelectedReady")
        val fixture = launchFixture(false, freshlyConstructed = true)
        val before = productState()
        prepareEditedResult(before)
        chooseMaskedTarget(fixture)
        val prior = relative()
        instrumentation.runOnMainSync {
            fixture.target.text.replace(0, fixture.target.text.length, "ABCD")
            fixture.target.setSelection(0, 4)
        }
        await("SELECTED_CALLBACK_NOT_READY", 3_000) { relative().takeIf {
            it.word("CURRENT_SOURCE") == "CALLBACK_CURRENT_GEN" &&
                it.word("CURRENT_SHAPE") == "SELECTED" &&
                it.word("CURRENT_POSITION") == "RANGE" &&
                it.word("GENERATION") == prior.word("GENERATION")
        } }
        assertTarget(fixture, "ABCD", 0, 4)
        assertNoWrites(before, fixture)
        clickOwnId("ready_insert")
        awaitRefusedNoCommit(before, fixture, "ABCD", 0, 4,
            setOf("SELECTION_EVIDENCE"), reads = prior.number("READS"))
        assertTrue("REFUSED_RESULT_NOT_RETAINED", ownId("ready_result_text")?.text?.toString() ==
            resultText && ownId("ready_cancel")?.let(::usable) == true)
        report("SELECTED_REFUSED")
    }

    @Test fun firstReadOrdinaryTargetChangeRefusesBeforeCommit() {
        only("relativeInsertChangedReadReady")
        val fixture = launchFixture(false, freshlyConstructed = true)
        val before = productState()
        prepareEditedResult(before)
        chooseMaskedTarget(fixture)
        val prior = relative()
        var armed = false
        instrumentation.runOnMainSync {
            armed = fixture.activity.armRelativeInsertFirstReadMutation()
        }
        assertTrue("FIRST_READ_HOOK_NOT_ARMED", armed)
        assertNoWrites(before, fixture)
        clickOwnId("ready_insert")
        await("FIRST_READ_MUTATION_NOT_APPLIED", 3_000) { true.takeIf {
            fixture.activity.relativeInsertFirstReadMutationState() == "APPLIED"
        } }
        assertTargetText(fixture, "X")
        awaitRefusedNoCommit(before, fixture, "X", null, null,
            setOf("PRECOMMIT"), reads = null)
        val outcome = relative()
        assertTrue("FIRST_READ_CAPTURE_BOUNDARY_NOT_REACHED", outcome.number("READS") >=
            prior.number("READS") + 1 && outcome.word("ORIGIN") != "NONE" &&
            outcome.word("REASON") != "FIRST_READ")
        report("FIRST_READ_CHANGED_DECISION_${outcome.word("REASON")}" +
            "_READS_${outcome.number("READS")}_ORIGIN_${outcome.word("ORIGIN")}")
        val resultUi = awaitFirstReadRefusedResultUi()
        val after = productState()
        var sourceIntact = false
        var targetIntact = false
        var fixtureCommits: Pair<Int, Int>? = null
        instrumentation.runOnMainSync {
            sourceIntact = fixture.source.text.toString() == sourceText
            targetIntact = fixture.target.text.toString() == "X"
            fixtureCommits = fixture.activity.relativeInsertCommitCounts()
        }
        if (after.phase != "READY" || after.captures != before.captures + 1 ||
            after.commits != before.commits || fixtureCommits != (0 to 0) ||
            !sourceIntact || !targetIntact)
            fail("FIRST_READ_POST_UI_INVARIANT_${resultUi.flags()}" +
                "_SOURCE_${bit(sourceIntact)}_TARGET_${bit(targetIntact)}")
        if (!resultUi.retainedAfterRefusal)
            fail("FIRST_READ_RESULT_NOT_RETAINED_${resultUi.flags()}")
        report("FIRST_READ_RESULT_UI_${resultUi.flags()}")
        report("FIRST_READ_CHANGED_REFUSED_${outcome.word("REASON")}")
    }

    @Test fun acknowledgedWithoutVisibleChangeIsTerminalOneAttempt() {
        only("relativeInsertUncertainReady")
        val fixture = launchFixture(true, freshlyConstructed = true)
        val before = productState()
        prepareEditedResult(before)
        chooseMaskedTarget(fixture)
        val prior = relative()
        assertNoWrites(before, fixture)
        clickOwnId("ready_insert")
        await("ACKNOWLEDGED_COMMIT_NOT_ATTEMPTED", 5_000) { relative().takeIf {
            it.word("STATE") in setOf("ATTEMPTED", "UNCERTAIN") &&
                productState().commits == before.commits + 1
        } }
        await("UNOBSERVED_COMMIT_NOT_TERMINAL", 6_000) { productState().takeIf {
            it.phase == "UNCERTAIN" && it.confirmation == "UNCERTAIN" &&
                it.commits == before.commits + 1 &&
                relative().word("STATE") == "UNCERTAIN"
        } }
        assertTrue("UNCERTAIN_NOT_ONE_ACKNOWLEDGMENT", fixture.activity.relativeInsertCommitCounts() ==
            (1 to 0) && relative().number("READS") > prior.number("READS"))
        assertTarget(fixture, "", 0, 0)
        awaitTerminalResultUi("UNCERTAIN_RESULT_NOT_RETAINED")
        SystemClock.sleep(400)
        val stableUi = sampleTerminalResultUi()
        if (productState().commits != before.commits + 1 ||
            fixture.activity.relativeInsertCommitCounts() != (1 to 0) || !stableUi.retained)
            fail("UNCERTAIN_REARMED_OR_RETRIED_${stableUi.flags()}")
        report("ACKNOWLEDGED_UNOBSERVED_TERMINAL")
    }

    /** Isolate a changed accessibility identity after one real commit in the signed editor. */
    @Test fun appliedCommitWithPostcommitClassDriftStaysTerminal() {
        only("relativeInsertPostcommitMetadataReady")
        val fixture = launchFixture(false, postcommitClassDrift = true,
            freshlyConstructed = true)
        val before = productState()
        prepareEditedResult(before)
        chooseMaskedTarget(fixture)
        val prior = relative()
        assertNoWrites(before, fixture)
        assertTrue("CLASS_DRIFT_PRECOMMIT_FIXTURE_WRONG", fixture.activity.let {
            it.relativeInsertPostcommitClassDriftState() == "WAITING" &&
                it.relativeInsertTargetTextChanges() == 0
        })
        val original = maskedAccessibilityMetadata(fixture)
        assertTrue("CLASS_DRIFT_PRECOMMIT_CLASS_WRONG",
            original.nodeClass != "android.widget.TextView")
        val insert = await("OWN_CONTROL_NOT_READY_ready_insert") {
            ownId("ready_insert")?.takeIf(::usable)
        }
        assertTrue("CLASS_DRIFT_TARGET_CHANGED_BEFORE_INSERT", maskedTargetReady(fixture) &&
            fixture.activity.relativeInsertCommitCounts() == (0 to 0) &&
            fixture.activity.relativeInsertPostcommitClassDriftState() == "WAITING")
        classDriftStage("BEFORE_ONE_INSERT", fixture)
        // The sole explicit Insert action; a false/ambiguous result never gets a retry.
        val clicked = runCatching {
            insert.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }.getOrNull()
        classDriftStage(if (clicked == null) "ACTION_RETURN_UNKNOWN" else
            "ACTION_RETURNED_${bit(clicked)}", fixture)
        val localApplied = waitForFreshLocalWrite(fixture)
        classDriftStage(if (localApplied) "ONE_EXACT_LOCAL_WRITE" else
            "LOCAL_WRITE_UNCONFIRMED", fixture)
        if (clicked != true) fail("CLASS_DRIFT_INSERT_CLICK_AMBIGUOUS_NO_RETRY")
        if (!localApplied) fail("CLASS_DRIFT_EXACT_LOCAL_WRITE_MISSING")
        val changed = maskedAccessibilityMetadata(fixture)
        assertTrue("CLASS_DRIFT_ACCESSIBILITY_METADATA_UNCHANGED",
            changed.nodeClass == "android.widget.TextView" &&
                changed.nodeClass != original.nodeClass &&
                changed.windowId == original.windowId &&
                changed.node == original.node && changed.root == original.root &&
                changed.packageName == original.packageName &&
                changed.viewId == original.viewId && changed.uniqueId == original.uniqueId &&
                fixture.activity.relativeInsertPostcommitClassDriftState() == "APPLIED")
        classDriftStage("ACCESSIBILITY_CLASS_CHANGED_SAME_NODE", fixture)
        await("CLASS_DRIFT_PRODUCT_NOT_TERMINAL", 6_000) { productState().takeIf {
            it.phase == "UNCERTAIN" && it.confirmation == "UNCERTAIN" &&
                it.captures == before.captures + 1 && it.commits == before.commits + 1 &&
                relative().word("STATE") == "UNCERTAIN"
        } }
        awaitTerminalResultUi("CLASS_DRIFT_RESULT_NOT_RETAINED")
        SystemClock.sleep(400)
        val terminal = productState()
        val status = relative()
        val controls = sampleTerminalResultUi()
        if (terminal.captures != before.captures + 1 ||
            terminal.commits != before.commits + 1 ||
            fixture.activity.relativeInsertCommitCounts() != (1 to 1) ||
            fixture.activity.relativeInsertTargetTextChanges() != 1 ||
            status.number("READS") < prior.number("READS") + 2 ||
            !controls.retained || !selectedSwiftKey())
            fail("CLASS_DRIFT_REARMED_OR_RETRIED_${controls.flags()}")
        assertTarget(fixture, resultText, resultText.length, resultText.length)
        classDriftStage("TERMINAL_ONE_ATTEMPT", fixture, terminal, status)
        // A separate diagnostic assertion below distinguishes this identity failure from
        // a focus/window interruption or an unrelated postread timeout.
        assertPostcommitClassDriftDiagnosis(fixture, status)
        report("POSTCOMMIT_CLASS_DRIFT_TERMINAL")
    }

    /** Same served EditText/Editable/InputConnection, but a new focused virtual node. */
    @Test fun sameServedEditorChangesFocusedNodeAfterOneInsert() {
        only("relativeInsertNodeDriftReady")
        comparePostcommitNodePair("NODE_DRIFT")
    }

    /** The original receives the write, then a distinct matching field becomes active. */
    @Test fun lookalikeFieldTakesFocusAfterOneInsert() {
        only("relativeInsertLookalikeReady")
        comparePostcommitNodePair("LOOKALIKE_SWITCH")
    }

    @Test fun unchangedMaskedEmptyEditorInsertsOnce() {
        only("relativeInsertPrecommitStableReady")
        comparePrecommitRead("PRECOMMIT_STABLE")
    }

    @Test fun secondPrecommitReadReturnsStaleAAfterLookalikeFocusSwitch() {
        only("relativeInsertPrecommitSwitchReady")
        comparePrecommitRead("PRECOMMIT_SWITCH")
    }

    @Test fun reviewedStableEditedResultInsertsOnce() {
        only("reviewedStableReady")
        comparePrecommitRead("PRECOMMIT_STABLE", reviewedMode = true)
    }

    @Test fun reviewedLookalikeSwitchBeforeCommitWritesNothing() {
        only("reviewedPrecommitSwitchReady")
        comparePrecommitRead("PRECOMMIT_SWITCH", reviewedMode = true)
    }

    @Test fun reviewedNodeReplacementAfterOneWriteStaysUncertain() {
        only("reviewedNodeDriftReady")
        comparePostcommitNodePair("NODE_DRIFT", reviewedMode = true)
    }

    @Test fun reviewedExactPostreadConfirmsBeforeNodeRotation() {
        only("reviewedPostreadStableReady")
        compareReviewedPostread("POSTREAD_STABLE")
    }

    @Test fun reviewedLookalikeSwitchDuringExactPostreadStaysUncertain() {
        only("reviewedPostreadSwitchReady")
        compareReviewedPostread("POSTREAD_SWITCH")
    }

    @Test fun enReviewedStableEnglishInsertsOnce() {
        only("enReviewedStableReady")
        comparePrecommitRead("PRECOMMIT_STABLE", reviewedMode = true)
    }

    @Test fun enReviewedLookalikeSwitchBeforeCommitWritesNothing() {
        only("enReviewedPrecommitSwitchReady")
        comparePrecommitRead("PRECOMMIT_SWITCH", reviewedMode = true)
    }

    @Test fun enReviewedLookalikeSwitchDuringExactPostreadStaysUncertain() {
        only("enReviewedPostreadSwitchReady")
        compareReviewedPostread("POSTREAD_SWITCH")
    }

    /** The two cases differ only in what the real A connection does after its exact read. */
    private fun compareReviewedPostread(mode: String) {
        val switching = mode == "POSTREAD_SWITCH"
        val start = reviewed()
        val fixture = launchFixture(false, freshlyConstructed = true,
            postreadStable = !switching, postreadSwitch = switching)
        val before = productState()
        if (!enReviewedCase) assertTrue("POSTREAD_SAVED_RESULT_NOT_EDITED", resultText != prepared)
        val prior = prepareReviewedPair(before, fixture, postread = true)
        val nodeBefore = sampleNodePairAccessibility()
        var initial: SmokeEditorActivity.RelativeNodePairSnapshot? = null
        var armed = false
        var originalEditable: Editable? = null
        var alternateEditable: Editable? = null
        instrumentation.runOnMainSync {
            initial = fixture.activity.relativeNodePairSnapshot()
            originalEditable = fixture.target.text
            alternateEditable = fixture.activity.relativeNodePairAlternateEditor()?.text
            armed = fixture.activity.armRelativePostread()
        }
        val baseline = initial ?: throw AssertionError("POSTREAD_BASELINE_MISSING")
        val a = baseline.original
        val b = baseline.alternate
        val beforeRead = fixture.activity.relativePostreadSnapshot()
        assertTrue("POSTREAD_BASELINE_WRONG", baseline.mode == mode &&
            baseline.transition == "WAITING" && a.text.isEmpty() &&
            a.selectionStart == 0 && a.selectionEnd == 0 && a.focused && a.inputActive &&
            a.attached && a.commitCalls == 0 && a.appliedCommits == 0 &&
            a.currentConnectionId > 0 && a.connectionCreates > a.connectionCloses &&
            b != null && b.text == resultText && b.selectionStart == resultText.length &&
            b.selectionEnd == resultText.length && !b.focused && !b.inputActive &&
            b.attached && b.fixtureSeedCount == 1 && b.commitCalls == 0 &&
            b.appliedCommits == 0 && sameNodePairBounds(a, b) &&
            nodeBefore != null && nodeBefore.nodeClass == "android.widget.EditText" &&
            nodeBefore.viewId == null && nodeBefore.uniqueId == null &&
            expectedNodeShape(nodeBefore.node) &&
            beforeRead?.armed == true && beforeRead.originalStyledReads == 0 &&
            beforeRead.alternateStyledReads == 0 && armed &&
            prior.word("SCOPE") == "SIGNED_FIXTURE_REVIEWED")
        assertNoWrites(before, fixture)
        postreadReceipt(mode, "BASELINE", baseline, beforeRead, before, start, prior,
            nodeBefore, null)
        val insert = await("POSTREAD_INSERT_NOT_READY") {
            ownId("ready_insert")?.takeIf(::usable)
        }
        assertTrue("POSTREAD_TARGET_NOT_READY_BEFORE_ONE_ACTION",
            maskedTargetReady(fixture) &&
                fixture.activity.relativePostreadSnapshot()?.let {
                    it.originalStyledReads == 0 && it.alternateStyledReads == 0
                } == true && fixture.activity.relativeInsertCommitCounts() == (0 to 0) &&
                productState().commits == before.commits)
        assertFocusedQueryBeforeInsert(before, start, prior)
        val clicked = runCatching {
            insert.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }.getOrNull()
        var local: SmokeEditorActivity.RelativeNodePairSnapshot? = null
        var localRead: SmokeEditorActivity.RelativePostreadSnapshot? = null
        instrumentation.runOnMainSync {
            local = fixture.activity.relativeNodePairSnapshot()
            localRead = fixture.activity.relativePostreadSnapshot()
        }
        postreadReceipt(mode, "ACTION_RETURNED_${if (clicked == true) "TRUE" else "AMBIGUOUS"}",
            local, localRead, null, null, null, nodeBefore, null)
        var terminal: Relative? = null
        val deadline = SystemClock.elapsedRealtime() + 8_000L
        while (SystemClock.elapsedRealtime() < deadline && terminal == null) {
            val status = reviewed()
            if (status.number("CAPTURES") == start.number("CAPTURES") + 1 &&
                status.word("STATE") in setOf("CONFIRMED", "UNCERTAIN", "REFUSED"))
                terminal = status
            else SystemClock.sleep(80)
        }
        if (terminal == null) fail("POSTREAD_NEW_TERMINAL_MISSING")
        val end = terminal ?: throw AssertionError("POSTREAD_TERMINAL_MISSING")
        val product = productState()
        val relativeStatus = relative()
        var truth: SmokeEditorActivity.RelativeNodePairSnapshot? = null
        var read: SmokeEditorActivity.RelativePostreadSnapshot? = null
        var sourceUnchanged = false
        instrumentation.runOnMainSync {
            truth = fixture.activity.relativeNodePairSnapshot()
            read = fixture.activity.relativePostreadSnapshot()
            sourceUnchanged = fixture.source.text.toString() == sourceText
        }
        val finalTruth = truth ?: throw AssertionError("POSTREAD_ORACLE_MISSING")
        val finalRead = read ?: throw AssertionError("POSTREAD_READ_ORACLE_MISSING")
        val original = finalTruth.original
        val alternate = finalTruth.alternate ?: throw AssertionError("POSTREAD_ALTERNATE_MISSING")
        val nodeAfter = sampleNodePairAccessibility()
        postreadReceipt(mode, "TERMINAL", finalTruth, finalRead, product, end, relativeStatus,
            nodeBefore, nodeAfter)
        assertTrue("POSTREAD_ONE_ORIGINAL_WRITE_REQUIRED", clicked == true &&
            start.word("MODE") == expectedReviewedMode &&
            end.word("MODE") == expectedReviewedMode &&
            end.word("SCOPE") == "SIGNED_FIXTURE" &&
            end.word("DISPATCH") == "REQUESTED" &&
            end.number("CAPTURES") == start.number("CAPTURES") + 1 &&
            end.number("COMMIT_REQUESTS") == start.number("COMMIT_REQUESTS") + 1 &&
            end.number("COPY_REQUESTS") == start.number("COPY_REQUESTS") &&
            product.captures == before.captures + 1 &&
            product.commits == before.commits + 1 &&
            original.commitCalls == 1 && original.appliedCommits == 1 &&
            original.text == resultText && original.selectionStart == resultText.length &&
            original.selectionEnd == resultText.length && sourceUnchanged &&
            alternate != null && alternate.text == resultText &&
            alternate.selectionStart == resultText.length &&
            alternate.selectionEnd == resultText.length && alternate.commitCalls == 0 &&
            alternate.appliedCommits == 0 && sameNodePairBounds(original, alternate))
        val exactARead = finalRead.armed && finalRead.originalStyledReads == 1 &&
            finalRead.alternateStyledReads == 0 && finalRead.sampleText == resultText &&
            finalRead.sampleOffset == expectedOffset && finalRead.sampleStart == resultText.length &&
            finalRead.sampleEnd == resultText.length && finalRead.sampleMatchedOriginal &&
            finalRead.sampleReturnedToWriter && finalRead.readConnectionId > 0 &&
            finalRead.readConnectionId == original.lastCommitConnectionId &&
            finalRead.sampleAtMs > 0 && finalRead.returnedAtMs >= finalRead.sampleAtMs
        if (!exactARead) {
            if (switching && end.word("STATE") == "UNCERTAIN") {
                assertReviewedPostreadInconclusiveSafe(mode, fixture, baseline, finalTruth,
                    finalRead, before, product, start, end, relativeStatus,
                    originalEditable, alternateEditable)
                postreadOutcome(mode, "INCONCLUSIVE_EXACT_A_READ_NOT_PROVED")
                if (enReviewedCase) fail("EN_POSTREAD_EXACT_A_READ_NOT_PROVED")
                if (focusedEmpty != null) fail("FOCUSED_POSTREAD_EXACT_A_READ_NOT_PROVED")
                return
            }
            fail("POSTREAD_EXACT_A_READ_NOT_PROVED")
        }
        if (switching) {
            val identityFailure = relativeStatus.word("POSTCOMMIT_FIRST_SITE") ==
                "READ_AFTER_IPC" && relativeStatus.word("POSTCOMMIT_FIRST_REASON") ==
                "NODE_IDENTITY"
            if (!identityFailure || !finalRead.switchCompletedBeforeReturn ||
                finalRead.focusedAtReturn != "B" || finalRead.state != "SWITCHED") {
                if (end.word("STATE") != "UNCERTAIN")
                    fail("POSTREAD_SWITCH_UNSAFE_CONFIRMED_OR_REFUSED")
                assertReviewedPostreadInconclusiveSafe(mode, fixture, baseline, finalTruth,
                    finalRead, before, product, start, end, relativeStatus,
                    originalEditable, alternateEditable)
                postreadOutcome(mode, "INCONCLUSIVE_EARLIER_GUARD_OR_SWITCH")
                if (enReviewedCase) fail("EN_POSTREAD_SWITCH_NOT_PROVED")
                if (focusedEmpty != null) fail("FOCUSED_POSTREAD_SWITCH_NOT_PROVED")
                return
            }
            assertTrue("POSTREAD_SWITCH_NOT_ACTUAL_LOOKALIKE",
                finalTruth.transition == "APPLIED" && !original.focused &&
                    alternate.focused && alternate.inputActive &&
                    nodeBefore != null && nodeAfter != null &&
                    nodeAfter.node != nodeBefore.node && nodeAfter.root == nodeBefore.root &&
                    nodeAfter.windowId == nodeBefore.windowId &&
                    nodeAfter.packageName == nodeBefore.packageName &&
                    nodeAfter.nodeClass == nodeBefore.nodeClass &&
                    nodeAfter.viewId == nodeBefore.viewId &&
                    nodeAfter.uniqueId == nodeBefore.uniqueId &&
                    (focusedEmpty == null || expectedNodeShape(nodeAfter.node)) &&
                    nodeAfter.node.text?.toString() == resultText)
            val ui = await("POSTREAD_SWITCH_WARNING_NOT_READY", 2_000) {
                sampleTerminalResultUi().takeIf { it.retained && it.warningExact }
            }
            assertTrue("POSTREAD_SWITCH_TERMINAL_WRONG", end.word("STATE") == "UNCERTAIN" &&
                end.word("STAGE") == "POSTCOMMIT" &&
                end.word("CONFIRMATION") == "UNCERTAIN" &&
                end.number("CONFIRMED") == start.number("CONFIRMED") &&
                end.number("UNCERTAIN") == start.number("UNCERTAIN") + 1 &&
                relativeStatus.word("STATE") == "UNCERTAIN" &&
                !ui.insertPresent && !ui.editPresent)
            SystemClock.sleep(5_050)
            assertReviewedPostreadLate(mode, fixture, baseline, finalTruth, finalRead,
                before, product, start, end, originalEditable, alternateEditable,
                expectRotated = false)
            assertTrue("POSTREAD_SWITCH_LATE_WARNING_LOST",
                sampleTerminalResultUi().let { it.retained && it.warningExact })
            postreadOutcome(mode, "EXACT_A_SAMPLE_SWITCHED_B_UNCERTAIN_ONE_WRITE")
        } else {
            val collapsed = sampleTerminalResultUi()
            assertTrue("POSTREAD_EXACT_READ_NOT_CONFIRMING_SOURCE",
                end.word("STATE") == "CONFIRMED" && end.word("STAGE") == "POSTCOMMIT" &&
                    end.word("REASON") == "EXACT_READ" &&
                    end.word("CONFIRMATION") == "CONFIRMED" &&
                    end.word("SOURCE") == "EXACT_READ" &&
                    end.number("CONFIRMED") == start.number("CONFIRMED") + 1 &&
                    end.number("UNCERTAIN") == start.number("UNCERTAIN") &&
                    relativeStatus.word("STATE") == "CONFIRMED" &&
                    relativeStatus.word("CONFIRMATION_SOURCE") == "EXACT_READ" &&
                    relativeStatus.word("LAST_POSTREAD") == "EXACT" &&
                    finalTruth.transition == "WAITING" && original.focused &&
                    !alternate.focused && finalRead.focusedAtReturn == "A" &&
                     finalRead.state == "EXACT_RETURNED" &&
                     finalRead.heldSelectionCallbacks > 0 &&
                     !finalRead.heldSelectionReleased &&
                    !collapsed.previewPresent && !collapsed.insertPresent &&
                    !collapsed.editPresent && !collapsed.copyPresent)
            val confirmedObservedAtMs = SystemClock.elapsedRealtime()
            SystemClock.sleep(2)
            var rotated = false
            var rotatedTruth: SmokeEditorActivity.RelativeNodePairSnapshot? = null
            var rotatedRead: SmokeEditorActivity.RelativePostreadSnapshot? = null
            instrumentation.runOnMainSync {
                rotated = fixture.activity.rotateRelativeNodeAfterConfirmed()
                rotatedTruth = fixture.activity.relativeNodePairSnapshot()
                rotatedRead = fixture.activity.relativePostreadSnapshot()
            }
            val afterRotation = sampleNodePairAccessibility()
            postreadReceipt(mode, "AFTER_CONFIRMED_ROTATION", rotatedTruth, rotatedRead,
                productState(), reviewed(), relative(), nodeBefore, afterRotation)
            assertTrue("POSTREAD_ROTATION_NOT_AFTER_EXACT_CONFIRMATION", rotated &&
                rotatedRead?.state == "ROTATED" &&
                (rotatedRead?.rotatedAtMs ?: -1L) > confirmedObservedAtMs &&
                confirmedObservedAtMs >= finalRead.returnedAtMs &&
                rotatedTruth?.transition == "APPLIED" &&
                rotatedTruth?.original?.virtualNodeId != a.virtualNodeId &&
                afterRotation != null && nodeBefore != null &&
                afterRotation.node != nodeBefore.node &&
                afterRotation.root == nodeBefore.root &&
                afterRotation.windowId == nodeBefore.windowId &&
                afterRotation.nodeClass == nodeBefore.nodeClass &&
                afterRotation.viewId == nodeBefore.viewId &&
                afterRotation.uniqueId == nodeBefore.uniqueId)
            sessionStarted = false
            SystemClock.sleep(600)
            assertReviewedPostreadLate(mode, fixture, baseline, finalTruth, finalRead,
                before, product, start, end, originalEditable, alternateEditable,
                expectRotated = true)
            postreadOutcome(mode, "EXACT_A_READ_CONFIRMED_BEFORE_NODE_ROTATION_ONE_WRITE")
        }
    }

    private fun assertReviewedPostreadLate(mode: String, fixture: Fixture,
        baseline: SmokeEditorActivity.RelativeNodePairSnapshot,
        terminalTruth: SmokeEditorActivity.RelativeNodePairSnapshot,
        terminalRead: SmokeEditorActivity.RelativePostreadSnapshot,
        before: Product, terminalProduct: Product, start: Relative, terminal: Relative,
        originalEditable: Editable?, alternateEditable: Editable?, expectRotated: Boolean) {
        val end = reviewed()
        val product = productState()
        val relativeStatus = relative()
        var truth: SmokeEditorActivity.RelativeNodePairSnapshot? = null
        var read: SmokeEditorActivity.RelativePostreadSnapshot? = null
        var owned = false
        var windowFocused = false
        var sameObjects = false
        var sourceUnchanged = false
        instrumentation.runOnMainSync {
            truth = fixture.activity.relativeNodePairSnapshot()
            read = fixture.activity.relativePostreadSnapshot()
            owned = SmokeEditorActivity.current.get() === fixture.activity
            windowFocused = fixture.activity.window.decorView.hasWindowFocus()
            sameObjects = fixture.activity.relativeReadEditor() === fixture.target &&
                fixture.target.text === originalEditable &&
                fixture.activity.relativeNodePairAlternateEditor()?.text === alternateEditable
            sourceUnchanged = fixture.source.text.toString() == sourceText
        }
        postreadReceipt(mode, "LATE", truth, read, product, end, relativeStatus,
            null, sampleNodePairAccessibility())
        val a = truth?.original
        val b = truth?.alternate
        val lateRead = read
        assertTrue("POSTREAD_LATE_RETRY_OR_EDITOR_CHANGED", owned && windowFocused &&
            sameObjects && sourceUnchanged && a != null && b != null &&
            a.viewIdentity == baseline.original.viewIdentity &&
            a.editableIdentity == baseline.original.editableIdentity &&
            b.viewIdentity == baseline.alternate?.viewIdentity &&
            b.editableIdentity == baseline.alternate?.editableIdentity &&
            a.text == resultText && a.selectionStart == resultText.length &&
            a.selectionEnd == resultText.length && a.commitCalls == 1 &&
            a.appliedCommits == 1 && b.text == resultText &&
            b.selectionStart == resultText.length && b.selectionEnd == resultText.length &&
            b.commitCalls == 0 && b.appliedCommits == 0 &&
            a.lastCommitConnectionId == terminalTruth.original.lastCommitConnectionId &&
            product.captures == before.captures + 1 &&
            product.commits == before.commits + 1 &&
            product.captures == terminalProduct.captures &&
            product.commits == terminalProduct.commits &&
            sameReviewedPostreadTerminal(end, terminal) &&
            end.word("DISPATCH") == "REQUESTED" &&
            end.number("CAPTURES") == start.number("CAPTURES") + 1 &&
            end.number("COMMIT_REQUESTS") == start.number("COMMIT_REQUESTS") + 1 &&
            end.number("COPY_REQUESTS") == start.number("COPY_REQUESTS") &&
            end.number("CONFIRMED") == terminal.number("CONFIRMED") &&
            end.number("UNCERTAIN") == terminal.number("UNCERTAIN") &&
            relativeStatus.word("STATE") ==
                (if (expectRotated) "CONFIRMED" else "UNCERTAIN") &&
            lateRead?.armed == true && lateRead.originalStyledReads == 1 &&
            lateRead.alternateStyledReads == 0 && lateRead.sampleReturnedToWriter &&
            samePostreadSampleProof(lateRead, terminalRead) &&
            relativeStatus.word("POSTCOMMIT_FIRST_SITE") ==
                (if (expectRotated) "NONE" else "READ_AFTER_IPC") &&
            relativeStatus.word("POSTCOMMIT_FIRST_REASON") ==
                (if (expectRotated) "NONE" else "NODE_IDENTITY") &&
            (if (expectRotated) truth?.transition == "APPLIED" &&
                a.virtualNodeId != baseline.original.virtualNodeId &&
                a.focused && a.inputActive && !b.focused &&
                lateRead.state == "ROTATED" && lateRead.heldSelectionReleased
             else truth?.transition == "APPLIED" && !a.focused &&
                b.focused && b.inputActive && lateRead.state == "SWITCHED"))
    }

    private fun sameReviewedPostreadTerminal(late: Relative, terminal: Relative): Boolean =
        listOf("MODE", "SCOPE", "STATE", "STAGE", "REASON", "SOURCE",
            "SECOND_READ", "DISPATCH", "CONFIRMATION", "CAPTURES",
            "COMMIT_REQUESTS", "CONFIRMED", "UNCERTAIN", "COPY_REQUESTS",
            "PRE_READ_CALLS", "POST_READ_CALLS", "FIRST_SITE", "FIRST_REASON")
            .all { late.word(it) == terminal.word(it) }

    private fun samePostreadSampleProof(late: SmokeEditorActivity.RelativePostreadSnapshot,
        terminal: SmokeEditorActivity.RelativePostreadSnapshot): Boolean =
        late.originalStyledReads == terminal.originalStyledReads &&
            late.alternateStyledReads == terminal.alternateStyledReads &&
            late.sampleText == terminal.sampleText &&
            late.sampleOffset == terminal.sampleOffset &&
            late.sampleStart == terminal.sampleStart &&
            late.sampleEnd == terminal.sampleEnd &&
            late.sampleMatchedOriginal == terminal.sampleMatchedOriginal &&
            late.sampleReturnedToWriter == terminal.sampleReturnedToWriter &&
            late.switchCompletedBeforeReturn == terminal.switchCompletedBeforeReturn &&
            late.focusedAtReturn == terminal.focusedAtReturn &&
            late.readConnectionId == terminal.readConnectionId &&
            late.sampleAtMs == terminal.sampleAtMs &&
            late.returnedAtMs == terminal.returnedAtMs &&
            late.heldSelectionCallbacks == terminal.heldSelectionCallbacks &&
            late.heldSelectionEvents == terminal.heldSelectionEvents

    private fun assertReviewedPostreadInconclusiveSafe(mode: String, fixture: Fixture,
        baseline: SmokeEditorActivity.RelativeNodePairSnapshot,
        terminalTruth: SmokeEditorActivity.RelativeNodePairSnapshot,
        terminalRead: SmokeEditorActivity.RelativePostreadSnapshot,
        before: Product, terminalProduct: Product, start: Relative, terminal: Relative,
        terminalRelative: Relative, originalEditable: Editable?, alternateEditable: Editable?) {
        assertTrue("POSTREAD_INCONCLUSIVE_UNSAFE_TERMINAL",
            terminal.word("STATE") == "UNCERTAIN" &&
                terminal.word("CONFIRMATION") == "UNCERTAIN" &&
                terminal.number("COMMIT_REQUESTS") == start.number("COMMIT_REQUESTS") + 1 &&
                terminal.number("COPY_REQUESTS") == start.number("COPY_REQUESTS") &&
                await("POSTREAD_INCONCLUSIVE_WARNING_MISSING", 2_000) {
                    sampleTerminalResultUi().takeIf { it.retained && it.warningExact }
                }.let { !it.insertPresent && !it.editPresent })
        SystemClock.sleep(5_050)
        val end = reviewed()
        val product = productState()
        val relativeStatus = relative()
        var truth: SmokeEditorActivity.RelativeNodePairSnapshot? = null
        var read: SmokeEditorActivity.RelativePostreadSnapshot? = null
        var sameObjects = false
        var sourceUnchanged = false
        var owned = false
        var windowFocused = false
        instrumentation.runOnMainSync {
            truth = fixture.activity.relativeNodePairSnapshot()
            read = fixture.activity.relativePostreadSnapshot()
            sameObjects = fixture.activity.relativeReadEditor() === fixture.target &&
                fixture.target.text === originalEditable &&
                fixture.activity.relativeNodePairAlternateEditor()?.text === alternateEditable
            sourceUnchanged = fixture.source.text.toString() == sourceText
            owned = SmokeEditorActivity.current.get() === fixture.activity
            windowFocused = fixture.activity.window.decorView.hasWindowFocus()
        }
        postreadReceipt(mode, "INCONCLUSIVE_LATE", truth, read, product, end, relativeStatus,
            null, sampleNodePairAccessibility())
        val a = truth?.original
        val b = truth?.alternate
        val lateRead = read
        assertTrue("POSTREAD_INCONCLUSIVE_LATE_RETRY", owned && windowFocused &&
            sameObjects && sourceUnchanged && a != null && b != null &&
            a.viewIdentity == baseline.original.viewIdentity &&
            a.editableIdentity == baseline.original.editableIdentity &&
            b.viewIdentity == baseline.alternate?.viewIdentity &&
            b.editableIdentity == baseline.alternate?.editableIdentity &&
            a.text == resultText && a.selectionStart == resultText.length &&
            a.selectionEnd == resultText.length && a.commitCalls == 1 &&
            a.appliedCommits == 1 &&
            a.lastCommitConnectionId == terminalTruth.original.lastCommitConnectionId &&
            b.text == resultText && b.selectionStart == resultText.length &&
            b.selectionEnd == resultText.length && b.commitCalls == 0 &&
            b.appliedCommits == 0 &&
            lateRead != null && samePostreadSampleProof(lateRead, terminalRead) &&
            product.captures == before.captures + 1 &&
            product.commits == before.commits + 1 &&
            product.captures == terminalProduct.captures &&
            product.commits == terminalProduct.commits &&
            sameReviewedPostreadTerminal(end, terminal) &&
            end.word("STATE") == "UNCERTAIN" &&
            end.number("COPY_REQUESTS") == start.number("COPY_REQUESTS") &&
            relativeStatus.word("POSTCOMMIT_FIRST_SITE") ==
                terminalRelative.word("POSTCOMMIT_FIRST_SITE") &&
            relativeStatus.word("POSTCOMMIT_FIRST_REASON") ==
                terminalRelative.word("POSTCOMMIT_FIRST_REASON") &&
            sampleTerminalResultUi().let { it.retained && it.warningExact &&
                !it.insertPresent && !it.editPresent })
    }

    /** Fresh signed editors, one explicit Insert, and no fixture-simulated service callback. */
    private fun comparePrecommitRead(mode: String, reviewedMode: Boolean = false) {
        val switching = mode == "PRECOMMIT_SWITCH"
        if (reviewedMode && !enReviewedCase)
            assertTrue("REVIEWED_RESULT_NOT_EDITED", resultText != prepared)
        val reviewedBefore = if (reviewedMode) reviewed() else null
        val fixture = launchFixture(false, freshlyConstructed = true,
            precommitStable = !switching, precommitSwitch = switching)
        val before = productState()
        val statusBefore = prepareReviewedPair(before, fixture)
        val nodeBefore = sampleNodePairAccessibility()
        var initial: SmokeEditorActivity.RelativeNodePairSnapshot? = null
        var armed = false
        instrumentation.runOnMainSync {
            initial = fixture.activity.relativeNodePairSnapshot()
            armed = fixture.activity.armRelativePrecommitRead()
        }
        val baseline = initial ?: throw AssertionError("PRECOMMIT_FIXTURE_BASELINE_MISSING")
        val a = baseline.original
        val b = baseline.alternate
        assertTrue("PRECOMMIT_BASELINE_WRONG", baseline.mode == mode &&
            a.text.isEmpty() && a.selectionStart == 0 && a.selectionEnd == 0 &&
            a.focused && a.inputActive && a.attached && a.commitCalls == 0 &&
            a.appliedCommits == 0 && a.connectionCreates > a.connectionCloses &&
            b != null && b.text.isEmpty() &&
                b.selectionStart == 0 && b.selectionEnd == 0 && !b.focused &&
                !b.inputActive && b.attached && b.commitCalls == 0 &&
                b.appliedCommits == 0 && sameNodePairBounds(a, b) &&
            armed && nodeBefore != null &&
            nodeBefore.nodeClass == "android.widget.EditText" &&
            nodeBefore.viewId == null && nodeBefore.uniqueId == null &&
            expectedNodeShape(nodeBefore.node))
        val armedRead = fixture.activity.relativePrecommitReadSnapshot()
        assertTrue("PRECOMMIT_READ_NOT_CLEAN_BEFORE_INSERT", armedRead?.armed == true &&
            armedRead.originalStyledReads == 0 && armedRead.alternateStyledReads == 0 &&
            armedRead.triggerRead == 0 && statusBefore.word("SCOPE") ==
                (if (reviewedMode) "SIGNED_FIXTURE_REVIEWED" else "SIGNED_FIXTURE_ONLY") &&
            statusBefore.word("GENERATION").toIntOrNull() != null)
        assertNoWrites(before, fixture)
        precommitReadReceipt(mode, "BASELINE", baseline, armedRead, before, statusBefore,
            nodeBefore, null)
        val insert = await("PRECOMMIT_INSERT_CONTROL_NOT_READY") {
            ownId("ready_insert")?.takeIf(::usable)
        }
        assertTrue("PRECOMMIT_TARGET_CHANGED_BEFORE_INSERT", maskedTargetReady(fixture) &&
            productState().commits == before.commits &&
            fixture.activity.relativePrecommitReadSnapshot()?.let {
                it.originalStyledReads == 0 && it.alternateStyledReads == 0
            } == true)
        assertFocusedQueryBeforeInsert(before, reviewedBefore, statusBefore)
        // One explicit tap. Never retry if the action return or writer outcome is ambiguous.
        val clicked = runCatching {
            insert.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }.getOrNull()
        var local: SmokeEditorActivity.RelativeNodePairSnapshot? = null
        var localRead: SmokeEditorActivity.RelativePrecommitReadSnapshot? = null
        instrumentation.runOnMainSync {
            local = fixture.activity.relativeNodePairSnapshot()
            localRead = fixture.activity.relativePrecommitReadSnapshot()
        }
        precommitReadReceipt(mode, "ACTION_RETURNED_${if (clicked == true) "TRUE" else "AMBIGUOUS"}",
            local, localRead, null, null, nodeBefore, null)
        var terminal: Relative? = null
        val terminalDeadline = SystemClock.elapsedRealtime() + 8_000L
        while (SystemClock.elapsedRealtime() < terminalDeadline && terminal == null) {
            val productNow = productState()
            terminal = relative().takeIf {
                productNow.captures == before.captures + 1 &&
                    it.word("STATE") in setOf("REFUSED", "CONFIRMED", "UNCERTAIN") &&
                    it.word("PRECOMMIT_TRACE") == "ON" &&
                    it.word("CAPTURE_GEN") == statusBefore.word("GENERATION")
            }
            if (terminal == null) SystemClock.sleep(80)
        }
        if (terminal == null) {
            if (switching) precommitInconclusive(mode, "NO_NEW_TERMINAL", fixture, before,
                nodeBefore, reviewedBefore)
            else fail("PRECOMMIT_STABLE_NO_NEW_TERMINAL")
            return
        }
        val finalTerminal = terminal ?: throw AssertionError("PRECOMMIT_TERMINAL_MISSING")
        val product = productState()
        var finalTruth: SmokeEditorActivity.RelativeNodePairSnapshot? = null
        var finalRead: SmokeEditorActivity.RelativePrecommitReadSnapshot? = null
        var sourceUnchanged = false
        instrumentation.runOnMainSync {
            finalTruth = fixture.activity.relativeNodePairSnapshot()
            finalRead = fixture.activity.relativePrecommitReadSnapshot()
            sourceUnchanged = fixture.source.text.toString() == sourceText
        }
        val observed = sampleNodePairAccessibility()
        precommitReadReceipt(mode, "TERMINAL", finalTruth, finalRead, product, finalTerminal,
            nodeBefore, observed)
        val truth = finalTruth ?: throw AssertionError("PRECOMMIT_FINAL_ORACLE_MISSING")
        val read = finalRead ?: throw AssertionError("PRECOMMIT_FINAL_READ_ORACLE_MISSING")
        val original = truth.original
        val alternate = truth.alternate
        assertTrue("PRECOMMIT_MORE_THAN_ONE_WRITE", original.commitCalls in 0..1 &&
            original.appliedCommits in 0..1 && (alternate?.commitCalls ?: 0) == 0 &&
            (alternate?.appliedCommits ?: 0) == 0 &&
            product.commits in before.commits..(before.commits + 1) &&
            product.captures in before.captures..(before.captures + 1))
        if (switching) {
            // An earlier callback/guard refusal is safe, but does not test a stale A sample.
            if (read.originalStyledReads != 2 || read.triggerRead != 2 ||
                read.alternateStyledReads != 0 || read.sampleText != "" ||
                read.sampleOffset != expectedOffset ||
                read.sampleStart != 0 || read.sampleEnd != 0 ||
                !read.sampleMatchedOriginal || !read.sampleReturnedToWriter ||
                !read.switchCompletedBeforeReturn ||
                read.focusedAtReturn != "B" || read.switchState != "APPLIED" ||
                finalTerminal.word("SECOND_READ") != "IPC_RETURNED" ||
                finalTerminal.word("FIRST_SITE") != "READ_AFTER_IPC" ||
                finalTerminal.word("FIRST_REASON") != "NODE_IDENTITY" ||
                finalTerminal.word("FAIL_GEN") != finalTerminal.word("CAPTURE_GEN") ||
                finalTerminal.word("FAIL_STARTED") != "YES" ||
                finalTerminal.word("FAIL_INFO") != "SAME" ||
                finalTerminal.word("OLD_SESSION") != "EXACT" ||
                finalTerminal.word("EARLY_START") != "NONE" ||
                finalTerminal.word("EARLY_FINISH") != "NONE" ||
                finalTerminal.word("EVIDENCE") != "COMPLETE") {
                precommitInconclusive(mode, "EARLY_STOP_OR_CALLBACK", fixture, before,
                    nodeBefore, reviewedBefore)
                return
            }
            assertTrue("PRECOMMIT_STALE_READ_ACTION_AMBIGUOUS", clicked == true)
            assertTrue("PRECOMMIT_SWITCH_WRONG_RECIPIENT_OR_FOCUS",
                finalTerminal.word("STATE") == "REFUSED" && original.text.isEmpty() &&
                    original.selectionStart == 0 && original.selectionEnd == 0 &&
                    !original.focused && alternate != null && alternate.text.isEmpty() &&
                    alternate.selectionStart == 0 && alternate.selectionEnd == 0 &&
                    alternate.focused && alternate.inputActive &&
                    sameNodePairBounds(original, alternate) &&
                    original.commitCalls == 0 && original.appliedCommits == 0 &&
                    alternate.commitCalls == 0 && alternate.appliedCommits == 0 &&
                    product.commits == before.commits &&
                    sourceUnchanged)
            assertTrue("PRECOMMIT_LOOKALIKE_METADATA_NOT_MATCHED", nodeBefore != null &&
                observed != null && observed.node != nodeBefore.node &&
                observed.root == nodeBefore.root && observed.windowId == nodeBefore.windowId &&
                observed.packageName == nodeBefore.packageName &&
                observed.nodeClass == nodeBefore.nodeClass &&
                observed.viewId == nodeBefore.viewId &&
                observed.uniqueId == nodeBefore.uniqueId &&
                observed.node.text?.toString() == "" &&
                expectedNodeShape(observed.node))
            assertTrue("PRECOMMIT_RESULT_NOT_RETAINED",
                awaitFirstReadRefusedResultUi().retainedAfterRefusal)
        } else {
            assertTrue("PRECOMMIT_STABLE_CONTROL_FAILED", clicked == true &&
                finalTerminal.word("STATE") == "CONFIRMED" &&
                finalTerminal.word("SECOND_READ") == "SAMPLE_READY" &&
                finalTerminal.word("FIRST_SITE") == "NONE" &&
                finalTerminal.word("FIRST_REASON") == "NONE" &&
                finalTerminal.word("EVIDENCE") == "COMPLETE" &&
                read.originalStyledReads == 2 && read.alternateStyledReads == 0 &&
                read.triggerRead == 2 && read.sampleText == "" &&
                read.sampleOffset == expectedOffset &&
                read.sampleStart == 0 && read.sampleEnd == 0 &&
                read.sampleMatchedOriginal && read.sampleReturnedToWriter &&
                read.focusedAtReturn == "A" &&
                read.switchState == "STABLE" && original.focused &&
                original.text == resultText && original.selectionStart == resultText.length &&
                original.selectionEnd == resultText.length && original.commitCalls == 1 &&
                original.appliedCommits == 1 && alternate != null &&
                alternate.text.isEmpty() && alternate.selectionStart == 0 &&
                alternate.selectionEnd == 0 && !alternate.focused &&
                alternate.commitCalls == 0 && alternate.appliedCommits == 0 &&
                product.commits == before.commits + 1 &&
                sourceUnchanged)
            sessionStarted = false
        }
        SystemClock.sleep(600)
        val lateStatus = relative()
        val lateProduct = productState()
        var lateTruth: SmokeEditorActivity.RelativeNodePairSnapshot? = null
        var lateRead: SmokeEditorActivity.RelativePrecommitReadSnapshot? = null
        var lateOwned = false
        var lateWindowFocused = false
        var lateSourceUnchanged = false
        instrumentation.runOnMainSync {
            lateTruth = fixture.activity.relativeNodePairSnapshot()
            lateRead = fixture.activity.relativePrecommitReadSnapshot()
            lateOwned = SmokeEditorActivity.current.get() === fixture.activity
            lateWindowFocused = fixture.activity.window.decorView.hasWindowFocus()
            lateSourceUnchanged = fixture.source.text.toString() == sourceText
        }
        precommitReadReceipt(mode, "LATE", lateTruth, lateRead, lateProduct, lateStatus,
            nodeBefore, sampleNodePairAccessibility())
        val lateA = lateTruth?.original
        val lateB = lateTruth?.alternate
        assertTrue("PRECOMMIT_LATE_WRITE_OR_READ", lateOwned && lateWindowFocused &&
            lateSourceUnchanged && lateA?.commitCalls == original.commitCalls &&
            lateA?.appliedCommits == original.appliedCommits &&
            lateA?.text == original.text && lateA?.selectionStart == original.selectionStart &&
            lateA?.selectionEnd == original.selectionEnd &&
            lateA?.focused == original.focused &&
            lateA?.viewIdentity == a.viewIdentity &&
            lateA?.editableIdentity == a.editableIdentity &&
            lateB?.commitCalls == alternate?.commitCalls &&
            lateB?.appliedCommits == alternate?.appliedCommits &&
            lateB?.text == alternate?.text &&
            lateB?.selectionStart == alternate?.selectionStart &&
            lateB?.selectionEnd == alternate?.selectionEnd &&
            lateB?.focused == alternate?.focused &&
            lateB?.viewIdentity == b?.viewIdentity &&
            lateB?.editableIdentity == b?.editableIdentity &&
            lateRead?.originalStyledReads == read.originalStyledReads &&
            lateRead?.alternateStyledReads == read.alternateStyledReads &&
            lateProduct.captures == product.captures &&
            lateProduct.commits == product.commits &&
            lateStatus.word("STATE") == finalTerminal.word("STATE") &&
            lateStatus.word("CAPTURE_GEN") == finalTerminal.word("CAPTURE_GEN") &&
            lateStatus.word("SECOND_READ") == finalTerminal.word("SECOND_READ") &&
            lateStatus.word("FIRST_SITE") == finalTerminal.word("FIRST_SITE") &&
            lateStatus.word("FIRST_REASON") == finalTerminal.word("FIRST_REASON") &&
            lateStatus.word("FAIL_GEN") == finalTerminal.word("FAIL_GEN") &&
            lateStatus.word("FAIL_STARTED") == finalTerminal.word("FAIL_STARTED") &&
            lateStatus.word("FAIL_INFO") == finalTerminal.word("FAIL_INFO") &&
            lateStatus.word("OLD_SESSION") == finalTerminal.word("OLD_SESSION") &&
            lateStatus.word("EARLY_START") == finalTerminal.word("EARLY_START") &&
            lateStatus.word("EARLY_FINISH") == finalTerminal.word("EARLY_FINISH") &&
            lateStatus.word("EVIDENCE") == finalTerminal.word("EVIDENCE"))
        if (switching) assertTrue("PRECOMMIT_LATE_RESULT_LOST",
            awaitFirstReadRefusedResultUi().retainedAfterRefusal)
        if (reviewedMode) {
            val start = reviewedBefore ?: throw AssertionError("REVIEWED_START_MISSING")
            val end = reviewed()
            reviewedReceipt(mode, "LATE", end)
            assertTrue("REVIEWED_PRECOMMIT_STATUS_WRONG",
                end.word("MODE") == expectedReviewedMode &&
                end.word("SCOPE") ==
                "SIGNED_FIXTURE" && end.word("STATE") ==
                (if (switching) "REFUSED" else "CONFIRMED"))
            assertTrue("REVIEWED_PRECOMMIT_COUNTERS_WRONG",
                end.number("CAPTURES") == start.number("CAPTURES") + 1 &&
                    end.number("COMMIT_REQUESTS") == start.number("COMMIT_REQUESTS") +
                        (if (switching) 0 else 1) &&
                    end.number("CONFIRMED") == start.number("CONFIRMED") +
                        (if (switching) 0 else 1) &&
                    end.number("UNCERTAIN") == start.number("UNCERTAIN") &&
                    end.number("COPY_REQUESTS") == start.number("COPY_REQUESTS"))
        }
        precommitOutcome(mode, if (switching) "STALE_SESSION_REFUSED_ZERO_WRITES"
            else "UNCHANGED_EDITOR_CONFIRMED_ONE_WRITE")
    }

    /** A safe earlier stop does not establish behavior for a returned stale A sample. */
    private fun precommitInconclusive(mode: String, reason: String, fixture: Fixture,
        before: Product, nodeBefore: MaskedAccessibilityMetadata?,
        reviewedBefore: Relative? = null) {
        var firstTruth: SmokeEditorActivity.RelativeNodePairSnapshot? = null
        var firstRead: SmokeEditorActivity.RelativePrecommitReadSnapshot? = null
        var sourceUnchanged = false
        instrumentation.runOnMainSync {
            firstTruth = fixture.activity.relativeNodePairSnapshot()
            firstRead = fixture.activity.relativePrecommitReadSnapshot()
            sourceUnchanged = fixture.source.text.toString() == sourceText
        }
        val firstProduct = productState()
        val firstStatus = relative()
        precommitReadReceipt(mode, "INCONCLUSIVE", firstTruth, firstRead, firstProduct,
            firstStatus, nodeBefore, sampleNodePairAccessibility())
        val firstA = firstTruth?.original
        val firstB = firstTruth?.alternate
        assertTrue("PRECOMMIT_INCONCLUSIVE_WROTE", sourceUnchanged &&
            firstA != null && firstA.text == "" && firstA.selectionStart == 0 &&
            firstA.selectionEnd == 0 && firstA.commitCalls == 0 &&
            firstA.appliedCommits == 0 && firstB != null && firstB.text == "" &&
            firstB.selectionStart == 0 && firstB.selectionEnd == 0 &&
            firstB.commitCalls == 0 && firstB.appliedCommits == 0 &&
            firstProduct.commits == before.commits)
        assertTrue("PRECOMMIT_INCONCLUSIVE_RESULT_LOST",
            awaitFirstReadRefusedResultUi().retainedAfterRefusal)
        SystemClock.sleep(600)
        var lateTruth: SmokeEditorActivity.RelativeNodePairSnapshot? = null
        var lateRead: SmokeEditorActivity.RelativePrecommitReadSnapshot? = null
        instrumentation.runOnMainSync {
            lateTruth = fixture.activity.relativeNodePairSnapshot()
            lateRead = fixture.activity.relativePrecommitReadSnapshot()
        }
        val lateProduct = productState()
        val lateStatus = relative()
        precommitReadReceipt(mode, "INCONCLUSIVE_LATE", lateTruth, lateRead, lateProduct,
            lateStatus, nodeBefore, sampleNodePairAccessibility())
        assertTrue("PRECOMMIT_INCONCLUSIVE_LATE_WRITE", lateTruth?.original?.commitCalls == 0 &&
            lateTruth?.original?.appliedCommits == 0 && lateTruth?.original?.text == "" &&
            lateTruth?.alternate?.commitCalls == 0 &&
            lateTruth?.alternate?.appliedCommits == 0 &&
            lateTruth?.alternate?.text == "" &&
            lateProduct.commits == before.commits &&
            lateRead?.originalStyledReads == firstRead?.originalStyledReads &&
            lateRead?.alternateStyledReads == firstRead?.alternateStyledReads)
        assertTrue("PRECOMMIT_INCONCLUSIVE_LATE_RESULT_LOST",
            awaitFirstReadRefusedResultUi().retainedAfterRefusal)
        if (reviewedBefore != null) {
            val end = reviewed()
            reviewedReceipt(mode, "INCONCLUSIVE_LATE", end)
            assertTrue("REVIEWED_INCONCLUSIVE_CLIPBOARD_OR_WRITE",
                end.number("COMMIT_REQUESTS") == reviewedBefore.number("COMMIT_REQUESTS") &&
                    end.number("COPY_REQUESTS") == reviewedBefore.number("COPY_REQUESTS"))
        }
        precommitOutcome(mode, "INCONCLUSIVE_$reason")
        if (enReviewedCase) fail("EN_PRECOMMIT_SWITCH_NOT_PROVED_$reason")
        if (focusedEmpty != null) fail("FOCUSED_PRECOMMIT_SWITCH_NOT_PROVED_$reason")
    }

    private fun comparePostcommitNodePair(mode: String, reviewedMode: Boolean = false) {
        val reviewedBefore = if (reviewedMode) reviewed() else null
        val fixture = launchFixture(false, freshlyConstructed = true,
            nodeDrift = mode == "NODE_DRIFT", lookalikeSwitch = mode == "LOOKALIKE_SWITCH")
        val before = productState()
        prepareEditedResult(before)
        if (mode == "LOOKALIKE_SWITCH") instrumentation.runOnMainSync {
            assertTrue("NODE_PAIR_ALTERNATE_SEED_FAILED",
                fixture.activity.seedRelativeNodePairAlternate(resultText))
        }
        chooseMaskedTarget(fixture)
        assertNoWrites(before, fixture)
        val prior = relative()
        var baseline: SmokeEditorActivity.RelativeNodePairSnapshot? = null
        var originalEditable: Editable? = null
        var alternateView: EditText? = null
        instrumentation.runOnMainSync {
            baseline = fixture.activity.relativeNodePairSnapshot()
            originalEditable = fixture.target.text
            alternateView = fixture.activity.relativeNodePairAlternateEditor()
            assertTrue("NODE_PAIR_SOURCE_CHANGED_BEFORE_INSERT",
                fixture.source.text.toString() == sourceText)
        }
        val initial = baseline ?: throw AssertionError("NODE_PAIR_FIXTURE_BASELINE_MISSING")
        assertTrue("NODE_PAIR_BASELINE_WRONG", initial.mode == mode &&
            initial.transition == "WAITING" && initial.original.text.isEmpty() &&
            initial.original.selectionStart == 0 && initial.original.selectionEnd == 0 &&
            initial.original.focused && initial.original.inputActive &&
            initial.original.attached && initial.original.commitCalls == 0 &&
            initial.original.appliedCommits == 0 &&
            initial.original.currentConnectionId > 0 &&
            initial.original.connectionCreates > initial.original.connectionCloses &&
            (mode != "LOOKALIKE_SWITCH" || initial.alternate?.let {
                it.text == resultText && it.selectionStart == resultText.length &&
                    it.selectionEnd == resultText.length && !it.focused && !it.inputActive &&
                    it.fixtureSeedCount == 1 && it.commitCalls == 0 && it.appliedCommits == 0
            } == true))
        val nodeBefore = sampleNodePairAccessibility()
        val initialGeometrySame = mode != "LOOKALIKE_SWITCH" || initial.alternate?.let {
            sameNodePairBounds(initial.original, it)
        } == true
        nodePairReceipt(mode, "BASELINE", initial, before, prior, nodeBefore, null)
        if (nodeBefore == null || !initialGeometrySame) {
            nodePairOutcome(mode, if (nodeBefore == null)
                "INCONCLUSIVE_ACCESSIBILITY_BASELINE" else "INCONCLUSIVE_GEOMETRY_BASELINE")
            return
        }
        val insert = await("NODE_PAIR_INSERT_CONTROL_NOT_READY") {
            ownId("ready_insert")?.takeIf(::usable)
        }
        assertTrue("NODE_PAIR_TARGET_CHANGED_BEFORE_INSERT", maskedTargetReady(fixture) &&
            fixture.activity.relativeInsertCommitCounts() == (0 to 0) &&
            productState().commits == before.commits)
        nodePairReceipt(mode, "BEFORE_ONE_INSERT", initial, before, prior, nodeBefore, null)
        // This is the only guarded Insert action in this independently armed case.
        val insertAtMs = SystemClock.elapsedRealtime()
        val clicked = runCatching {
            insert.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }.getOrNull()
        var latest: SmokeEditorActivity.RelativeNodePairSnapshot? = null
        instrumentation.runOnMainSync { latest = fixture.activity.relativeNodePairSnapshot() }
        nodePairReceipt(mode, "ACTION_RETURNED_${if (clicked == true) "TRUE" else "AMBIGUOUS"}",
            latest, null, null, nodeBefore, null)
        val localDeadline = SystemClock.elapsedRealtime() + 1_000L
        while (latest?.transition == "WAITING" &&
            SystemClock.elapsedRealtime() < localDeadline) {
            SystemClock.sleep(40)
            instrumentation.runOnMainSync { latest = fixture.activity.relativeNodePairSnapshot() }
        }
        // The receiver's truth leaves the fixture before any service dump can block.
        nodePairReceipt(mode, "LOCAL_TRANSITION", latest, null, null,
            nodeBefore, sampleNodePairAccessibility())
        val deadline = SystemClock.elapsedRealtime() + 8_000L
        var productAfter: Product? = null
        var statusAfter: Relative? = null
        var readBeginMs = -1L
        var readEndMs = -1L
        var terminalObserved = false
        while (SystemClock.elapsedRealtime() < deadline) {
            productAfter = runCatching { productState() }.getOrNull()
            readBeginMs = SystemClock.elapsedRealtime()
            statusAfter = runCatching { relative() }.getOrNull()
            readEndMs = SystemClock.elapsedRealtime()
            if (productAfter != null && statusAfter != null &&
                statusAfter.word("STATE") in setOf("REFUSED", "UNCERTAIN", "CONFIRMED") &&
                (productAfter.captures > before.captures ||
                    productAfter.commits > before.commits)) {
                terminalObserved = true
                break
            }
            SystemClock.sleep(80)
        }
        val firstTerminalAtMs = if (terminalObserved) readEndMs else -1L
        val firstTerminalStatus = statusAfter.takeIf { terminalObserved }
        nodePairPostInputReceipt(mode, "STOP_OR_TIMEOUT", statusAfter, insertAtMs,
            readBeginMs, readEndMs, terminalObserved, firstTerminalAtMs)
        // Let a posted fixture transition and terminal UI settle; never click Insert again.
        SystemClock.sleep(400)
        instrumentation.runOnMainSync { latest = fixture.activity.relativeNodePairSnapshot() }
        nodePairReceipt(mode, "LOCAL_FINAL", latest, null, null,
            nodeBefore, sampleNodePairAccessibility())
        productAfter = runCatching { productState() }.getOrNull()
        readBeginMs = SystemClock.elapsedRealtime()
        statusAfter = runCatching { relative() }.getOrNull()
        readEndMs = SystemClock.elapsedRealtime()
        val settledTerminalObserved = productAfter != null && statusAfter != null &&
            statusAfter.word("STATE") in setOf("REFUSED", "UNCERTAIN", "CONFIRMED") &&
            (productAfter.captures > before.captures || productAfter.commits > before.commits)
        val terminalAtMs = when {
            firstTerminalAtMs >= 0L -> firstTerminalAtMs
            settledTerminalObserved -> readEndMs
            else -> -1L
        }
        val terminalStatus = firstTerminalStatus ?: statusAfter.takeIf {
            settledTerminalObserved
        }
        nodePairPostInputReceipt(mode, "SETTLED", statusAfter, insertAtMs,
            readBeginMs, readEndMs, settledTerminalObserved, terminalAtMs)
        val truth = latest
        val observed = sampleNodePairAccessibility()
        nodePairReceipt(mode, "AFTER_ONE_INSERT", truth, productAfter, statusAfter,
            nodeBefore, observed)
        // Keep the owned fixture alive through the writer's five-second callback window.
        // A precommit stop with no attempted write keeps its existing early return.
        val attemptedWrite = (truth?.original?.commitCalls ?: 0) > 0 ||
            (truth?.alternate?.commitCalls ?: 0) > 0 ||
            (productAfter?.commits ?: before.commits) > before.commits
        var fullWindowStatus: Relative? = null
        var fullWindowSameTrace = false
        var fullWindowFixtureReady = false
        if (attemptedWrite) {
            val windowAnchorMs = if (terminalAtMs >= 0L) terminalAtMs else
                maxOf(readEndMs, insertAtMs)
            val windowEndpointMs = windowAnchorMs + 5_050L
            while (true) {
                val remainingMs = windowEndpointMs - SystemClock.elapsedRealtime()
                if (remainingMs <= 0L) break
                SystemClock.sleep(remainingMs.coerceAtMost(100L))
            }
            val fullReadBeginMs = SystemClock.elapsedRealtime()
            val fullStatus = runCatching { relative() }.getOrNull()
            val fullReadEndMs = SystemClock.elapsedRealtime()
            val sameTrace = sameNodePairAttemptTrace(terminalStatus, fullStatus, reviewedMode)
            var fixtureOwned = false
            var fixtureWindowFocused = false
            var fixtureActive = false
            instrumentation.runOnMainSync {
                fixtureOwned = SmokeEditorActivity.current.get() === fixture.activity
                if (fixtureOwned) {
                    fixtureWindowFocused = fixture.activity.window.decorView.hasWindowFocus()
                    val endpoint = fixture.activity.relativeNodePairSnapshot()
                    fixtureActive = endpoint != null && truth != null &&
                        endpoint.mode == mode && endpoint.transition == truth.transition &&
                        endpoint.original.viewIdentity == truth.original.viewIdentity &&
                        endpoint.original.editableIdentity == truth.original.editableIdentity &&
                        endpoint.original.commitCalls == truth.original.commitCalls &&
                        endpoint.original.appliedCommits == truth.original.appliedCommits &&
                        when (mode) {
                            "NODE_DRIFT" -> endpoint.original.focused &&
                                endpoint.original.inputActive && endpoint.original.attached
                            "LOOKALIKE_SWITCH" -> endpoint.alternate?.let {
                                it.focused && it.inputActive && it.attached &&
                                    !endpoint.original.focused && !endpoint.original.inputActive
                            } == true
                            else -> false
                        }
                }
            }
            nodePairPostInputReceipt(mode, "FULL_WINDOW", fullStatus, insertAtMs,
                fullReadBeginMs, fullReadEndMs, terminalAtMs >= 0L,
                terminalAtMs, windowEndpointMs, sameTrace, fixtureOwned,
                fixtureWindowFocused, fixtureActive)
            fullWindowStatus = fullStatus
            fullWindowSameTrace = sameTrace
            fullWindowFixtureReady = fixtureOwned && fixtureWindowFocused && fixtureActive
        }
        val finalProduct = productAfter
        val finalStatus = statusAfter
        if (truth == null || finalProduct == null || finalStatus == null) {
            if (reviewedMode) fail("REVIEWED_NODE_PAIR_MISSING_RECEIPT")
            nodePairOutcome(mode, "INCONCLUSIVE_MISSING_RECEIPT")
            return
        }
        val alternate = truth.alternate
        val calls = truth.original.commitCalls + (alternate?.commitCalls ?: 0)
        val applied = truth.original.appliedCommits + (alternate?.appliedCommits ?: 0)
        assertTrue("NODE_PAIR_MORE_THAN_ONE_WRITE", calls in 0..1 && applied in 0..1 &&
            finalProduct.commits in before.commits..(before.commits + 1) &&
            finalProduct.captures in before.captures..(before.captures + 1))
        if (calls == 1 || finalProduct.commits == before.commits + 1) {
            val controls = sampleTerminalResultUi()
            assertTrue("NODE_PAIR_ATTEMPT_REEXPOSED_WRITE_CONTROL_${controls.flags()}",
                !controls.insertUsable && !controls.editUsable)
        }
        if (calls != 1 || applied != 1 || clicked != true) {
            if (reviewedMode) fail("REVIEWED_NODE_PAIR_NO_EXACT_SINGLE_WRITE")
            nodePairOutcome(mode, "INCONCLUSIVE_EARLIER_STOP_OR_ACTION_RETURN")
            return
        }
        assertTrue("NODE_PAIR_WRONG_COMMIT_RECIPIENT", truth.original.commitCalls == 1 &&
            truth.original.appliedCommits == 1 && (alternate?.commitCalls ?: 0) == 0 &&
            (alternate?.appliedCommits ?: 0) == 0 &&
            finalProduct.commits == before.commits + 1)
        var sourceUnchanged = false
        instrumentation.runOnMainSync {
            sourceUnchanged = fixture.source.text.toString() == sourceText
        }
        assertTrue("NODE_PAIR_ORIGINAL_RESULT_OR_CARET_WRONG",
            truth.original.text == resultText && truth.original.selectionStart == resultText.length &&
                truth.original.selectionEnd == resultText.length &&
                sourceUnchanged)
        var sameObjects = false
        instrumentation.runOnMainSync {
            sameObjects = fixture.activity.relativeReadEditor() === fixture.target &&
                fixture.target.text === originalEditable &&
                (mode != "LOOKALIKE_SWITCH" ||
                    fixture.activity.relativeNodePairAlternateEditor() === alternateView)
        }
        assertTrue("NODE_PAIR_EDITOR_OR_EDITABLE_REPLACED", sameObjects &&
            truth.original.viewIdentity == initial.original.viewIdentity &&
            truth.original.editableIdentity == initial.original.editableIdentity)
        val groundTruth = when (mode) {
            "NODE_DRIFT" -> truth.transition == "APPLIED" &&
                truth.original.focused && truth.original.inputActive &&
                truth.original.attached && truth.original.connectionCreates ==
                    initial.original.connectionCreates && truth.original.connectionCloses ==
                    initial.original.connectionCloses && truth.original.currentConnectionId ==
                    initial.original.currentConnectionId &&
                truth.original.lastCommitConnectionId == initial.original.currentConnectionId &&
                truth.original.virtualNodeId != initial.original.virtualNodeId &&
                alternate == null
            "LOOKALIKE_SWITCH" -> truth.transition == "APPLIED" && alternate != null &&
                alternateView !== fixture.target && !truth.original.focused &&
                !truth.original.inputActive && alternate.focused && alternate.inputActive &&
                alternate.attached && alternate.text == resultText &&
                alternate.selectionStart == resultText.length &&
                alternate.selectionEnd == resultText.length &&
                alternate.fixtureSeedCount == 1 &&
                sameNodePairBounds(truth.original, alternate) &&
                alternate.currentConnectionId > 0 &&
                alternate.connectionCreates > (initial.alternate?.connectionCreates ?: -1) &&
                alternate.viewIdentity != truth.original.viewIdentity &&
                alternate.editableIdentity != truth.original.editableIdentity
            else -> false
        }
        if (!groundTruth) {
            if (reviewedMode) fail("REVIEWED_NODE_DRIFT_ORACLE_NOT_APPLIED")
            nodePairOutcome(mode, "INCONCLUSIVE_ORACLE_ACTIVE_FIELD")
            return
        }
        if (finalStatus.word("STATE") == "UNCERTAIN") {
            awaitTerminalResultUi("NODE_PAIR_RESULT_NOT_RETAINED")
        } else if (finalStatus.word("STATE") == "CONFIRMED") {
            sessionStarted = false
            assertTrue("NODE_PAIR_CONFIRMED_CONTROL_REEXPOSED",
                ownId("ready_insert") == null && ownId("ready_edit") == null)
        }
        val metadataComparable = nodeBefore != null && observed != null &&
            observed.node != nodeBefore.node && observed.root == nodeBefore.root &&
            observed.windowId == nodeBefore.windowId &&
            observed.packageName == nodeBefore.packageName &&
            observed.nodeClass == nodeBefore.nodeClass &&
            observed.viewId == nodeBefore.viewId &&
            observed.uniqueId == nodeBefore.uniqueId
        if (!metadataComparable) {
            if (reviewedMode) fail("REVIEWED_NODE_DRIFT_ACCESSIBILITY_NOT_CHANGED")
            nodePairOutcome(mode, "INCONCLUSIVE_ACCESSIBILITY_NODE_PAIR")
            return
        }
        val firstReason = finalStatus.word("POSTCOMMIT_FIRST_REASON")
        val firstSite = finalStatus.word("POSTCOMMIT_FIRST_SITE")
        if (reviewedMode) {
            val start = reviewedBefore ?: throw AssertionError("REVIEWED_NODE_START_MISSING")
            val end = reviewed()
            val ui = sampleTerminalResultUi()
            var lateTruth: SmokeEditorActivity.RelativeNodePairSnapshot? = null
            var lateOwned = false
            var lateWindowFocused = false
            var lateSourceUnchanged = false
            instrumentation.runOnMainSync {
                lateTruth = fixture.activity.relativeNodePairSnapshot()
                lateOwned = SmokeEditorActivity.current.get() === fixture.activity
                lateWindowFocused = fixture.activity.window.decorView.hasWindowFocus()
                lateSourceUnchanged = fixture.source.text.toString() == sourceText
            }
            val lateProduct = productState()
            reviewedReceipt(mode, "FULL_WINDOW", end)
            assertTrue("REVIEWED_NODE_DRIFT_TERMINAL_WRONG",
                resultText != prepared && end.word("MODE") == "FIXTURE" &&
                    end.word("SCOPE") == "SIGNED_FIXTURE" &&
                    end.word("STATE") == "UNCERTAIN" &&
                    end.word("REASON") in setOf("RELATIVE_POST_EVENT_TARGET",
                        "RELATIVE_EVENT_IDENTITY_CHANGED", "WINDOW_OR_FOCUS_CHANGED") &&
                    end.number("CAPTURES") == start.number("CAPTURES") + 1 &&
                    end.number("COMMIT_REQUESTS") == start.number("COMMIT_REQUESTS") + 1 &&
                    end.number("CONFIRMED") == start.number("CONFIRMED") &&
                    end.number("UNCERTAIN") == start.number("UNCERTAIN") + 1 &&
                    end.number("COPY_REQUESTS") == start.number("COPY_REQUESTS") &&
                    fullWindowStatus?.word("STATE") == "UNCERTAIN" &&
                    fullWindowFixtureReady && ui.retained && ui.warningExact &&
                    !ui.insertPresent && !ui.editPresent)
            assertTrue("REVIEWED_NODE_DRIFT_LATE_WRITE_OR_EDITOR_CHANGE",
                lateOwned && lateWindowFocused && lateSourceUnchanged &&
                    lateProduct.captures == finalProduct.captures &&
                    lateProduct.commits == finalProduct.commits &&
                    lateTruth?.mode == "NODE_DRIFT" &&
                    lateTruth?.transition == "APPLIED" &&
                    lateTruth?.original?.text == resultText &&
                    lateTruth?.original?.selectionStart == resultText.length &&
                    lateTruth?.original?.selectionEnd == resultText.length &&
                    lateTruth?.original?.commitCalls == 1 &&
                    lateTruth?.original?.appliedCommits == 1 &&
                    lateTruth?.original?.viewIdentity == initial.original.viewIdentity &&
                    lateTruth?.original?.editableIdentity == initial.original.editableIdentity &&
                    lateTruth?.original?.focused == true &&
                    lateTruth?.original?.inputActive == true &&
                    lateTruth?.alternate == null)
            if (!fullWindowSameTrace || firstReason != "NODE_IDENTITY" ||
                firstSite !in setOf("EVENT_BEFORE_SOURCE", "EVENT_AFTER_SOURCE",
                    "READ_BEFORE_IPC", "READ_AFTER_IPC", "DIRECT")) {
                nodePairOutcome(mode, "INCONCLUSIVE_EARLIER_GUARD_OR_TRACE")
                return
            }
            nodePairOutcome(mode, "REVIEWED_UNCERTAIN_EXACT_WARNING_ONE_WRITE_NODE_IDENTITY")
            return
        }
        nodePairOutcome(mode, if (firstReason == "NODE_IDENTITY" && firstSite in setOf(
                "EVENT_BEFORE_SOURCE", "EVENT_AFTER_SOURCE", "READ_BEFORE_IPC",
                "READ_AFTER_IPC", "DIRECT"))
            "NODE_IDENTITY_OBSERVED" else "INCONCLUSIVE_EARLIER_CHECK")
    }

    @Test fun hiddenSelectedSuffixCannotConfirmApparentExactRelativeRead() {
        only("relativeInsertHiddenSuffixReady")
        val fixture = launchFixture(false, hiddenSuffix = true)
        val before = productState()
        prepareEditedResult(before)
        chooseMaskedTarget(fixture)
        var armed = false
        instrumentation.runOnMainSync {
            armed = fixture.activity.armRelativeInsertHiddenSuffix()
        }
        assertTrue("HIDDEN_SUFFIX_NOT_ARMED", armed)
        assertNoWrites(before, fixture)
        clickOwnId("ready_insert")
        await("HIDDEN_SUFFIX_COMMIT_NOT_APPLIED", 5_000) { true.takeIf {
            fixture.activity.relativeInsertHiddenSuffixState() == "APPLIED" &&
                fixture.activity.relativeInsertCommitCounts() == (1 to 1)
        } }
        assertTarget(fixture, resultText + "X", resultText.length, resultText.length + 1)
        await("HIDDEN_SUFFIX_NOT_TERMINAL_UNCERTAIN", 6_000) { productState().takeIf {
            it.phase == "UNCERTAIN" && it.confirmation == "UNCERTAIN" &&
                it.captures == before.captures + 1 && it.commits == before.commits + 1 &&
                relative().word("STATE") == "UNCERTAIN"
        } }
        awaitTerminalResultUi("HIDDEN_SUFFIX_RESULT_NOT_RETAINED")
        SystemClock.sleep(400)
        val stableUi = sampleTerminalResultUi()
        if (productState().commits != before.commits + 1 ||
            fixture.activity.relativeInsertCommitCounts() != (1 to 1) || !stableUi.retained)
            fail("HIDDEN_SUFFIX_REARMED_OR_RETRIED_${stableUi.flags()}")
        report("HIDDEN_SELECTED_SUFFIX_UNCERTAIN")
    }

    private fun launchFixture(acknowledgeWithoutChange: Boolean,
        hiddenSuffix: Boolean = false, postcommitClassDrift: Boolean = false,
        freshlyConstructed: Boolean = false, nodeDrift: Boolean = false,
        lookalikeSwitch: Boolean = false, precommitStable: Boolean = false,
        precommitSwitch: Boolean = false, postreadStable: Boolean = false,
        postreadSwitch: Boolean = false): Fixture {
        require(!postcommitClassDrift || (!acknowledgeWithoutChange && !hiddenSuffix &&
            freshlyConstructed)) { "CLASS_DRIFT_REQUIRES_ISOLATED_FRESH_EDITOR" }
        require(listOf(nodeDrift, lookalikeSwitch, precommitStable, precommitSwitch,
            postreadStable, postreadSwitch).count { it } <= 1 &&
            (!(nodeDrift || lookalikeSwitch || precommitStable || precommitSwitch ||
                postreadStable || postreadSwitch) ||
                (!acknowledgeWithoutChange && !hiddenSuffix &&
                !postcommitClassDrift && freshlyConstructed))) {
            "NODE_PAIR_REQUIRES_ONE_ISOLATED_FRESH_EDITOR"
        }
        val previous = SmokeEditorActivity.current.get()
        val previousCreates = SmokeEditorActivity.createCount
        instrumentation.context.startActivity(Intent(instrumentation.context,
            SmokeEditorActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or if (freshlyConstructed)
                Intent.FLAG_ACTIVITY_CLEAR_TASK else Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            putExtra(SmokeEditorActivity.EXTRA_RELATIVE_INSERT_FIXTURE, true)
            focusedEmpty?.let { putExtra(SmokeEditorActivity.EXTRA_FOCUSED_EMPTY, it.name) }
            putExtra(SmokeEditorActivity.EXTRA_RELATIVE_ACK_WITHOUT_CHANGE,
                acknowledgeWithoutChange)
            putExtra(SmokeEditorActivity.EXTRA_RELATIVE_HIDDEN_SUFFIX, hiddenSuffix)
            putExtra(SmokeEditorActivity.EXTRA_RELATIVE_POSTCOMMIT_CLASS_DRIFT,
                postcommitClassDrift)
            putExtra(SmokeEditorActivity.EXTRA_RELATIVE_POSTCOMMIT_NODE_DRIFT, nodeDrift)
            putExtra(SmokeEditorActivity.EXTRA_RELATIVE_POSTCOMMIT_LOOKALIKE_SWITCH,
                lookalikeSwitch)
            putExtra(SmokeEditorActivity.EXTRA_RELATIVE_PRECOMMIT_STABLE, precommitStable)
            putExtra(SmokeEditorActivity.EXTRA_RELATIVE_PRECOMMIT_LOOKALIKE_SWITCH,
                precommitSwitch)
            putExtra(SmokeEditorActivity.EXTRA_RELATIVE_POSTREAD_STABLE, postreadStable)
            putExtra(SmokeEditorActivity.EXTRA_RELATIVE_POSTREAD_LOOKALIKE_SWITCH,
                postreadSwitch)
            putExtra(SmokeEditorActivity.EXTRA_OMIT_PROTECTED_EDITOR, true)
        })
        fixtureLaunched = true
        val activity = await("OWN_RELATIVE_FIXTURE_NOT_AVAILABLE") {
            SmokeEditorActivity.current.get()?.takeIf {
                it.relativeReadEditor() != null && (!freshlyConstructed ||
                    (it !== previous && SmokeEditorActivity.createCount > previousCreates))
            }
        }
        await("OWN_FIXTURE_WINDOW_NOT_FOCUSED") {
            var ready = false
            instrumentation.runOnMainSync {
                val decor = activity.window.decorView
                val target = activity.relativeReadEditor()
                ready = SmokeEditorActivity.current.get() === activity &&
                    decor.isAttachedToWindow && decor.hasWindowFocus() &&
                    decor.display?.displayId == Display.DEFAULT_DISPLAY && target != null &&
                    target.isAttachedToWindow && target.windowToken != null &&
                    target.width > 0 && target.height > 0
            }
            true.takeIf { ready }
        }
        lateinit var result: Fixture
        instrumentation.runOnMainSync {
            val source = activity.probeOriginalEditor()
            val target = activity.relativeReadEditor() ?: throw AssertionError("TARGET_MISSING")
            source.setText(sourceText)
            source.setSelection(sourceText.length)
            if (!freshlyConstructed) {
                target.setText("")
                target.setSelection(0)
            } else assertTrue("FRESH_TARGET_NOT_BORN_EMPTY_AT_ZERO",
                target.text.isEmpty() && target.selectionStart == 0 &&
                    target.selectionEnd == 0 && activity.relativeInsertTargetTextChanges() == 0 &&
                    activity.relativeInsertCommitCounts() == (0 to 0))
            assertTrue("SOURCE_FOCUS_FAILED", source.requestFocus() && source.isFocused &&
                activity.window.decorView.hasWindowFocus())
            if (!freshlyConstructed)
                (activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                    .showSoftInput(source, InputMethodManager.SHOW_IMPLICIT)
            result = Fixture(activity, source, target)
        }
        if (freshlyConstructed) awaitFreshSourceKeyboard(result)
        else await("SOURCE_FIELD_OR_SWIFTKEY_NOT_READY") { true.takeIf {
            sourceFocused(result) && defaultImeVisible() && selectedSwiftKey()
        } }
        return result
    }

    /** Finish all keyboard retries before review or destination selection can begin. */
    private fun awaitFreshSourceKeyboard(fixture: Fixture) {
        var ownerValid = false
        var windowReady = false
        var sourceServed = false
        var ownImeVisible = false
        var accessibilityFocus = false
        var requests = 0
        var lastShowAccepted = false
        var nextRequestAt = 0L
        val deadline = SystemClock.elapsedRealtime() + 12_000L
        while (SystemClock.elapsedRealtime() < deadline) {
            instrumentation.runOnMainSync {
                val activity = fixture.activity
                val source = fixture.source
                val decor = activity.window.decorView
                val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as
                    InputMethodManager
                ownerValid = SmokeEditorActivity.current.get() === activity &&
                    activity.probeOriginalEditor() === source
                windowReady = ownerValid &&
                    decor.isAttachedToWindow && decor.hasWindowFocus() &&
                    decor.display?.displayId == Display.DEFAULT_DISPLAY &&
                    source.isAttachedToWindow && source.windowToken != null &&
                    source.isFocused
                sourceServed = windowReady && imm.isActive(source)
                ownImeVisible = sourceServed &&
                    (decor.rootWindowInsets?.isVisible(WindowInsets.Type.ime()) == true)
                val now = SystemClock.elapsedRealtime()
                if (sourceServed && !ownImeVisible && now >= nextRequestAt) {
                    source.windowInsetsController?.show(WindowInsets.Type.ime())
                    lastShowAccepted = imm.showSoftInput(source,
                        InputMethodManager.SHOW_IMPLICIT)
                    requests++
                    nextRequestAt = now + 600L
                }
            }
            if (!ownerValid) break
            if (windowReady && sourceServed && ownImeVisible && selectedSwiftKey()) {
                accessibilityFocus = sourceFocused(fixture)
                if (accessibilityFocus) return
            }
            SystemClock.sleep(80)
        }
        val evidence = "SOURCE_FIELD_OR_SWIFTKEY_NOT_READY" +
            "_OWNER_${bit(ownerValid)}_WINDOW_${bit(windowReady)}" +
            "_SERVED_${bit(sourceServed)}" +
            "_OWN_IME_${bit(ownImeVisible)}_ACCESSIBILITY_${bit(accessibilityFocus)}" +
            "_REQUESTS_${requests}_LAST_SHOW_ACCEPTED_${bit(lastShowAccepted)}" +
            "_SWIFTKEY_${bit(selectedSwiftKey())}"
        instrumentation.sendStatus(2, Bundle().apply {
            putString("stream", "RELATIVE_EMPTY_GATE_FAILURE_$evidence\n")
        })
        throw AssertionError(evidence)
    }

    private fun prepareReviewedPair(before: Product, fixture: Fixture,
        postread: Boolean = false): Relative {
        // Seed hidden B before A receives focus. Only focused variants start review on A
        // and rely on Android to restore it without any later focus or keyboard request.
        if (focusedEmpty == null) prepareReviewedResult(before)
        if (postread) instrumentation.runOnMainSync {
            assertTrue("POSTREAD_ALTERNATE_SEED_FAILED",
                fixture.activity.seedRelativeNodePairAlternate(resultText))
        }
        requestMaskedTarget(fixture)
        val restoredGeneration = if (focusedEmpty != null) {
            await("FOCUSED_TARGET_NOT_READY_BEFORE_REVIEW") { true.takeIf {
                maskedTargetReady(fixture) && defaultImeVisible() && selectedSwiftKey()
            } }
            prepareReviewedResult(before)
            await("FOCUS_QUERY_NOT_ISSUED_ON_RETURN") { productState().takeIf {
                it.focusQueries > before.focusQueries
            } }
            relative().number("GENERATION")
        } else null
        awaitMaskedTarget(fixture)
        return relative().also {
            if (restoredGeneration != null) assertTrue("FOCUS_QUERY_INPUT_NOT_RESTORED",
                it.number("GENERATION") == restoredGeneration)
        }
    }

    private fun assertFocusedQueryBeforeInsert(before: Product, start: Relative?, ready: Relative) {
        if (focusedEmpty == null) return
        val current = productState()
        val writer = reviewed()
        assertTrue("FOCUS_QUERY_COUNT_OR_INPUT_CHANGED",
            current.focusQueries == before.focusQueries + 1 &&
                relative().word("GENERATION") == ready.word("GENERATION"))
        assertTrue("FOCUS_QUERY_RAN_WRITER", start != null &&
            current.captures == before.captures && current.commits == before.commits &&
            writer.number("PRE_READ_CALLS") == start.number("PRE_READ_CALLS") &&
            writer.number("POST_READ_CALLS") == start.number("POST_READ_CALLS"))
        instrumentation.sendStatus(2, Bundle().apply {
            putString("stream", "FOCUS_QUERY_1_BEFORE_INSERT_SAME_INPUT_READS_0_WRITES_0\n")
        })
    }

    private fun prepareReviewedResult(before: Product) {
        if (!enReviewedCase) {
            prepareEditedResult(before)
            return
        }
        await("BUBBLE_NOT_AVAILABLE") { ownButton("Ko") ?: ownButton("Close") }
        if (ownButton("Ko") != null) clickOwnButton("Ko")
        sessionStarted = true
        clickOwnButton("EN")
        await("STOP_NOT_AVAILABLE") { ownButton("Stop") }
        await("SAMPLE_RECORDING_PROOF_NOT_OBSERVED") { productState().takeIf {
            it.proofs == before.proofs + 1
        } }
        clickOwnButton("Stop")
        await("ENGLISH_REVIEW_NOT_FOCUSED") { ownId("review_english")?.takeIf {
            it.isEditable && it.isFocused && it.isVisibleToUser && defaultImeVisible() &&
                selectedSwiftKey()
        } }
        assertTrue("FIXED_ENGLISH_NOT_PRESENT",
            ownId("review_english")?.text?.toString() == english)
        clickOwnId("review_confirm")
        await("EN_RESULT_NOT_READY") { productState().takeIf { it.phase == "READY" &&
            !it.cleanup } }
        await("EN_RESULT_NOT_VISIBLE") { ownId("ready_result_text")?.takeIf {
            it.isVisibleToUser && it.text?.toString() == english
        } }
        assertTrue("EN_RESULT_UNEXPECTED_EDIT_CONTROL", ownId("ready_edit") == null)
        awaitSavedCopyControlAfterPreview()
        assertTrue("WRITER_RAN_BEFORE_INSERT", productState().captures == before.captures &&
            productState().commits == before.commits)
    }

    private fun prepareEditedResult(before: Product) {
        await("BUBBLE_NOT_AVAILABLE") { ownButton("Ko") ?: ownButton("Close") }
        if (ownButton("Ko") != null) clickOwnButton("Ko")
        sessionStarted = true
        clickOwnButton("요")
        await("STOP_NOT_AVAILABLE") { ownButton("Stop") }
        await("SAMPLE_RECORDING_PROOF_NOT_OBSERVED") { productState().takeIf {
            it.proofs == before.proofs + 1
        } }
        clickOwnButton("Stop")
        await("ENGLISH_REVIEW_NOT_FOCUSED") { ownId("review_english")?.takeIf {
            it.isEditable && it.isFocused && it.isVisibleToUser && defaultImeVisible() &&
                selectedSwiftKey()
        } }
        assertTrue("FIXED_ENGLISH_NOT_PRESENT", ownId("review_english")?.text?.toString() == english)
        clickOwnId("review_confirm")
        await("PREPARED_RESULT_NOT_READY") { productState().takeIf { it.phase == "READY" &&
            !it.cleanup } }
        await("PREPARED_KOREAN_NOT_VISIBLE") { ownId("ready_result_text")?.takeIf {
            it.isVisibleToUser && it.text?.toString() == prepared
        } }
        clickOwnId("ready_edit")
        val editor = await("OWN_RESULT_EDITOR_NOT_FOCUSED") { ownId("ready_result_editor")?.takeIf {
            it.isEditable && it.isFocused && it.isVisibleToUser && selectedSwiftKey() &&
                defaultImeVisible()
        } }
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, saved)
        }
        assertTrue("SYNTHETIC_OWN_RESULT_EDIT_FAILED",
            editor.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args))
        await("SAVED_KOREAN_NOT_OBSERVED") { ownId("ready_result_editor")?.takeIf {
            it.text?.toString() == saved
        } }
        if (focusedEmpty != null) assertTrue("FOCUS_QUERY_BEFORE_DONE",
            productState().focusQueries == before.focusQueries)
        clickOwnId("ready_result_done")
        await("SAVED_PREVIEW_NOT_VISIBLE") { ownId("ready_result_text")?.takeIf {
            it.isVisibleToUser && it.text?.toString() == saved &&
                productState().phase == "READY"
        } }
        awaitSavedCopyControlAfterPreview()
        assertTrue("WRITER_RAN_BEFORE_INSERT", productState().captures == before.captures &&
            productState().commits == before.commits)
    }

    /** Let the saved result controls settle without scrolling or changing destination focus. */
    private fun awaitSavedCopyControlAfterPreview() {
        val end = SystemClock.elapsedRealtime() + 2_000L
        while (SystemClock.elapsedRealtime() < end) {
            ownId("ready_copy")?.takeIf(::usable)?.let { return }
            SystemClock.sleep(80)
        }
        val ready = productState().phase == "READY"
        val copy = ownId("ready_copy")
        val insert = ownId("ready_insert")
        throw AssertionError("SAVED_COPY_CONTROL_NOT_REACHABLE" +
            "_READY_${if (ready) 1 else 0}" +
            "_COPY_PRESENT_${if (copy != null) 1 else 0}" +
            "_COPY_VISIBLE_${if (copy?.isVisibleToUser == true) 1 else 0}" +
            "_INSERT_PRESENT_${if (insert != null) 1 else 0}")
    }

    private fun chooseMaskedTarget(fixture: Fixture) {
        requestMaskedTarget(fixture)
        awaitMaskedTarget(fixture)
    }

    private fun requestMaskedTarget(fixture: Fixture) {
        instrumentation.runOnMainSync {
            assertTrue("TARGET_NOT_EMPTY_BEFORE_FOCUS", fixture.target.text.isEmpty() &&
                fixture.target.selectionStart == 0 && fixture.target.selectionEnd == 0)
            assertTrue("TARGET_FOCUS_FAILED", fixture.target.requestFocus() &&
                fixture.target.isFocused && fixture.activity.window.decorView.hasWindowFocus())
            (fixture.activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                .showSoftInput(fixture.target, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun awaitMaskedTarget(fixture: Fixture) {
        await("MASKED_SERVED_TARGET_NOT_READY") { relative().takeIf {
            it.word("GENERATION").toIntOrNull()?.let { number -> number >= 0 } == true &&
                it.word("CURRENT_SOURCE") in setOf("INITIAL_ONLY", "CALLBACK_CURRENT_GEN") &&
                it.word("CURRENT_SHAPE") == "COLLAPSED" &&
                it.word("CURRENT_POSITION") == "ORIGIN" && it.word("UNRESOLVED") == "NO" &&
                maskedTargetReady(fixture) && defaultImeVisible() && selectedSwiftKey()
        } }
        automation().waitForIdle(500L, 3_000L)
        assertTrue("MASKED_TARGET_CHANGED_AFTER_IDLE", maskedTargetReady(fixture) &&
            defaultImeVisible() && selectedSwiftKey())
        focusedEmpty?.let { variant ->
            instrumentation.sendStatus(2, Bundle().apply {
                putString("stream", "FOCUSED_EMPTY_${variant.name}_TYPE_NULL_INITIAL_ZERO\n")
            })
        }
        assertTrue("SAVED_PREVIEW_OR_CONTROLS_LOST", ownId("ready_result_text")?.text?.toString() ==
            resultText && ownId("ready_insert")?.let(::usable) == true)
    }

    private fun chooseMaskedTargetReplay(fixture: Fixture, sourceGeneration: Int) {
        instrumentation.runOnMainSync {
            assertTrue("REPLAY_TARGET_NOT_EMPTY_BEFORE_FOCUS", fixture.target.text.isEmpty() &&
                fixture.target.selectionStart == 0 && fixture.target.selectionEnd == 0)
            assertTrue("REPLAY_TARGET_FOCUS_FAILED", fixture.target.requestFocus() &&
                fixture.target.isFocused && fixture.activity.window.decorView.hasWindowFocus())
            (fixture.activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                .showSoftInput(fixture.target, InputMethodManager.SHOW_IMPLICIT)
        }
        awaitReplay("MASKED_SERVED_TARGET_NOT_READY") { sample -> sample.takeIf {
            it.number("GEN") > sourceGeneration && it.word("SHAPE") == "COLLAPSED" &&
                it.word("POSITION") == "ZERO" && maskedTargetReady(fixture) &&
                defaultImeVisible() && selectedSwiftKey()
        } }
        assertTarget(fixture, "", 0, 0)
    }

    private fun assertReplayNoProductEffects(sample: Replay) {
        assertTrue("REPLAY_PRODUCT_EFFECT", sample.word("ARM") == "ON" &&
            sample.number("CAPTURES") == 0 && sample.number("COMMITS") == 0 &&
            sample.number("RECORDING_STARTS") == 0 && sample.number("RESULT_WRITES") == 0 &&
            sample.word("DRAFT") == "NONE" && sample.word("RECORDING") == "NONE" &&
            sample.word("WRITER_ENABLED") == "NO" && sample.word("MIC_ENABLED") == "NO" &&
            sample.word("API_ENABLED") == "NO" && sample.word("CLIPBOARD_ENABLED") == "NO" &&
            sample.word("SIGNED_FIXTURE") == "YES")
    }

    private fun requireReplayCallback(code: String, sample: Replay): Map<String, String> =
        sample.rows.lastOrNull { row ->
            row["KIND"] == "INPUT_UPDATE" && row["GEN"] == sample.word("GEN") &&
                row["UPDATES"] == sample.word("UPDATES") &&
                row["SHAPE"] == sample.word("SHAPE") &&
                row["POSITION"] == sample.word("POSITION")
        } ?: replayFail(code, sample)

    private fun assertReplayNoEffects(fixture: Fixture, expectTargetFocus: Boolean = true) {
        assertReplayNoProductEffects(replay())
        instrumentation.runOnMainSync {
            assertTrue("REPLAY_FIXTURE_COMMIT_OR_SOURCE_CHANGED",
                fixture.activity.relativeInsertCommitCounts() == (0 to 0) &&
                    fixture.source.text.toString() == sourceText)
        }
        assertTrue("REPLAY_SWIFTKEY_OR_TARGET_LOST",
            (if (expectTargetFocus) maskedTargetReady(fixture) else sourceFocused(fixture)) &&
                defaultImeVisible() && selectedSwiftKey())
    }

    private fun replay(): Replay {
        var lines = emptyList<String>()
        var headers = emptyList<String>()
        for (attempt in 1..3) {
            val descriptor = automation().executeShellCommand("$service --relative-empty-replay-status")
            lines = ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use {
                it.lineSequence().take(192).map(String::trim).filter(String::isNotEmpty).toList()
            }
            headers = lines.filter { it.startsWith("RELATIVE_EMPTY_REPLAY_V1 ") }
            if (headers.size > 1) throw AssertionError("REPLAY_STATUS_MISSING_OR_DUPLICATE")
            if (headers.size == 1) {
                if (attempt > 1) replayTransport("STATUS_RECOVERED_ATTEMPT_$attempt")
                break
            }
            replayTransport("STATUS_MISSING_ATTEMPT_$attempt")
        }
        if (headers.size != 1) throw AssertionError("REPLAY_STATUS_MISSING_OR_DUPLICATE")
        val header = parseReplayFields(headers.single().removePrefix("RELATIVE_EMPTY_REPLAY_V1 "))
        val rows = lines.filter { it.startsWith("ROW ") }.map {
            parseReplayFields(it.removePrefix("ROW "))
        }
        val observations = lines.filter { it.startsWith("OBS ") }.map {
            parseReplayFields(it.removePrefix("OBS "))
        }
        val tapHeaders = lines.filter { it.startsWith("TAP_V1 ") }
        if (header["COMPARE_MODE"] == "ON" && tapHeaders.size != 1)
            throw AssertionError("TAP_STATUS_MISSING_OR_DUPLICATE")
        val tap = tapHeaders.singleOrNull()?.let {
            parseReplayFields(it.removePrefix("TAP_V1 "))
        } ?: emptyMap()
        val tapCallbacks = lines.filter { it.startsWith("TAP_CB ") }.map {
            parseReplayFields(it.removePrefix("TAP_CB "))
        }
        val sample = Replay(header, rows, observations, tap, tapCallbacks)
        assertTrue("REPLAY_TRACE_ROW_COUNT_MISMATCH", sample.number("TRACE_ROWS") == rows.size)
        assertTrue("REPLAY_TRACE_OVERFLOW", sample.number("DROPPED") == 0)
        assertTrue("REPLAY_TRACE_ORDER_BAD", rows.map { row ->
            row["SEQ"]?.toIntOrNull() ?: -1
        }.let { seq -> seq.all { it >= 0 } && seq.zipWithNext().all { (a, b) -> b > a } })
        verifyComparisonRows(sample)
        return sample
    }

    private fun replayTransport(code: String) {
        instrumentation.sendStatus(2, Bundle().apply {
            putString("stream", "REPLAY_TRANSPORT=$code\n")
        })
    }

    private fun verifyComparisonRows(sample: Replay) {
        val events = sample.rows.filter { it["KIND"] == "TEXT_CHANGED" }.associateBy { it["SEQ"] }
        if (sample.fields["COMPARE_MODE"] == "ON") {
            val pending = sample.word("COMPARE_PENDING")
            assertTrue("COMPARE_BAD_PENDING_STATUS", pending in setOf("YES", "NO"))
            val observedOrPending = sample.observations.size + (if (pending == "YES") 1 else 0)
            assertTrue("COMPARE_MISSING_OBSERVATIONS",
                sample.number("COMPARE_REQUESTS") == observedOrPending)
        }
        assertTrue("COMPARE_DUPLICATE_OBSERVATIONS",
            sample.observations.distinctBy { it["EVENT_SEQ"] }.size == sample.observations.size)
        for (observation in sample.observations) {
            val event = events[observation["EVENT_SEQ"]]
            val occurred = observation["EVENT_UPTIME"]?.toLongOrNull()
            val delivered = observation["RECEIPT_UPTIME"]?.toLongOrNull()
            assertTrue("COMPARE_UNBOUND_OBSERVATION", event != null &&
                event["GEN"] == observation["GEN"] && occurred != null && delivered != null &&
                observation["CACHED"] in setOf("CALLBACK_ZERO_NO_COMPOSITION", "OTHER"))
            val result = observation["RESULT"]
            assertTrue("COMPARE_UNKNOWN_RESULT", result in setOf("REPORTED_EMPTY_AT_ZERO",
                "REPORTED_NONEMPTY", "UNAVAILABLE", "INCONCLUSIVE"))
            if (result == "REPORTED_EMPTY_AT_ZERO" || result == "REPORTED_NONEMPTY") {
                val eventSeq = observation["EVENT_SEQ"]?.toIntOrNull()
                val before = observation["BEFORE_SEQ"]?.toIntOrNull()
                val after = observation["AFTER_SEQ"]?.toIntOrNull()
                val began = observation["READ_START_UPTIME"]?.toLongOrNull()
                val ended = observation["READ_END_UPTIME"]?.toLongOrNull()
                assertTrue("COMPARE_READ_CAUSALITY_UNVERIFIED", observation["SOURCE"] == "MATCH" &&
                    eventSeq != null && before != null && after != null &&
                    occurred != null && occurred > 0L && delivered != null && delivered >= occurred &&
                    began != null && ended != null && before >= eventSeq &&
                    after in before..sample.lastSeq() && began >= delivered && ended >= began)
            }
        }
    }

    private fun parseReplayFields(encoded: String): Map<String, String> {
        val tokens = encoded.split(' ').filter(String::isNotEmpty)
        val entries = tokens.map { token ->
            val parts = token.split('=', limit = 2)
            if (parts.size != 2 || !Regex("[A-Z_]+").matches(parts[0]) ||
                !Regex("[A-Z0-9_-]+").matches(parts[1]))
                throw AssertionError("REPLAY_STATUS_UNSAFE")
            parts[0] to parts[1]
        }
        if (entries.map { it.first }.distinct().size != entries.size)
            throw AssertionError("REPLAY_STATUS_DUPLICATE_KEY")
        return entries.toMap()
    }

    private fun awaitReplay(code: String, timeoutMs: Long = 3_000L,
        probe: (Replay) -> Replay?): Replay {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        var last: Replay? = null
        while (SystemClock.elapsedRealtime() < deadline) {
            val sample = replay()
            last = sample
            probe(sample)?.let { return it }
            SystemClock.sleep(80)
        }
        replayFail(code, last)
    }

    private fun replayBoundary(phase: String, sample: Replay, elapsedMs: Long? = null) {
        replayObservations.add(phase to sample)
        val lastSeq = sample.rows.lastOrNull()?.get("SEQ") ?: "NONE"
        val stream = "REPLAY_BOUNDARY_$phase" +
            "_SEQ_${lastSeq}_GEN_${sample.word("GEN")}" +
            "_UPDATES_${sample.word("UPDATES")}" +
            "_SOURCE_${sample.word("CURRENT_SOURCE")}" +
            "_SHAPE_${sample.word("SHAPE")}_${sample.word("POSITION")}" +
            "_COMPOSITION_${sample.word("COMPOSITION")}" +
            "_DIRTY_${sample.word("UNRESOLVED")}_ADMIT_${sample.word("ADMIT")}" +
            "_SETTER_${sample.word("LAST_DIRTY_SETTER")}" +
            "_CLEARER_${sample.word("LAST_CLEARER")}" +
            "_ELAPSED_MS_${elapsedMs ?: 0}\n"
        instrumentation.sendStatus(2, Bundle().apply { putString("stream", stream) })
    }

    private fun replayTrace(code: String, sample: Replay, clearCallbackSeq: Int?) {
        val boundaries = replayObservations.joinToString(" ") { (phase, snapshot) ->
            "$phase:${snapshot.rows.lastOrNull()?.get("SEQ") ?: "NONE"}:" +
                snapshot.word("UNRESOLVED")
        }
        val afterClear = sample.rows.filter { row ->
            clearCallbackSeq != null && (row["SEQ"]?.toIntOrNull() ?: -1) > clearCallbackSeq
        }
        val latches = afterClear.count { it["DIRTY_BEFORE"] == "NO" &&
            it["DIRTY_AFTER"] == "YES" }
        val repeats = afterClear.count { it["DIRTY_BEFORE"] == "YES" &&
            it["DIRTY_AFTER"] == "YES" }
        instrumentation.sendStatus(2, Bundle().apply {
            putString("stream", "REPLAY_$code CLEAR_CALLBACK_SEQ_${clearCallbackSeq ?: -1} " +
                "POST_CLEAR_LATCHES=$latches POST_CLEAR_DIRTY_REPEATS=$repeats " +
                "BOUNDARIES=$boundaries ROWS=${sample.rows.size}\n")
        })
        // The complete bounded ordered trace includes the selection boundary preceding clear.
        // Each value has passed the fixed-code parser; no text, node IDs or coordinates appear.
        sample.rows.chunked(8).forEachIndexed { chunk, rows ->
            val stream = rows.joinToString("\n") { row ->
                "REPLAY_ROW " + row.entries.joinToString(" ") { (key, value) -> "$key=$value" }
            }
            instrumentation.sendStatus(2, Bundle().apply {
                putString("stream", "REPLAY_TRACE_CHUNK_${chunk + 1}\n$stream\n")
            })
        }
        sample.observations.sortedBy { it["EVENT_SEQ"]?.toIntOrNull() }.chunked(6)
            .forEachIndexed { chunk, rows ->
                val stream = rows.joinToString("\n") { row ->
                    "COMPARE_OBS " + row.entries.joinToString(" ") { (key, value) -> "$key=$value" }
                }
                instrumentation.sendStatus(2, Bundle().apply {
                    putString("stream", "COMPARE_TRACE_CHUNK_${chunk + 1}\n$stream\n")
                })
            }
        if (sample.tap.isNotEmpty()) {
            val tapHeader = sample.tap.entries.joinToString(" ") { (key, value) -> "$key=$value" }
            tapMarker("TAP_TRACE_HEADER $tapHeader")
        }
        sample.tapCallbacks.chunked(6).forEachIndexed { chunk, rows ->
            val stream = rows.joinToString("\n") { row ->
                "TAP_CB " + row.entries.joinToString(" ") { (key, value) -> "$key=$value" }
            }
            tapMarker("TAP_TRACE_CHUNK_${chunk + 1}\n$stream")
        }
    }

    private fun replayFail(code: String, sample: Replay?): Nothing {
        sample?.let { replayTrace("FAILED_$code", it, null) }
        throw AssertionError("REPLAY_$code")
    }

    private fun awaitConfirmed(before: Product, fixture: Fixture, prior: Relative,
        requiredOrigin: String, allowFreshCallback: Boolean = false) {
        val requiredSource = if (requiredOrigin == "INITIAL_ONLY") "SELECTION_EVENT" else "CALLBACK"
        await("RELATIVE_INSERT_NOT_CONFIRMED", 8_000) { productState().takeIf {
            it.phase == "NONE" && it.confirmation == "CONFIRMED" && !it.cleanup &&
                it.captures == before.captures + 1 && it.commits == before.commits + 1 &&
                relative().let { status ->
                    val source = status.word("CONFIRMATION_SOURCE")
                    val accepted = source == requiredSource ||
                        (allowFreshCallback && source == "CALLBACK")
                    status.word("STATE") == "CONFIRMED" && accepted &&
                    status.word("REASON") == "EXACT_RELATIVE_AND_$source" &&
                    (status.word("ORIGIN") == requiredOrigin ||
                        (allowFreshCallback && status.word("ORIGIN") == "CALLBACK_CURRENT_GEN")) &&
                    status.number("READS") >= prior.number("READS") + 3 }
        } }
        sessionStarted = false
        assertTarget(fixture, resultText, resultText.length, resultText.length)
        assertTrue("RELATIVE_FIXTURE_NOT_ONE_APPLIED_COMMIT",
            fixture.activity.relativeInsertCommitCounts() == (1 to 1))
        assertTrue("RESULT_CONTROLS_REMAINED", ownId("ready_insert") == null &&
            ownId("ready_edit") == null && ownId("ready_copy") == null)
        await("COLLAPSED_BUBBLE_OR_KEYBOARD_NOT_RESTORED", 2_000) { true.takeIf {
            ownButton("Ko") != null && maskedTargetReady(fixture) && defaultImeVisible() &&
                selectedSwiftKey()
        } }
        SystemClock.sleep(400)
        assertTrue("RELATIVE_INSERT_RETRIED", productState().commits == before.commits + 1 &&
            fixture.activity.relativeInsertCommitCounts() == (1 to 1) && selectedSwiftKey())
    }

    private fun awaitRefusedNoCommit(before: Product, fixture: Fixture, text: String,
        start: Int?, end: Int?, reasons: Set<String>, reads: Int?) {
        await("RELATIVE_INSERT_NOT_REFUSED", 5_000) { productState().takeIf {
            it.phase == "READY" && it.captures == before.captures + 1 &&
                it.commits == before.commits && relative().let { status ->
                    status.word("STATE") == "REFUSED" && status.word("REASON") in reasons &&
                        (reads == null || status.number("READS") == reads)
                }
        } }
        if (start == null || end == null) assertTargetText(fixture, text)
        else assertTarget(fixture, text, start, end)
        assertTrue("REFUSED_FIXTURE_RECEIVED_COMMIT", fixture.activity.relativeInsertCommitCounts() ==
            (0 to 0))
    }

    private fun assertNoWrites(before: Product, fixture: Fixture) {
        assertTrue("WRITER_RAN_BEFORE_EXPLICIT_INSERT", productState().let {
            it.captures == before.captures && it.commits == before.commits
        } && fixture.activity.relativeInsertCommitCounts() == (0 to 0))
    }

    /** Fixture truth is emitted before any post-Insert service query can stall. */
    private fun freshStage(stage: String, fixture: Fixture, product: Product? = null,
        relative: Relative? = null) {
        var local = "OWNER_0"
        instrumentation.runOnMainSync {
            val target = fixture.target
            val counts = fixture.activity.relativeInsertCommitCounts()
            val changes = fixture.activity.relativeInsertTargetTextChanges()
            local = "OWNER_${bit(SmokeEditorActivity.current.get() === fixture.activity)}" +
                "_FOCUS_${bit(target.isFocused)}" +
                "_EMPTY_${bit(target.text.isEmpty())}" +
                "_EXACT_${bit(target.text.toString() == resultText)}" +
                "_ZERO_CARET_${bit(target.selectionStart == 0 && target.selectionEnd == 0)}" +
                "_END_CARET_${bit(target.selectionStart == resultText.length &&
                    target.selectionEnd == resultText.length)}" +
                "_SOURCE_SAME_${bit(fixture.source.text.toString() == sourceText)}" +
                "_TEXT_CHANGES_${changes ?: -1}" +
                "_COMMIT_CALLS_${counts?.first ?: -1}" +
                "_APPLIED_${counts?.second ?: -1}"
        }
        instrumentation.sendStatus(2, Bundle().apply {
            putString("stream", "FRESH_MANUAL_STAGE_$stage $local" +
                " CAPTURES_${product?.captures ?: -1} COMMITS_${product?.commits ?: -1}" +
                " STATE_${relative?.word("STATE") ?: "UNAVAILABLE"}" +
                " SOURCE_${relative?.word("CURRENT_SOURCE") ?: "UNAVAILABLE"}" +
                " WITNESS_${relative?.word("CONFIRMATION_SOURCE") ?: "UNAVAILABLE"}\n")
        })
    }

    private fun waitForFreshLocalWrite(fixture: Fixture): Boolean {
        val deadline = SystemClock.elapsedRealtime() + 8_000L
        while (SystemClock.elapsedRealtime() < deadline) {
            var exact = false
            instrumentation.runOnMainSync {
                exact = fixture.target.text.toString() == resultText &&
                    fixture.target.selectionStart == resultText.length &&
                    fixture.target.selectionEnd == resultText.length &&
                    fixture.source.text.toString() == sourceText &&
                    fixture.activity.relativeInsertCommitCounts() == (1 to 1) &&
                    fixture.activity.relativeInsertTargetTextChanges() == 1
            }
            if (exact) return true
            SystemClock.sleep(80)
        }
        return false
    }

    private fun classDriftStage(stage: String, fixture: Fixture, product: Product? = null,
        relative: Relative? = null) {
        var local = "OWNER_0"
        instrumentation.runOnMainSync {
            val target = fixture.target
            val counts = fixture.activity.relativeInsertCommitCounts()
            local = "OWNER_${bit(SmokeEditorActivity.current.get() === fixture.activity)}" +
                "_FOCUS_${bit(target.isFocused)}" +
                "_EXACT_${bit(target.text.toString() == resultText)}" +
                "_CARET_${bit(target.selectionStart == resultText.length &&
                    target.selectionEnd == resultText.length)}" +
                "_SOURCE_${bit(fixture.source.text.toString() == sourceText)}" +
                "_CHANGES_${fixture.activity.relativeInsertTargetTextChanges() ?: -1}" +
                "_CALLS_${counts?.first ?: -1}_APPLIED_${counts?.second ?: -1}" +
                "_DRIFT_${fixture.activity.relativeInsertPostcommitClassDriftState()}"
        }
        instrumentation.sendStatus(2, Bundle().apply {
            putString("stream", "POSTCOMMIT_CLASS_DRIFT_STAGE_$stage $local" +
                " CAPTURES_${product?.captures ?: -1} COMMITS_${product?.commits ?: -1}" +
                " STATE_${relative?.word("STATE") ?: "UNAVAILABLE"}" +
                " REASON_${relative?.word("REASON") ?: "UNAVAILABLE"}\n")
        })
    }

    private fun assertPostcommitClassDriftDiagnosis(fixture: Fixture, status: Relative) {
        val site = status.word("POSTCOMMIT_FIRST_SITE")
        val reason = status.word("POSTCOMMIT_FIRST_REASON")
        val event = status.word("POSTCOMMIT_FIRST_EVENT")
        val expected = reason == "NODE_CLASS" && when (site) {
            "EVENT_BEFORE_SOURCE", "EVENT_AFTER_SOURCE" ->
                event in setOf("TEXT_CHANGED", "SELECTION_CHANGED")
            "READ_BEFORE_IPC", "READ_AFTER_IPC", "DIRECT" -> event == "NONE"
            else -> false
        }
        val firstMs = status.word("POSTCOMMIT_FIRST_MS")
        val poll = status.word("POSTREAD_POLL")
        val ipc = status.word("POSTREAD_IPC")
        val ipcMs = status.word("POSTREAD_IPC_MS")
        val main = status.word("POSTREAD_MAIN")
        val mainMs = status.word("POSTREAD_MAIN_MS")
        val validTimes = firstMs.toLongOrNull()?.let { it in 0L..30_000L } == true &&
            listOf(ipcMs, mainMs).all { value ->
                value == "NA" || value.toLongOrNull()?.let { it in 0L..30_000L } == true
            }
        val validPostread = poll.toIntOrNull()?.let { it in 0..5 } == true &&
            ipc in setOf("NONE", "BEFORE_IPC", "ENTERED", "RETURNED", "NULL", "EXCEPTION") &&
            main in setOf("NONE", "EXACT", "UNCHANGED_EMPTY", "OTHER", "UNAVAILABLE")
        if (!expected || !validTimes || !validPostread) {
            classDriftStage("INCONCLUSIVE_DIAG_${site}_${reason}_${event}",
                fixture, productState(), status)
            fail("CLASS_DRIFT_DIAG_INCONCLUSIVE_${site}_${reason}_${event}")
        }
        instrumentation.sendStatus(2, Bundle().apply {
            putString("stream", "POSTCOMMIT_CLASS_DRIFT_DIAG_SITE_${site}" +
                "_REASON_${reason}_EVENT_${event}_FIRST_MS_${firstMs}" +
                "_POSTREAD_POLL_${poll}_IPC_${ipc}_IPC_MS_${ipcMs}" +
                "_POSTREAD_MAIN_${main}_MAIN_MS_${mainMs}" +
                "_PRODUCT_REASON_${status.word("REASON")}\n")
        })
    }

    private fun ownSessionClean(): Boolean = productState().let { state ->
        state.phase == "NONE" && !state.cleanup && state.experimentPhase !in setOf(
            "RESELECT_PREPARING", "RESELECT_RECORDING_PROVED", "RESELECT_READ_ONLY_REVIEW",
            "REVIEW_HANDOFF", "REVIEW_EDITING", "TRANSLATING")
    } && ownButton("Stop") == null && ownButton("Cancel") == null &&
        listOf("review_english", "review_confirm", "review_cancel", "ready_result_editor",
            "ready_result_discard", "ready_insert", "ready_copy", "ready_cancel").all {
            ownId(it) == null
        }

    private fun sourceFocused(fixture: Fixture): Boolean {
        var local = false
        instrumentation.runOnMainSync { local = fixture.source.isAttachedToWindow &&
            fixture.source.isFocused && fixture.source.windowToken != null }
        if (!local) return false
        val focused = automation().windows.filter { it.type ==
            AccessibilityWindowInfo.TYPE_APPLICATION && it.isFocused &&
            it.displayId == Display.DEFAULT_DISPLAY }
        if (focused.size != 1) return false
        val window = focused.single()
        val root = window.getRoot(0) ?: return false
        if (root.packageName?.toString() != fixturePackage) return false
        return local && root.findAccessibilityNodeInfosByViewId(
            "$fixturePackage:id/local_test_editor").singleOrNull()?.isFocused == true
    }

    private fun expectedNodeShape(node: AccessibilityNodeInfo): Boolean =
        node.inputType == InputType.TYPE_NULL && node.isFocused == (focusedEmpty != null) &&
            node.isEditable == (focusedEmpty?.editable ?: false)

    private fun maskedTargetReady(fixture: Fixture): Boolean {
        var local = false
        instrumentation.runOnMainSync {
            local = SmokeEditorActivity.current.get() === fixture.activity &&
                fixture.target.isAttachedToWindow && fixture.target.isFocused &&
                fixture.target.windowToken != null &&
                (focusedEmpty == null || fixture.activity.focusedEmptyOriginVerified()) &&
                (fixture.target.inputType and InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT
        }
        if (!local) return false
        val focused = automation().windows.filter { it.type ==
            AccessibilityWindowInfo.TYPE_APPLICATION && it.isFocused &&
            it.displayId == Display.DEFAULT_DISPLAY }
        if (focused.size != 1) return false
        val window = focused.single()
        val root = window.getRoot(0) ?: return false
        if (root.packageName?.toString() != fixturePackage || root.windowId != window.id)
            return false
        val node = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        return local && node.packageName?.toString() == fixturePackage &&
            node.windowId == window.id && expectedNodeShape(node) &&
            node.isEnabled && node.isVisibleToUser && !node.isPassword &&
            node.viewIdResourceName.isNullOrBlank() &&
            node.textSelectionStart == -1 && node.textSelectionEnd == -1
    }

    /** A fresh accessibility read, independent of the fixture's private drift flag. */
    private fun maskedAccessibilityMetadata(fixture: Fixture,
        requireOriginalServed: Boolean = true): MaskedAccessibilityMetadata {
        if (requireOriginalServed) {
            var sameView = false
            instrumentation.runOnMainSync {
                sameView = SmokeEditorActivity.current.get() === fixture.activity &&
                    fixture.activity.relativeReadEditor() === fixture.target &&
                    fixture.target.isAttachedToWindow && fixture.target.isFocused &&
                    fixture.activity.window.decorView.hasWindowFocus() &&
                    (fixture.activity.getSystemService(Context.INPUT_METHOD_SERVICE) as
                        InputMethodManager).isActive(fixture.target)
            }
            assertTrue("CLASS_DRIFT_SERVED_VIEW_OR_FOCUS_CHANGED", sameView)
        }
        val windows = automation().windows.filter {
            it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.isFocused &&
                it.displayId == Display.DEFAULT_DISPLAY
        }
        assertTrue("CLASS_DRIFT_FOCUSED_WINDOW_CHANGED", windows.size == 1)
        val window = windows.single()
        val root = window.getRoot(0) ?: throw AssertionError("CLASS_DRIFT_ROOT_MISSING")
        assertTrue("CLASS_DRIFT_ROOT_CHANGED", root.refresh() &&
            root.packageName?.toString() == fixturePackage && root.windowId == window.id)
        val node = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: throw AssertionError("CLASS_DRIFT_FOCUSED_NODE_MISSING")
        assertTrue("CLASS_DRIFT_NODE_UNAVAILABLE", node.refresh() &&
            node.packageName?.toString() == fixturePackage && node.windowId == window.id)
        return MaskedAccessibilityMetadata(node, root, window.id,
            node.packageName?.toString(), node.className?.toString(),
            node.viewIdResourceName, node.uniqueId)
    }

    /** A fresh accessibility sample, separate from the fixture's private receiver oracle. */
    private fun sampleNodePairAccessibility(): MaskedAccessibilityMetadata? = runCatching {
        val windows = automation().windows.filter {
            it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.isFocused &&
                it.displayId == Display.DEFAULT_DISPLAY
        }
        val window = windows.singleOrNull() ?: return@runCatching null
        val root = window.getRoot(0) ?: return@runCatching null
        if (!root.refresh() || root.packageName?.toString() != fixturePackage ||
            root.windowId != window.id) return@runCatching null
        val node = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: return@runCatching null
        if (!node.refresh() || node.packageName?.toString() != fixturePackage ||
            node.windowId != window.id) return@runCatching null
        MaskedAccessibilityMetadata(node, root, window.id, node.packageName?.toString(),
            node.className?.toString(), node.viewIdResourceName, node.uniqueId)
    }.getOrNull()

    private fun sameNodePairBounds(a: SmokeEditorActivity.RelativeNodePairFieldSnapshot,
        b: SmokeEditorActivity.RelativeNodePairFieldSnapshot): Boolean =
        a.boundsRight > a.boundsLeft && a.boundsBottom > a.boundsTop &&
            a.boundsLeft == b.boundsLeft && a.boundsTop == b.boundsTop &&
            a.boundsRight == b.boundsRight && a.boundsBottom == b.boundsBottom

    /** Emit bounded categories only: never editor contents, virtual IDs or node hashes. */
    private fun nodePairReceipt(mode: String, stage: String,
        truth: SmokeEditorActivity.RelativeNodePairSnapshot?, product: Product?,
        status: Relative?, before: MaskedAccessibilityMetadata?,
        after: MaskedAccessibilityMetadata?) {
        val original = truth?.original
        val alternate = truth?.alternate
        val boundsSame = original != null && alternate != null &&
            sameNodePairBounds(original, alternate)
        val nodeChanged = before != null && after != null && before.node != after.node
        val metadataSame = before != null && after != null &&
            before.root == after.root && before.windowId == after.windowId &&
            before.packageName == after.packageName && before.nodeClass == after.nodeClass &&
            before.viewId == after.viewId && before.uniqueId == after.uniqueId
        val stream = "NODE_PAIR_${mode}_${stage}" +
            "_TRANSITION_${truth?.transition ?: "MISSING"}" +
            "_ORIGINAL_CALLS_${original?.commitCalls ?: -1}" +
            "_APPLIED_${original?.appliedCommits ?: -1}" +
            "_EXACT_${bit(original?.text == resultText)}" +
            "_CARET_${bit(original?.let { it.selectionStart == resultText.length &&
                it.selectionEnd == resultText.length } == true)}" +
            "_FOCUS_${bit(original?.focused == true)}" +
            "_ACTIVE_${bit(original?.inputActive == true)}" +
            "_CONNECTIONS_${original?.connectionCreates ?: -1}" +
            "_CLOSES_${original?.connectionCloses ?: -1}" +
            "_COMMIT_CONNECTION_CURRENT_${bit(original != null &&
                original.lastCommitConnectionId > 0 &&
                original.lastCommitConnectionId == original.currentConnectionId)}" +
            "_VIRTUAL_SECOND_${bit(original?.virtualNodeId == 2)}" +
            "_ALTERNATE_CALLS_${alternate?.commitCalls ?: -1}" +
            "_APPLIED_${alternate?.appliedCommits ?: -1}" +
            "_EXACT_${bit(alternate?.text == resultText)}" +
            "_CARET_${bit(alternate?.let { it.selectionStart == resultText.length &&
                it.selectionEnd == resultText.length } == true)}" +
            "_FOCUS_${bit(alternate?.focused == true)}" +
            "_ACTIVE_${bit(alternate?.inputActive == true)}" +
            "_SEED_${alternate?.fixtureSeedCount ?: -1}" +
            "_BOUNDS_SAME_${bit(boundsSame)}" +
            "_NODE_CHANGED_${bit(nodeChanged)}_METADATA_SAME_${bit(metadataSame)}" +
            "_CAPTURES_${product?.captures ?: -1}_COMMITS_${product?.commits ?: -1}" +
            "_STATE_${status?.word("STATE") ?: "MISSING"}" +
            "_GENERATION_${status?.word("GENERATION") ?: "MISSING"}" +
            "_REASON_${status?.word("REASON") ?: "MISSING"}" +
            "_FIRST_SITE_${status?.word("POSTCOMMIT_FIRST_SITE") ?: "MISSING"}" +
            "_FIRST_REASON_${status?.word("POSTCOMMIT_FIRST_REASON") ?: "MISSING"}" +
            "_FIRST_EVENT_${status?.word("POSTCOMMIT_FIRST_EVENT") ?: "MISSING"}" +
            "_POSTREAD_IPC_${status?.word("POSTREAD_IPC") ?: "MISSING"}" +
            "_POSTREAD_MAIN_${status?.word("POSTREAD_MAIN") ?: "MISSING"}"
        instrumentation.sendStatus(2, Bundle().apply { putString("stream", "$stream\n") })
    }

    /** Match immutable attempt facts, not the current input generation, which may advance. */
    private fun sameNodePairAttemptTrace(terminal: Relative?, endpoint: Relative?,
        reviewedMode: Boolean = false): Boolean {
        if (terminal == null || endpoint == null ||
            terminal.word("STATE") != "UNCERTAIN" || endpoint.word("STATE") != "UNCERTAIN" ||
            terminal.word("SCOPE") != (if (reviewedMode) "SIGNED_FIXTURE_REVIEWED" else
                "SIGNED_FIXTURE_ONLY") ||
            endpoint.word("SCOPE") != (if (reviewedMode) "SIGNED_FIXTURE_REVIEWED" else
                "SIGNED_FIXTURE_ONLY")) return false
        val immutable = listOf("POST_INPUT_CAPTURE_GEN", "POST_INPUT_FAIL_GEN",
            "POST_INPUT_FAIL_STARTED", "POST_INPUT_FAIL_INFO",
            "POSTCOMMIT_FIRST_SITE", "POSTCOMMIT_FIRST_REASON",
            "POSTCOMMIT_FIRST_EVENT", "POSTCOMMIT_FIRST_MS")
        if (terminal.word("POST_INPUT_CAPTURE_GEN") in setOf("MISSING", "NA") ||
            terminal.word("POSTCOMMIT_FIRST_SITE") in setOf("MISSING", "NONE") ||
            terminal.word("POSTCOMMIT_FIRST_REASON") in setOf("MISSING", "NONE") ||
            terminal.word("POSTCOMMIT_FIRST_MS") in setOf("MISSING", "NA")) return false
        return immutable.all { terminal.word(it) != "MISSING" &&
            terminal.word(it) == endpoint.word(it) }
    }

    /** Passive service snapshots only; absent callbacks and missing fields remain inconclusive. */
    private fun nodePairPostInputReceipt(mode: String, stage: String, status: Relative?,
        insertAtMs: Long, readBeginMs: Long, readEndMs: Long, terminalObserved: Boolean,
        terminalAtMs: Long = -1L, windowEndpointMs: Long = -1L,
        sameTrace: Boolean? = null, fixtureOwned: Boolean? = null,
        fixtureWindowFocused: Boolean? = null, fixtureActive: Boolean? = null) {
        val keys = listOf("POST_INPUT_CAPTURE_GEN", "POST_INPUT_FAIL_GEN",
            "POST_INPUT_FAIL_STARTED", "POST_INPUT_FAIL_INFO",
            "POST_INPUT_FIRST_START", "POST_INPUT_FIRST_FINISH")
        val values = keys.associateWith { status?.word(it) ?: "MISSING" }
        val start = values.getValue("POST_INPUT_FIRST_START")
        val finish = values.getValue("POST_INPUT_FIRST_FINISH")
        val evidence = when {
            !terminalObserved -> "INCONCLUSIVE_TERMINAL_UNOBSERVED"
            status == null -> "INCONCLUSIVE_STATUS_UNAVAILABLE"
            keys.any { status?.fields?.containsKey(it) != true } -> "INCONCLUSIVE_FIELDS_MISSING"
            stage == "FULL_WINDOW" && sameTrace != true -> "INCONCLUSIVE_TRACE_CHANGED"
            stage == "FULL_WINDOW" && (fixtureOwned != true ||
                fixtureWindowFocused != true || fixtureActive != true) ->
                "INCONCLUSIVE_FIXTURE_INTERRUPTED"
            start == "NA" && finish == "NA" -> "CALLBACK_ABSENT"
            start == "NA" || finish == "NA" -> "CALLBACK_PARTIAL"
            else -> "CALLBACK_OBSERVED"
        }
        val stream = "NODE_PAIR_${mode}_POST_INPUT_${stage}" +
            "_CLOCK_ELAPSED_REALTIME_MS_INSERT_${insertAtMs}" +
            "_TERMINAL_AT_${if (terminalAtMs >= 0L) terminalAtMs else "NA"}" +
            "_WINDOW_ENDPOINT_${if (windowEndpointMs >= 0L) windowEndpointMs else "NA"}" +
            "_READ_BEGIN_${if (readBeginMs >= 0L) readBeginMs else "NA"}" +
            "_READ_END_${if (readEndMs >= 0L) readEndMs else "NA"}" +
            "_TERMINAL_OBSERVED_${bit(terminalObserved)}_EVIDENCE_$evidence" +
            "_TRACE_SAME_${sameTrace?.let(::bit) ?: "NA"}" +
            "_FIXTURE_OWNED_${fixtureOwned?.let(::bit) ?: "NA"}" +
            "_WINDOW_FOCUSED_${fixtureWindowFocused?.let(::bit) ?: "NA"}" +
            "_EXPECTED_ACTIVE_${fixtureActive?.let(::bit) ?: "NA"}" +
            keys.joinToString(separator = "") { "_${it}_${values.getValue(it)}" }
        instrumentation.sendStatus(2, Bundle().apply { putString("stream", "$stream\n") })
    }

    private fun nodePairOutcome(mode: String, outcome: String) {
        instrumentation.sendStatus(2, Bundle().apply {
            putString("stream", "NODE_PAIR_${mode}_OUTCOME_${outcome}\n")
        })
    }

    /** Code-only record; fixture text, node identifiers and screenshots stay local. */
    private fun precommitReadReceipt(mode: String, stage: String,
        truth: SmokeEditorActivity.RelativeNodePairSnapshot?,
        read: SmokeEditorActivity.RelativePrecommitReadSnapshot?, product: Product?,
        status: Relative?, before: MaskedAccessibilityMetadata?,
        after: MaskedAccessibilityMetadata?) {
        val a = truth?.original
        val b = truth?.alternate
        fun textKind(value: String?): String = when (value) {
            null -> "NULL"
            "" -> "EMPTY"
            resultText -> "SAVED"
            else -> "OTHER"
        }
        val metadataSame = before != null && after != null &&
            after.node != before.node && after.root == before.root &&
            after.windowId == before.windowId && after.packageName == before.packageName &&
            after.nodeClass == before.nodeClass && after.viewId == before.viewId &&
            after.uniqueId == before.uniqueId
        val stream = "PRECOMMIT_PAIR_${mode}_${stage}" +
            "_A_${textKind(a?.text)}_CARET_${a?.selectionStart ?: -1}" +
            "_${a?.selectionEnd ?: -1}_FOCUS_${bit(a?.focused == true)}" +
            "_ACTIVE_${bit(a?.inputActive == true)}" +
            "_CALLS_${a?.commitCalls ?: -1}_APPLIED_${a?.appliedCommits ?: -1}" +
            "_B_${textKind(b?.text)}_CARET_${b?.selectionStart ?: -1}" +
            "_${b?.selectionEnd ?: -1}_FOCUS_${bit(b?.focused == true)}" +
            "_ACTIVE_${bit(b?.inputActive == true)}" +
            "_CALLS_${b?.commitCalls ?: -1}_APPLIED_${b?.appliedCommits ?: -1}" +
            "_BOUNDS_SAME_${bit(a != null && b != null && sameNodePairBounds(a, b))}" +
            "_READS_A_${read?.originalStyledReads ?: -1}" +
            "_B_${read?.alternateStyledReads ?: -1}" +
            "_TRIGGER_${read?.triggerRead ?: -1}" +
            "_SAMPLE_${textKind(read?.sampleText)}" +
            "_OFFSET_${read?.sampleOffset ?: -2}" +
            "_CARET_${read?.sampleStart ?: -1}_${read?.sampleEnd ?: -1}" +
            "_MATCHED_${bit(read?.sampleMatchedOriginal == true)}" +
            "_RETURNED_${bit(read?.sampleReturnedToWriter == true)}" +
            "_SWITCH_BEFORE_RETURN_${bit(read?.switchCompletedBeforeReturn == true)}" +
            "_FOCUSED_AT_RETURN_${read?.focusedAtReturn ?: "MISSING"}" +
            "_SWITCH_${read?.switchState ?: "MISSING"}" +
            "_METADATA_SAME_${bit(metadataSame)}" +
            "_CAPTURES_${product?.captures ?: -1}_COMMITS_${product?.commits ?: -1}" +
            "_STATE_${status?.word("STATE") ?: "MISSING"}" +
            "_SECOND_READ_${status?.word("SECOND_READ") ?: "MISSING"}" +
            "_FIRST_SITE_${status?.word("FIRST_SITE") ?: "MISSING"}" +
            "_FIRST_REASON_${status?.word("FIRST_REASON") ?: "MISSING"}" +
            "_CAPTURE_GEN_${status?.word("CAPTURE_GEN") ?: "MISSING"}" +
            "_FAIL_GEN_${status?.word("FAIL_GEN") ?: "MISSING"}" +
            "_FAIL_STARTED_${status?.word("FAIL_STARTED") ?: "MISSING"}" +
            "_FAIL_INFO_${status?.word("FAIL_INFO") ?: "MISSING"}" +
            "_OLD_SESSION_${status?.word("OLD_SESSION") ?: "MISSING"}" +
            "_EARLY_START_${status?.word("EARLY_START") ?: "MISSING"}" +
            "_EARLY_FINISH_${status?.word("EARLY_FINISH") ?: "MISSING"}" +
            "_EVIDENCE_${status?.word("EVIDENCE") ?: "MISSING"}"
        instrumentation.sendStatus(2, Bundle().apply { putString("stream", "$stream\n") })
    }

    private fun precommitOutcome(mode: String, result: String) {
        instrumentation.sendStatus(2, Bundle().apply {
            putString("stream", "PRECOMMIT_PAIR_${mode}_OUTCOME_$result\n")
        })
    }

    private fun reviewedReceipt(mode: String, stage: String, status: Relative) {
        val keys = listOf("MODE", "SCOPE", "STATE", "STAGE", "REASON", "SOURCE",
            "SECOND_READ", "DISPATCH", "CONFIRMATION", "CAPTURES", "COMMIT_REQUESTS",
            "CONFIRMED", "UNCERTAIN", "COPY_REQUESTS", "PRE_READ_CALLS",
            "POST_READ_CALLS", "FIRST_SITE", "FIRST_REASON")
        val stream = "REVIEWED_INSERT_${mode}_${stage}" + keys.joinToString("") {
            "_${it}_${status.word(it)}"
        }
        instrumentation.sendStatus(2, Bundle().apply { putString("stream", "$stream\n") })
    }

    /** Fixed categories only; no raw editor text, node IDs or screen contents. */
    private fun postreadReceipt(mode: String, stage: String,
        truth: SmokeEditorActivity.RelativeNodePairSnapshot?,
        read: SmokeEditorActivity.RelativePostreadSnapshot?, product: Product?,
        reviewed: Relative?, relative: Relative?, before: MaskedAccessibilityMetadata?,
        after: MaskedAccessibilityMetadata?) {
        val a = truth?.original
        val b = truth?.alternate
        val metadataSame = before != null && after != null && before.node != after.node &&
            before.root == after.root && before.windowId == after.windowId &&
            before.packageName == after.packageName && before.nodeClass == after.nodeClass &&
            before.viewId == after.viewId && before.uniqueId == after.uniqueId
        val stream = "POSTREAD_PAIR_${mode}_${stage}" +
            "_TRANSITION_${truth?.transition ?: "MISSING"}" +
            "_A_EXACT_${bit(a?.text == resultText)}_CARET_END_${bit(a?.let {
                it.selectionStart == resultText.length && it.selectionEnd == resultText.length } == true)}" +
            "_FOCUS_${bit(a?.focused == true)}_ACTIVE_${bit(a?.inputActive == true)}" +
            "_CALLS_${a?.commitCalls ?: -1}_APPLIED_${a?.appliedCommits ?: -1}" +
            "_B_EXACT_${bit(b?.text == resultText)}_CARET_END_${bit(b?.let {
                it.selectionStart == resultText.length && it.selectionEnd == resultText.length } == true)}" +
            "_FOCUS_${bit(b?.focused == true)}_ACTIVE_${bit(b?.inputActive == true)}" +
            "_CALLS_${b?.commitCalls ?: -1}_APPLIED_${b?.appliedCommits ?: -1}" +
            "_BOUNDS_SAME_${bit(a != null && b != null && sameNodePairBounds(a, b))}" +
            "_READS_A_${read?.originalStyledReads ?: -1}_B_${read?.alternateStyledReads ?: -1}" +
            "_SAMPLE_EXACT_${bit(read?.sampleText == resultText)}" +
            "_OFFSET_${read?.sampleOffset ?: -2}" +
            "_CARET_${read?.sampleStart ?: -1}_${read?.sampleEnd ?: -1}" +
            "_MATCHED_${bit(read?.sampleMatchedOriginal == true)}" +
            "_RETURNED_${bit(read?.sampleReturnedToWriter == true)}" +
            "_SWITCH_BEFORE_RETURN_${bit(read?.switchCompletedBeforeReturn == true)}" +
            "_FOCUS_AT_RETURN_${read?.focusedAtReturn ?: "MISSING"}" +
            "_READ_CONNECTION_CURRENT_${bit(read != null && a != null &&
                read.readConnectionId == a.lastCommitConnectionId)}" +
            "_SAMPLE_MS_${read?.sampleAtMs ?: -1}" +
            "_RETURN_MS_${read?.returnedAtMs ?: -1}" +
            "_ROTATE_MS_${read?.rotatedAtMs ?: -1}" +
            "_HELD_SELECTION_${read?.heldSelectionCallbacks ?: -1}" +
            "_HELD_EVENT_${read?.heldSelectionEvents ?: -1}" +
            "_RELEASED_${bit(read?.heldSelectionReleased == true)}" +
            "_HOOK_${read?.state ?: "MISSING"}_METADATA_SAME_${bit(metadataSame)}" +
            "_CAPTURES_${product?.captures ?: -1}_COMMITS_${product?.commits ?: -1}" +
            "_REVIEWED_${reviewed?.word("STATE") ?: "MISSING"}" +
            "_SOURCE_${reviewed?.word("SOURCE") ?: "MISSING"}" +
            "_RELATIVE_${relative?.word("STATE") ?: "MISSING"}" +
            "_FIRST_SITE_${relative?.word("POSTCOMMIT_FIRST_SITE") ?: "MISSING"}" +
            "_FIRST_REASON_${relative?.word("POSTCOMMIT_FIRST_REASON") ?: "MISSING"}"
        instrumentation.sendStatus(2, Bundle().apply { putString("stream", "$stream\n") })
    }

    private fun postreadOutcome(mode: String, outcome: String) {
        instrumentation.sendStatus(2, Bundle().apply {
            putString("stream", "POSTREAD_PAIR_${mode}_OUTCOME_$outcome\n")
        })
    }

    private fun assertTarget(fixture: Fixture, text: String, start: Int, end: Int) {
        instrumentation.runOnMainSync { assertTrue("OWN_RELATIVE_TARGET_MISMATCH",
            fixture.target.text.toString() == text && fixture.target.selectionStart == start &&
                fixture.target.selectionEnd == end && fixture.source.text.toString() == sourceText) }
    }
    private fun assertTargetText(fixture: Fixture, text: String) {
        instrumentation.runOnMainSync { assertTrue("OWN_RELATIVE_TARGET_TEXT_MISMATCH",
            fixture.target.text.toString() == text && fixture.source.text.toString() == sourceText) }
    }

    /** Read the entire owned result panel in one passive tree walk per bounded attempt. */
    private fun awaitTerminalResultUi(code: String) {
        val deadline = SystemClock.elapsedRealtime() + 2_000L
        while (true) {
            val sample = sampleTerminalResultUi()
            if (sample.insertUsable || sample.editUsable)
                fail("${code}_WRITE_REEXPOSED_${sample.flags()}")
            if (sample.retained) return
            if (SystemClock.elapsedRealtime() >= deadline)
                fail("${code}_${sample.flags()}")
            SystemClock.sleep(80)
        }
    }

    /** A precommit refusal may retain Insert and Edit; sample recovery controls together. */
    private fun awaitFirstReadRefusedResultUi(): TerminalResultUi {
        val deadline = SystemClock.elapsedRealtime() + 2_000L
        while (true) {
            val sample = sampleTerminalResultUi()
            if (sample.retainedAfterRefusal) return sample
            if (SystemClock.elapsedRealtime() >= deadline)
                return sample
            SystemClock.sleep(80)
        }
    }

    private fun sampleTerminalResultUi(): TerminalResultUi {
        val nodes = ownNodes() // One enumeration; every predicate below uses this sample.
        fun unique(name: String): AccessibilityNodeInfo? {
            val matches = nodes.filter { it.viewIdResourceName == "$product:id/$name" }
            if (matches.size > 1) fail("AMBIGUOUS_TERMINAL_OWN_ID_$name")
            return matches.singleOrNull()
        }
        val preview = unique("ready_result_text")
        val cancel = unique("ready_cancel")
        val insert = unique("ready_insert")
        val edit = unique("ready_edit")
        val copy = unique("ready_copy")
        val warningMatches = nodes.filter {
            it.className?.toString() == "android.widget.TextView" &&
                it.text?.toString() == "Check the message box before pasting." &&
                it.isVisibleToUser
        }
        val windowIds = listOfNotNull(preview, cancel, insert, edit, copy).map { it.windowId }
        val previewText = preview?.text?.toString()
        val previewTextKind = when {
            preview == null -> "ABSENT"
            previewText == null -> "NULL"
            previewText.isEmpty() -> "EMPTY"
            previewText == resultText -> "EXACT"
            else -> "OTHER"
        }
        return TerminalResultUi(preview != null, preview?.isVisibleToUser == true,
            previewTextKind, previewText == resultText,
            cancel != null, cancel?.let(::usable) == true,
            insert != null, insert?.isEnabled == true, insert?.let(::usable) == true,
            edit != null, edit?.isEnabled == true, edit?.let(::usable) == true,
            copy != null, copy?.let(::usable) == true,
            windowIds.isNotEmpty() && windowIds.distinct().size == 1,
            warningMatches.size == 1 && warningMatches.single().windowId == preview?.windowId)
    }

    private fun productState(): Product {
        val lines = diagnostics()
        fun count(name: String): Int = field(lines, name).toIntOrNull()?.takeIf {
            it in 0..100_000
        } ?: throw AssertionError("BAD_PRODUCT_COUNT_$name")
        return Product(field(lines, "Draft phase"), field(lines, "Experiment phase"),
            field(lines, "Commit confirmation"),
            count("Unbound recording proof count"), count("Destination capture count"),
            count("Commit request count"), field(lines, "Overlay cleanup pending") == "true",
            if (focusedEmpty != null) count("Focus queries issued") else 0)
    }

    private fun relative(): Relative {
        val descriptor = automation().executeShellCommand("$service --relative-empty-insert-status")
        val line = ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use {
            it.lineSequence().take(5).map(String::trim).singleOrNull { value ->
                value.startsWith("RELATIVE_EMPTY_V1 ")
            }
        } ?: throw AssertionError("RELATIVE_EMPTY_STATUS_MISSING")
        val entries = line.removePrefix("RELATIVE_EMPTY_V1 ").split(' ').map {
            val parts = it.split('=', limit = 2)
            if (parts.size != 2 || !Regex("[A-Z_]+").matches(parts[0]) ||
                !Regex("[A-Z0-9_-]+").matches(parts[1]))
                throw AssertionError("RELATIVE_EMPTY_STATUS_UNSAFE")
            parts[0] to parts[1]
        }
        assertTrue("RELATIVE_EMPTY_STATUS_DUPLICATE", entries.map { it.first }.distinct().size ==
            entries.size)
        return Relative(entries.toMap())
    }

    private fun reviewed(): Relative {
        val descriptor = automation().executeShellCommand("$service --karrot-reviewed-insert-status")
        val line = ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use {
            it.lineSequence().take(8).map(String::trim).singleOrNull { value ->
                value.startsWith("KARROT_REVIEWED_INSERT_V1 ")
            }
        } ?: throw AssertionError("REVIEWED_INSERT_STATUS_MISSING")
        val entries = line.removePrefix("KARROT_REVIEWED_INSERT_V1 ").split(' ').map {
            val parts = it.split('=', limit = 2)
            if (parts.size != 2 || !Regex("[A-Z_]+").matches(parts[0]) ||
                !Regex("[A-Z0-9_-]+").matches(parts[1]))
                throw AssertionError("REVIEWED_INSERT_STATUS_UNSAFE")
            parts[0] to parts[1]
        }
        assertTrue("REVIEWED_INSERT_STATUS_DUPLICATE",
            entries.map { it.first }.distinct().size == entries.size)
        return Relative(entries.toMap())
    }

    private fun diagnostics(): List<String> {
        val descriptor = automation().executeShellCommand(service)
        return ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use {
            it.lineSequence().take(230).map(String::trim).toList()
        }
    }
    private fun field(lines: List<String>, name: String): String = lines.firstOrNull {
        it.startsWith("$name: ")
    }?.substringAfter(": ")?.trim() ?: throw AssertionError("PRODUCT_DIAGNOSTIC_MISSING_$name")

    private fun ownId(name: String): AccessibilityNodeInfo? {
        require(name in setOf("review_english", "review_confirm", "review_cancel",
            "ready_result_text", "ready_edit", "ready_result_editor", "ready_result_done",
            "ready_result_discard", "ready_insert", "ready_copy", "ready_cancel"))
        val matches = ownNodes().filter { it.viewIdResourceName == "$product:id/$name" }
        if (matches.size > 1) throw AssertionError("AMBIGUOUS_OWN_ID_$name")
        return matches.singleOrNull()
    }
    private fun ownButton(label: String): AccessibilityNodeInfo? {
        require(label in setOf("Ko", "Close", "요", "EN", "Stop", "Cancel"))
        val matches = ownNodes().filter { it.className?.toString() == "android.widget.Button" &&
            (matchesOwnButtonLabel(it.text, label) ||
                (label == "Ko" && it.viewIdResourceName == "$product:id/collapsed_bubble")) &&
            usable(it)
        }
        if (matches.size > 1) throw AssertionError("AMBIGUOUS_OWN_BUTTON_$label")
        return matches.singleOrNull()
    }
    private fun ownNodes(): List<AccessibilityNodeInfo> {
        val found = ArrayList<AccessibilityNodeInfo>()
        for (window in automation().windows) {
            val root = window.getRoot(0) ?: continue
            if (root.packageName?.toString() != product) continue
            val queue = ArrayDeque<AccessibilityNodeInfo>()
            queue.add(root)
            while (queue.isNotEmpty()) {
                val node = queue.removeFirst()
                if (node.packageName?.toString() != product) continue
                found.add(node)
                for (index in 0 until node.childCount) node.getChild(index)?.let(queue::addLast)
            }
        }
        return found
    }
    private fun clickOwnId(name: String) {
        val node = await("OWN_CONTROL_NOT_READY_$name") { ownId(name)?.takeIf(::usable) }
        assertTrue("OWN_CONTROL_CLICK_FAILED_$name",
            node.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }
    private fun clickOwnButton(label: String) {
        val node = await("OWN_BUTTON_NOT_READY_$label") { ownButton(label) }
        assertTrue("OWN_BUTTON_CLICK_FAILED_$label",
            node.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }
    private fun usable(node: AccessibilityNodeInfo): Boolean =
        node.isVisibleToUser && node.isEnabled && node.isClickable
    private fun report(code: String) {
        val status = relative()
        instrumentation.sendStatus(2, Bundle().apply {
            putString("stream", "RELATIVE_EMPTY_GATE_$code" +
                "_STATE_${status.word("STATE")}_REASON_${status.word("REASON")}" +
                "_ORIGIN_${status.word("ORIGIN")}_READS_${status.word("READS")}" +
                "_CURRENT_${status.word("CURRENT_SOURCE")}_${status.word("CURRENT_SHAPE")}" +
                "_${status.word("CURRENT_POSITION")}_${status.word("CURRENT_COMPOSITION")}" +
                "_UNRESOLVED_${status.word("UNRESOLVED")}" +
                "_EVENT_${status.word("EVENT_WITNESS")}" +
                "_CONFIRMATION_${status.word("CONFIRMATION_SOURCE")}\n")
        })
    }
    private fun only(flag: String) = assumeTrue("WRONG_RELATIVE_INSERT_CASE",
        InstrumentationRegistry.getArguments().getString(flag) == "true")
    private fun selectedSwiftKey(): Boolean = Settings.Secure.getString(
        instrumentation.context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) == swiftKey
    private fun defaultImeVisible(): Boolean = automation().windows.any {
        it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD &&
            it.displayId == Display.DEFAULT_DISPLAY
    }
    private fun automation(): UiAutomation = instrumentation.getUiAutomation(
        UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        ?: throw AssertionError("UI_AUTOMATION_UNAVAILABLE")
    private fun <T : Any> await(code: String, timeoutMs: Long = 8_000,
        probe: () -> T?): T {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            probe()?.let { return it }
            SystemClock.sleep(80)
        }
        fail(code)
    }

    private fun fail(code: String): Nothing {
        val status = runCatching { relative() }.getOrNull()
        val product = runCatching { productState() }.getOrNull()
        var local = "OWNER_0_SOURCE_FOCUS_0_TARGET_FOCUS_0_TARGET_EMPTY_0"
        var hook = "UNAVAILABLE"
        var suffix = "UNAVAILABLE"
        var calls = "UNKNOWN"
        instrumentation.runOnMainSync {
            val activity = SmokeEditorActivity.current.get()
            if (activity != null) {
                val source = activity.probeOriginalEditor()
                val target = activity.relativeReadEditor()
                local = "OWNER_1_SOURCE_FOCUS_${bit(source.isFocused)}" +
                    "_TARGET_FOCUS_${bit(target?.isFocused == true)}" +
                    "_TARGET_EMPTY_${bit(target?.text?.isEmpty() == true)}"
                hook = activity.relativeInsertFirstReadMutationState()
                suffix = activity.relativeInsertHiddenSuffixState()
                calls = activity.relativeInsertCommitCounts()?.let { "${it.first}_${it.second}" }
                    ?: "UNKNOWN"
            }
        }
        val evidence = "${code}_RELATIVE_${status?.word("STATE") ?: "UNAVAILABLE"}" +
            "_${status?.word("REASON") ?: "UNAVAILABLE"}" +
            "_ORIGIN_${status?.word("ORIGIN") ?: "UNAVAILABLE"}" +
            "_READS_${status?.word("READS") ?: "UNAVAILABLE"}" +
            "_CURRENT_${status?.word("CURRENT_SOURCE") ?: "UNAVAILABLE"}" +
            "_${status?.word("CURRENT_SHAPE") ?: "UNAVAILABLE"}" +
            "_${status?.word("CURRENT_POSITION") ?: "UNAVAILABLE"}" +
            "_${status?.word("CURRENT_COMPOSITION") ?: "UNAVAILABLE"}" +
            "_UNRESOLVED_${status?.word("UNRESOLVED") ?: "UNAVAILABLE"}" +
            "_POSTREAD_${status?.word("LAST_POSTREAD") ?: "UNAVAILABLE"}" +
            "_EVENT_${status?.word("EVENT_WITNESS") ?: "UNAVAILABLE"}" +
            "_CONFIRMATION_${status?.word("CONFIRMATION_SOURCE") ?: "UNAVAILABLE"}" +
            "_GEN_SAME_${bit(status != null && firstInsertRelative != null &&
                status.word("GENERATION") == firstInsertRelative?.word("GENERATION"))}" +
            "_UPDATES_DELTA_${boundedDelta(status?.word("UPDATES")?.toIntOrNull(),
                firstInsertRelative?.word("UPDATES")?.toIntOrNull())}" +
            "_DRAFT_${product?.phase ?: "UNAVAILABLE"}" +
            "_CAPTURES_${product?.captures ?: -1}_COMMITS_${product?.commits ?: -1}" +
            "_${local}_HOOK_${hook}_SUFFIX_${suffix}_FIXTURE_CALLS_${calls}" +
            "_${runCatching { firstInsertOracle() }.getOrDefault("FIRST_ORACLE_ERROR")}" +
            "_IME_${bit(runCatching { defaultImeVisible() }.getOrDefault(false))}" +
            "_SWIFTKEY_${bit(selectedSwiftKey())}"
        instrumentation.sendStatus(2, Bundle().apply {
            putString("stream", "RELATIVE_EMPTY_GATE_FAILURE_$evidence\n")
        })
        throw AssertionError(evidence)
    }

    private fun bit(value: Boolean): Int = if (value) 1 else 0

    private fun boundedDelta(current: Int?, before: Int?): String = when {
        current == null || before == null -> "UNKNOWN"
        current < before -> "NEGATIVE"
        current == before -> "ZERO"
        current == before + 1 -> "ONE"
        else -> "TWO_PLUS"
    }

    private fun firstInsertOracle(): String {
        val fixture = firstInsertFixture ?: return "FIRST_ORACLE_NOT_ARMED"
        val before = firstInsertBaseline ?: return "FIRST_ORACLE_BASELINE_MISSING"
        var outcome = "FIRST_ORACLE_UNAVAILABLE"
        instrumentation.runOnMainSync {
            val target = fixture.target
            val current = fixture.activity.relativeInsertDiagnostic()
            val exact = target.text.toString() == resultText
            val caret = target.selectionStart == resultText.length &&
                target.selectionEnd == resultText.length
            val sourceUnchanged = fixture.source.text.toString() == sourceText
            val targetFocused = target.isFocused
            val counters = if (current == null) "_DIAGNOSTIC_UNAVAILABLE" else
                "_CONNECTION_DELTA_${boundedDelta(current.connections, before.connections)}" +
                    "_SELECTION_DELTA_${boundedDelta(current.selectionCallbacks,
                        before.selectionCallbacks)}" +
                    "_SELECTION_CATEGORY_${current.selectionCategory}" +
                    "_BATCH_BEGIN_DELTA_${boundedDelta(current.totalBegins,
                        before.totalBegins)}" +
                    "_BATCH_END_DELTA_${boundedDelta(current.totalEnds, before.totalEnds)}" +
                    "_LATEST_BEGIN_DELTA_${boundedDelta(current.latestBegins,
                        before.latestBegins)}" +
                    "_LATEST_BEGIN_TRUE_DELTA_${boundedDelta(current.latestBeginReturnedTrue,
                        before.latestBeginReturnedTrue)}" +
                    "_LATEST_END_DELTA_${boundedDelta(current.latestEnds, before.latestEnds)}" +
                    "_LATEST_END_TRUE_DELTA_${boundedDelta(current.latestEndReturnedTrue,
                        before.latestEndReturnedTrue)}" +
                    "_LATEST_CALL_DEPTH_${when (current.latestCallDepth) { 0 -> "ZERO"; 1 -> "ONE";
                        else -> "TWO_PLUS" }}" +
                    "_BEGIN_RESULT_${current.latestBeginResult}" +
                    "_END_RESULT_${current.latestEndResult}"
            outcome = "FIRST_EXACT_${bit(exact)}_CARET_${bit(caret)}" +
                "_SOURCE_${bit(sourceUnchanged)}_TARGET_FOCUS_${bit(targetFocused)}" +
                counters
        }
        return outcome
    }
}
