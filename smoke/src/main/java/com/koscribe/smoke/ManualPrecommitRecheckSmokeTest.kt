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
import android.provider.Settings
import android.view.Display
import android.view.WindowInsets
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** One explicit manual Insert in owned editors; never clicks Copy, Send, or an external app. */
@RunWith(AndroidJUnit4::class)
class ManualPrecommitRecheckSmokeTest {
    private val product = "com.koscribe.prototype"
    private val fixturePackage = "com.koscribe.smoke"
    private val swiftKey = "com.touchtype.swiftkey/com.touchtype.KeyboardService"
    private val expectedEnglish = "Hello, I will arrive in ten minutes."
    private val result = "안녕하세요. 10분 후에 도착할게요."
    private val prefix = "왼🙂 "
    private val suffix = " 오른🌙"
    private val alternateText = "다른🏠"
    private val flags = setOf("manualPrecommitSwitchReady", "manualPrecommitCaretReady",
        "manualPrecommitControlReady")
    private lateinit var instrumentation: Instrumentation
    private var sessionStarted = false
    private var manualFixture = false

    private data class State(val arm: String, val draft: String, val phase: String,
        val captures: Int, val commits: Int, val confirmation: String, val proofs: Int,
        val cleanup: Boolean, val auto: Boolean, val speech: Boolean, val translation: Boolean,
        val stableAuto: Boolean, val surfaceOff: Boolean, val karrotService: Boolean,
        val karrotEmpty: Boolean, val karrotNoRead: Boolean,
        val fixture: Boolean, val idle: String, val mismatch: String, val receipt: String,
        val focusQueries: Int)
    private data class Fixture(val activity: SmokeEditorActivity, val source: EditText,
        val original: EditText, val alternate: EditText)
    private data class ControlReceiver(val exactOnce: Boolean, val copies: Int,
        val originalCaretStart: Int, val originalCaretEnd: Int, val originalFocused: Boolean,
        val alternateUnchanged: Boolean, val sourceUnchanged: Boolean)
    private enum class Change { SWITCH_FIELD, MOVE_CARET }

    @Before fun requireExactOwnedSample() {
        instrumentation = InstrumentationRegistry.getInstrumentation()
        val args = InstrumentationRegistry.getArguments()
        assumeTrue("MANUAL_RECHECK_REQUIRES_ONE_OPT_IN",
            flags.count { args.getString(it) == "true" } == 1 &&
                args.keySet().none { it.endsWith("Ready") && it !in flags &&
                    args.getString(it) == "true" })
        assertEquals("WRONG_FIXTURE_PACKAGE", fixturePackage, instrumentation.context.packageName)
        val baseline = state()
        manualFixture = baseline.fixture
        assertTrue("WRONG_PRODUCT_CONFIGURATION", baseline.arm == "REVIEW" &&
            baseline.draft == "NONE" && !baseline.cleanup && !baseline.auto &&
            !baseline.speech && !baseline.translation && !baseline.stableAuto &&
            baseline.surfaceOff && !baseline.karrotService && !baseline.karrotEmpty &&
            !baseline.karrotNoRead &&
            selectedSwiftKey())
        assertEquals("MIC_PERMISSION_REQUIRED", PackageManager.PERMISSION_GRANTED,
            instrumentation.context.packageManager.checkPermission(
                Manifest.permission.RECORD_AUDIO, product))
        val ui = automation()
        val info = ui.serviceInfo
        info.flags = info.flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
            AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
        ui.serviceInfo = info
    }

    @After fun cancelOwnedDraftOnFailure() {
        if (!::instrumentation.isInitialized || !sessionStarted) return
        if (state().draft == "NONE") {
            sessionStarted = false
            return
        }
        // Only a visible KoScribe Cancel can close the draft; never Stop, Copy, or Insert again.
        val cancel = ownId("instagram_preview_cancel") ?: ownId("review_cancel") ?:
            ownId("ready_cancel") ?: ownButton("Cancel")
        assertTrue("OWN_CANCEL_UNAVAILABLE_AFTER_FAILURE", cancel != null &&
            cancel.isVisibleToUser && cancel.isEnabled && cancel.isClickable &&
            cancel.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        await("OWN_DRAFT_NOT_CLEAN_AFTER_FAILURE", 3_000) {
            true.takeIf { state().draft == "NONE" }
        }
        sessionStarted = false
    }

    @Test fun finalReadSwitchRefusesBeforeEitherEditorReceivesAWrite() {
        only("manualPrecommitSwitchReady")
        changedDuringFinalReadRefuses(Change.SWITCH_FIELD)
    }

    @Test fun finalReadCaretMoveRefusesBeforeEitherEditorReceivesAWrite() {
        only("manualPrecommitCaretReady")
        changedDuringFinalReadRefuses(Change.MOVE_CARET)
    }

    private fun changedDuringFinalReadRefuses(change: Change) {
        val fixture = launchAndSeed()
        val before = state()
        prepareSampleAndChooseOriginal(fixture, before)
        arm(fixture, change)
        clickOwnId("ready_insert") // Exactly one manual action.
        val refused = await("POST_READ_REFUSAL_NOT_OBSERVED", 8_000) { state().takeIf {
            it.captures == before.captures + 1 && it.confirmation == "REFUSED" &&
                it.phase == "REVIEW_READY" && it.receipt.contains("OUTCOME=REFUSED")
        } }
        val proof = fixture.activity.manualRecheckReceipt()
        assertEquals("ORIGINAL_STYLED_READ_COUNT", 2, proof.originalStyledReads)
        assertEquals("CHANGE_WAS_NOT_ON_FINAL_READ", 2, proof.triggerRead)
        assertTrue("STALE_ORIGINAL_SAMPLE_NOT_OBTAINED", proof.sampleBeforeSwitch)
        assertTrue("FINAL_SAMPLE_WAS_NOT_ORIGINAL", proof.sampleMatchedOriginal)
        assertEquals("STALE_SAMPLE_START_CARET_CHANGED", prefix.length, proof.sampleCaretStart)
        assertEquals("STALE_SAMPLE_END_CARET_CHANGED", prefix.length, proof.sampleCaretEnd)
        if (change == Change.SWITCH_FIELD) {
            assertTrue("ALTERNATE_FOCUS_NOT_SET_DURING_READ", proof.switchedToAlternate)
            assertTrue("SWITCH_DID_NOT_COMPLETE_BEFORE_SAMPLE_RETURN", proof.switchCompletedBeforeReturn)
            assertTrue("UNEXPECTED_CARET_MUTATION", !proof.caretMoved)
        } else {
            assertTrue("CARET_DID_NOT_MOVE_DURING_READ", proof.caretMoved)
            assertTrue("CARET_MOVE_DID_NOT_COMPLETE_BEFORE_SAMPLE_RETURN",
                proof.caretCompletedBeforeReturn)
            assertTrue("UNEXPECTED_EDITOR_SWITCH", !proof.switchedToAlternate)
        }
        assertEquals("ALTERNATE_WAS_READ_AFTER_SWITCH", 0, proof.alternateStyledReads)
        val finalCode = if (change == Change.SWITCH_FIELD)
            Regex("FINAL=NODE_EDITOR_MISMATCH_MANUAL_(SESSION|WINDOW|NODE)_AFTER_READ(?: |$)")
            else Regex("FINAL=NODE_CARET_MISMATCH(?: |$)")
        assertTrue("WRONG_FINAL_REFUSAL_STAGE", refused.receipt.contains("STAGE=FINAL_PRECOMMIT") &&
            refused.receipt.contains("INITIAL=READY") &&
            finalCode.containsMatchIn(refused.receipt) &&
            refused.receipt.contains("COMMIT=NO"))
        assertEquals("WRONG_MANUAL_ATTEMPT_ORDINAL", attemptNumber(before.receipt) + 1,
            attemptNumber(refused.receipt))
        if (change == Change.SWITCH_FIELD)
            assertTrue("POST_READ_MISMATCH_DETAIL_MISSING", refused.mismatch in setOf(
                "MANUAL_SESSION_AFTER_READ", "MANUAL_WINDOW_AFTER_READ", "MANUAL_NODE_AFTER_READ"))
        else {
            assertEquals("CARET_CASE_HIT_IDENTITY_GATE", "NONE", refused.mismatch)
            assertTrue("CARET_CASE_FIRST_FAILURE_WRONG",
                refused.receipt.contains("FIRST=FINAL_PRECOMMIT_OBS_NODE_CARET_MISMATCH"))
        }
        assertEquals("PRODUCT_REQUESTED_A_WRITE", before.commits, refused.commits)
        assertEquals("ORIGINAL_COMMIT_INVOKED", 0, proof.originalCommitCalls)
        assertEquals("ALTERNATE_COMMIT_INVOKED", 0, proof.alternateCommitCalls)
        assertEditorState(fixture, switched = change == Change.SWITCH_FIELD,
            movedCaret = change == Change.MOVE_CARET)
        // A delayed callback cannot turn this refusal into a write or a confirmation.
        SystemClock.sleep(450)
        val late = state()
        assertEquals("LATE_COMMIT_REQUEST", before.commits, late.commits)
        assertEquals("LATE_REFUSAL_CHANGED", "REFUSED", late.confirmation)
        assertEquals("LATE_ORIGINAL_COMMIT", 0,
            fixture.activity.manualRecheckReceipt().originalCommitCalls)
        assertEquals("LATE_ALTERNATE_COMMIT", 0,
            fixture.activity.manualRecheckReceipt().alternateCommitCalls)
        assertEquals("LATE_ORIGINAL_STYLED_READ", 2,
            fixture.activity.manualRecheckReceipt().originalStyledReads)
        assertEquals("LATE_ALTERNATE_STYLED_READ", 0,
            fixture.activity.manualRecheckReceipt().alternateStyledReads)
        assertTrue("RESULT_WAS_LOST_AFTER_REFUSAL", ownId("ready_result_text")?.text?.toString() == result)
        report(if (change == Change.SWITCH_FIELD) "SWITCH" else "CARET", refused, proof)
        clickOwnId("ready_cancel")
        await("REFUSED_DRAFT_NOT_CLEAN") { state().takeIf { it.draft == "NONE" && !it.cleanup } }
        sessionStarted = false
    }

    @Test fun unchangedEditorStillConfirmsOnePreservingManualInsert() {
        only("manualPrecommitControlReady")
        val fixture = launchAndSeed()
        val before = state()
        prepareSampleAndChooseOriginal(fixture, before)
        arm(fixture, null)
        clickOwnId("ready_insert") // Exactly one manual action.
        try {
            val confirmed = await("UNCHANGED_EDITOR_DID_NOT_CONFIRM", 8_000) {
                val current = state()
                if (manualFixture && current.confirmation in setOf("REFUSED", "UNCERTAIN") &&
                    attemptNumber(current.receipt) == attemptNumber(before.receipt) + 1 &&
                    current.receipt.contains("OUTCOME=${current.confirmation}"))
                    throw AssertionError("FIXTURE_CONTROL_TERMINAL_${current.confirmation}")
                current.takeIf {
                    it.captures == before.captures + 1 && it.commits == before.commits + 1 &&
                        it.confirmation == "CONFIRMED" && it.draft == "NONE" &&
                        it.receipt.contains("OUTCOME=CONFIRMED")
                }
            }
            sessionStarted = false // The draft is already gone; no Cancel is appropriate on assertion failure.
            val proof = fixture.activity.manualRecheckReceipt()
            assertEquals("POSITIVE_MISSING_TWO_STYLED_READS", 2, proof.originalStyledReads)
            assertEquals("POSITIVE_UNEXPECTED_SWITCH", 0, proof.triggerRead)
            assertTrue("POSITIVE_ALTERNATE_FOCUSED", !proof.switchedToAlternate)
            assertEquals("POSITIVE_ALTERNATE_READ", 0, proof.alternateStyledReads)
            assertEquals("POSITIVE_ORIGINAL_COMMIT_COUNT", 1, proof.originalCommitCalls)
            assertEquals("POSITIVE_ALTERNATE_COMMIT_COUNT", 0, proof.alternateCommitCalls)
            assertTrue("POSITIVE_RECEIPT_MISSING", confirmed.receipt.contains("INITIAL=READY") &&
                confirmed.receipt.contains("FINAL=READY") &&
                confirmed.receipt.contains("COMMIT=REQUESTED"))
            assertEquals("WRONG_CONTROL_ATTEMPT_ORDINAL", attemptNumber(before.receipt) + 1,
                attemptNumber(confirmed.receipt))
            assertEditorState(fixture, switched = false)
            report("CONTROL", confirmed, proof)
        } catch (failure: AssertionError) {
            if (manualFixture) reportControlFailure(fixture, before)
            throw failure
        }
    }

    private fun only(flag: String) = assumeTrue("WRONG_MANUAL_RECHECK_CASE",
        InstrumentationRegistry.getArguments().getString(flag) == "true")

    private fun launchAndSeed(): Fixture {
        instrumentation.context.startActivity(Intent(instrumentation.context,
            SmokeEditorActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            putExtra(SmokeEditorActivity.EXTRA_MANUAL_RECHECK_FIXTURE, true)
            putExtra(SmokeEditorActivity.EXTRA_OMIT_PROTECTED_EDITOR, true)
        })
        // A prior invocation may have left the same Activity at the front. Wait for its
        // new intent/resume before seeding so a delayed relaunch cannot disturb the editor.
        instrumentation.waitForIdleSync()
        await("OWN_RECHECK_FIXTURE_NOT_AVAILABLE") {
            SmokeEditorActivity.current.get()?.takeIf {
                it.intent.getBooleanExtra(SmokeEditorActivity.EXTRA_MANUAL_RECHECK_FIXTURE, false) &&
                    it.window.decorView.hasWindowFocus() &&
                    it.manualRecheckOriginalEditor() != null && it.manualRecheckAlternateEditor() != null
            }
        }
        lateinit var fixture: Fixture
        instrumentation.runOnMainSync {
            val activity = SmokeEditorActivity.current.get() ?: throw AssertionError("FIXTURE_MISSING")
            val source = activity.findViewById<EditText>(R.id.local_test_editor)
            val original = activity.manualRecheckOriginalEditor() ?: throw AssertionError("ORIGINAL_MISSING")
            val alternate = activity.manualRecheckAlternateEditor() ?: throw AssertionError("ALTERNATE_MISSING")
            assertTrue("RECHECK_FIXTURE_RESET_FAILED", activity.resetManualPrecommitFixture())
            source.setText("Owned source stays untouched.")
            source.setSelection(source.text.length)
            original.setText(prefix + suffix)
            original.setSelection(prefix.length)
            alternate.setText(alternateText)
            alternate.setSelection(alternateText.length)
            val initial = if (manualFixture) original else source
            assertTrue("INITIAL_EDITOR_FOCUS_FAILED", initial.requestFocus())
            if (!manualFixture)
                (activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                    .showSoftInput(initial, InputMethodManager.SHOW_IMPLICIT)
            fixture = Fixture(activity, source, original, alternate)
        }
        if (manualFixture) awaitInitialFixtureKeyboard(fixture)
        else await("INITIAL_EDITOR_AND_SWIFTKEY_NOT_READY") {
            fixtureNode("local_test_editor")?.takeIf {
                it.isFocused && it.isEditable && it.isVisibleToUser && imeVisible() && selectedSwiftKey()
            }
        }
        return fixture
    }

    /** Request SwiftKey only for the owned original editor, before Ko opens. */
    private fun awaitInitialFixtureKeyboard(fixture: Fixture) {
        var ownerValid = false
        var windowReady = false
        var editorServed = false
        var ownImeVisible = false
        var accessibilityFocus = false
        var requests = 0
        var lastShowAccepted = false
        var nextRequestAt = 0L
        val deadline = SystemClock.elapsedRealtime() + 12_000L
        while (SystemClock.elapsedRealtime() < deadline) {
            instrumentation.runOnMainSync {
                val activity = fixture.activity
                val editor = fixture.original
                val decor = activity.window.decorView
                val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as
                    InputMethodManager
                ownerValid = SmokeEditorActivity.current.get() === activity &&
                    activity.manualRecheckOriginalEditor() === editor
                windowReady = ownerValid && decor.isAttachedToWindow && decor.hasWindowFocus() &&
                    decor.display?.displayId == Display.DEFAULT_DISPLAY &&
                    editor.isAttachedToWindow && editor.windowToken != null && editor.isFocused
                editorServed = windowReady && imm.isActive(editor)
                ownImeVisible = editorServed &&
                    decor.rootWindowInsets?.isVisible(WindowInsets.Type.ime()) == true
                val now = SystemClock.elapsedRealtime()
                if (editorServed && !ownImeVisible && requests < 8 && now >= nextRequestAt) {
                    editor.windowInsetsController?.show(WindowInsets.Type.ime())
                    lastShowAccepted = imm.showSoftInput(editor,
                        InputMethodManager.SHOW_IMPLICIT)
                    requests++
                    nextRequestAt = now + 600L
                }
            }
            if (!ownerValid) break
            if (windowReady && editorServed && ownImeVisible && selectedSwiftKey()) {
                accessibilityFocus = fixtureNode("local_recheck_original_editor")?.let {
                    it.isFocused && it.isEditable && it.isVisibleToUser &&
                        it.textSelectionStart == prefix.length &&
                        it.textSelectionEnd == prefix.length
                } == true
                if (accessibilityFocus && imeVisible()) return
            }
            SystemClock.sleep(80)
        }
        val current = state()
        val evidence = "INITIAL_EDITOR_AND_SWIFTKEY_NOT_READY" +
            "_OWNER_${if (ownerValid) 1 else 0}_WINDOW_${if (windowReady) 1 else 0}" +
            "_SERVED_${if (editorServed) 1 else 0}_OWN_IME_${if (ownImeVisible) 1 else 0}" +
            "_ACCESSIBILITY_${if (accessibilityFocus) 1 else 0}" +
            "_REQUESTS_${requests}_LAST_SHOW_ACCEPTED_${if (lastShowAccepted) 1 else 0}" +
            "_SWIFTKEY_${if (selectedSwiftKey()) 1 else 0}" +
            "_IME_WINDOW_${if (imeVisible()) 1 else 0}"
        instrumentation.sendStatus(2, Bundle().apply {
            putString("stream", "MANUAL_RECHECK_INITIAL_GATE_FAILURE_$evidence " +
                "ARM=${current.arm} DRAFT=${current.draft} PHASE=${current.phase} " +
                "CAPTURES=${current.captures} COMMITS=${current.commits} " +
                "IDLE=${current.idle}\n")
        })
        throw AssertionError(evidence)
    }

    private fun prepareSampleAndChooseOriginal(fixture: Fixture, before: State) {
        await("BUBBLE_NOT_AVAILABLE") { ownButton("Ko") ?: ownButton("Close") }
        if (ownButton("Ko") != null) clickOwnButton("Ko")
        sessionStarted = true
        clickOwnButton("요")
        await("STOP_NOT_AVAILABLE") { ownButton("Stop") }
        await("MIC_PROOF_NOT_OBSERVED") { state().takeIf { it.proofs == before.proofs + 1 } }
        clickOwnButton("Stop")
        if (manualFixture) {
            await("FIXTURE_PREVIEW_NOT_READY") {
                val text = ownId("instagram_preview_text")
                val confirm = ownId("instagram_preview_confirm")
                true.takeIf {
                    text?.isVisibleToUser == true && text.text?.toString() == expectedEnglish &&
                        confirm?.isVisibleToUser == true && confirm.isEnabled && confirm.isClickable &&
                        focusedOriginalOwnedWindow() && imeVisible() && selectedSwiftKey()
                }
            }
            assertEquals("FOCUS_QUERY_BEFORE_TRANSLATE", before.focusQueries, state().focusQueries)
            clickOwnId("instagram_preview_confirm")
        } else {
            await("REVIEW_NOT_READY") { ownId("review_english")?.takeIf {
                it.isEditable && it.isFocused && it.isVisibleToUser &&
                    it.text?.toString() == expectedEnglish
            } }
            clickOwnId("review_confirm")
        }
        await("SAMPLE_RESULT_NOT_READY") { ownId("ready_result_text")?.takeIf {
            it.isVisibleToUser && it.text?.toString() == result && state().draft == "READY" &&
                (!manualFixture || (focusedOriginalOwnedWindow() && imeVisible() && selectedSwiftKey()))
        } }
        if (!manualFixture) {
            instrumentation.runOnMainSync {
                assertTrue("ORIGINAL_FOCUS_REQUEST_FAILED", fixture.original.requestFocus())
                fixture.original.setSelection(prefix.length)
                (fixture.activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                    .showSoftInput(fixture.original, InputMethodManager.SHOW_IMPLICIT)
            }
        }
        await("ORIGINAL_DESTINATION_NOT_SELECTED") {
            fixtureNode("local_recheck_original_editor")?.takeIf { it.isFocused && it.isEditable &&
                it.isVisibleToUser && it.text?.toString() == prefix + suffix &&
                it.textSelectionStart == prefix.length &&
                it.textSelectionEnd == prefix.length && imeVisible() && selectedSwiftKey()
            }
        }
        instrumentation.runOnMainSync {
            assertEquals("SOURCE_CHANGED_BEFORE_INSERT", "Owned source stays untouched.",
                fixture.source.text.toString())
            assertEquals("SOURCE_CARET_CHANGED_BEFORE_INSERT", fixture.source.text.length,
                fixture.source.selectionStart)
            assertEquals("SOURCE_SELECTION_CHANGED_BEFORE_INSERT", fixture.source.selectionStart,
                fixture.source.selectionEnd)
        }
        assertTrue("RESULT_INSERT_NOT_AVAILABLE", ownId("ready_insert")?.let {
            it.isVisibleToUser && it.isEnabled && it.isClickable
        } == true)
        assertEquals("PRE_INSERT_CAPTURE_CHANGED", before.captures, state().captures)
        assertEquals("PRE_INSERT_COMMIT_CHANGED", before.commits, state().commits)
        if (manualFixture) assertFixtureReadyAfterSettle(fixture, before)
    }

    private fun assertFixtureReadyAfterSettle(fixture: Fixture, before: State) {
        SystemClock.sleep(750)
        val settled = state()
        assertEquals("FIXTURE_DRAFT_CHANGED_AFTER_SETTLE", "READY", settled.draft)
        assertEquals("FIXTURE_CAPTURE_BEFORE_INSERT", before.captures, settled.captures)
        assertEquals("FIXTURE_COMMIT_BEFORE_INSERT", before.commits, settled.commits)
        assertEquals("TRANSLATE_FOCUS_QUERY_COUNT", before.focusQueries + 1, settled.focusQueries)
        assertTrue("FIXTURE_FOCUS_OR_KEYBOARD_LOST_AFTER_SETTLE",
            focusedOriginalOwnedWindow() && imeVisible() && selectedSwiftKey())
        val original = fixtureNode("local_recheck_original_editor")
        assertTrue("FIXTURE_ORIGINAL_CHANGED_AFTER_SETTLE", original?.let {
            it.isFocused && it.isEditable && it.isVisibleToUser &&
                it.text?.toString() == prefix + suffix &&
                it.textSelectionStart == prefix.length && it.textSelectionEnd == prefix.length
        } == true)
        assertTrue("FIXTURE_RESULT_CHANGED_AFTER_SETTLE", ownId("ready_result_text")?.let {
            it.isVisibleToUser && it.text?.toString() == result
        } == true)
        assertTrue("FIXTURE_INSERT_UNAVAILABLE_AFTER_SETTLE", ownId("ready_insert")?.let {
            it.isVisibleToUser && it.isEnabled && it.isClickable
        } == true)
        instrumentation.runOnMainSync {
            assertEquals("FIXTURE_SOURCE_CHANGED_AFTER_SETTLE", "Owned source stays untouched.",
                fixture.source.text.toString())
            assertEquals("FIXTURE_SOURCE_CARET_AFTER_SETTLE", fixture.source.text.length,
                fixture.source.selectionStart)
            assertEquals("FIXTURE_SOURCE_SELECTION_AFTER_SETTLE", fixture.source.selectionStart,
                fixture.source.selectionEnd)
        }
    }

    private fun arm(fixture: Fixture, change: Change?) {
        assertTrue("OWN_ORIGINAL_NOT_FOCUSED_BEFORE_INSERT", focusedOriginalOwnedWindow())
        instrumentation.runOnMainSync {
            assertTrue("RECHECK_FIXTURE_ARM_FAILED",
                if (change == Change.MOVE_CARET) fixture.activity.armManualPrecommitCaretMove()
                else fixture.activity.armManualPrecommitRecheck(change == Change.SWITCH_FIELD))
        }
        val receipt = fixture.activity.manualRecheckReceipt()
        assertEquals("STYLED_READ_BEFORE_INSERT", 0, receipt.originalStyledReads)
        assertEquals("COMMIT_BEFORE_INSERT", 0, receipt.originalCommitCalls)
        assertEquals("ALTERNATE_COMMIT_BEFORE_INSERT", 0, receipt.alternateCommitCalls)
        assertTrue("OWN_ORIGINAL_LOST_FOCUS_AFTER_ARM", focusedOriginalOwnedWindow())
    }

    private fun assertEditorState(fixture: Fixture, switched: Boolean, movedCaret: Boolean = false) {
        instrumentation.runOnMainSync {
            assertEquals("SOURCE_CHANGED", "Owned source stays untouched.", fixture.source.text.toString())
            assertEquals("SOURCE_CARET_CHANGED", fixture.source.text.length,
                fixture.source.selectionStart)
            assertEquals("SOURCE_SELECTION_CHANGED", fixture.source.selectionStart,
                fixture.source.selectionEnd)
            assertEquals("ORIGINAL_TEXT_CHANGED", if (switched || movedCaret) prefix + suffix
                else prefix + result + suffix,
                fixture.original.text.toString())
            val expectedCaret = when {
                movedCaret -> (prefix + suffix).length
                switched -> prefix.length
                else -> prefix.length + result.length
            }
            assertEquals("ORIGINAL_CARET_CHANGED", expectedCaret,
                fixture.original.selectionStart)
            assertEquals("ORIGINAL_SELECTION_CHANGED", fixture.original.selectionStart,
                fixture.original.selectionEnd)
            assertEquals("ALTERNATE_TEXT_CHANGED", alternateText, fixture.alternate.text.toString())
            assertEquals("ALTERNATE_CARET_CHANGED", alternateText.length,
                fixture.alternate.selectionStart)
            assertEquals("ALTERNATE_SELECTION_CHANGED", fixture.alternate.selectionStart,
                fixture.alternate.selectionEnd)
            assertEquals("FOCUS_SWITCH_MISMATCH", switched, fixture.alternate.isFocused)
            assertEquals("ORIGINAL_FOCUS_MISMATCH", !switched, fixture.original.isFocused)
        }
    }

    private fun state(): State {
        val descriptor = automation().executeShellCommand(
            "dumpsys activity service com.koscribe.prototype/.KoScribeService")
        val lines = ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use {
            it.lineSequence().take(180).map(String::trim).toList()
        }
        fun field(label: String) = lines.firstOrNull { it.startsWith("$label: ") }
            ?.substringAfter(": ")?.trim() ?: throw AssertionError("PRODUCT_DIAGNOSTIC_MISSING_$label")
        fun count(label: String) = field(label).toIntOrNull()
            ?: throw AssertionError("BAD_PRODUCT_COUNT_$label")
        fun bool(label: String) = when (field(label)) {
            "true" -> true
            "false" -> false
            else -> throw AssertionError("BAD_PRODUCT_FLAG_$label")
        }
        return State(field("Experiment arm"), field("Draft phase"), field("Experiment phase"),
            count("Destination capture count"), count("Commit request count"),
            field("Commit confirmation"), count("Unbound recording proof count"),
            bool("Overlay cleanup pending"), bool("Auto insert enabled"),
            bool("Speech input enabled"), bool("Translation input enabled"),
            bool("Stable overlay auto enabled"),
            field("Review surface probe").startsWith("arm=OFF state=IDLE "),
            bool("Karrot service probe enabled"), bool("Karrot empty connection probe enabled"),
            bool("Karrot no-read probe enabled"), bool("Manual compatibility fixture"),
            field("Last idle refresh"),
            field("Last editor mismatch"),
            field("Manual insert receipt latest"),
            if (bool("Manual compatibility fixture")) count("Focus queries issued") else 0)
    }

    private fun attemptNumber(receipt: String): Int =
        Regex("MANUAL_INSERT_V1 A([0-9]+) ").find(receipt)?.groupValues?.get(1)?.toIntOrNull() ?: 0

    private fun focusedOriginalOwnedWindow(): Boolean {
        val focused = automation().windows.filter {
            it.displayId == Display.DEFAULT_DISPLAY &&
                it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.isFocused
        }.singleOrNull() ?: return false
        val root = focused.getRoot(0) ?: return false
        if (root.packageName?.toString() != fixturePackage || root.windowId != focused.id)
            return false
        val node = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        return node.packageName?.toString() == fixturePackage &&
            node.viewIdResourceName == "$fixturePackage:id/local_recheck_original_editor" &&
            node.isFocused && node.isEditable && node.isEnabled
    }

    private fun report(case: String, state: State, proof: SmokeEditorActivity.ManualRecheckReceipt) {
        instrumentation.sendStatus(0, Bundle().apply {
            putString("stream", "MANUAL_RECHECK_$case ${state.receipt} " +
                "ORIGINAL_READS=${proof.originalStyledReads} ALTERNATE_READS=${proof.alternateStyledReads} " +
                "TRIGGER_READ=${proof.triggerRead} SAMPLE_ORIGINAL=${proof.sampleMatchedOriginal} " +
                "SAMPLE_CARET=${proof.sampleCaretStart}_${proof.sampleCaretEnd} " +
                "FOCUS_B=${proof.switchedToAlternate} BEFORE_RETURN=${proof.switchCompletedBeforeReturn} " +
                "CARET_MOVED=${proof.caretMoved} CARET_BEFORE_RETURN=${proof.caretCompletedBeforeReturn} " +
                "COMMIT_A=${proof.originalCommitCalls} " +
                "COMMIT_B=${proof.alternateCommitCalls}\n")
        })
    }

    /** Fixed code and counts only; no editor contents leave this owned fixture. */
    private fun reportControlFailure(fixture: Fixture, before: State) {
        val current = state()
        val proof = fixture.activity.manualRecheckReceipt()
        lateinit var receiver: ControlReceiver
        instrumentation.runOnMainSync {
            val originalText = fixture.original.text.toString()
            val copies = Regex(Regex.escape(result)).findAll(originalText).count()
            receiver = ControlReceiver(
                exactOnce = originalText == prefix + result + suffix && copies == 1,
                copies = copies,
                originalCaretStart = fixture.original.selectionStart,
                originalCaretEnd = fixture.original.selectionEnd,
                originalFocused = fixture.original.isFocused,
                alternateUnchanged = fixture.alternate.text.toString() == alternateText &&
                    fixture.alternate.selectionStart == alternateText.length &&
                    fixture.alternate.selectionEnd == alternateText.length,
                sourceUnchanged = fixture.source.text.toString() == "Owned source stays untouched." &&
                    fixture.source.selectionStart == fixture.source.text.length &&
                    fixture.source.selectionEnd == fixture.source.text.length)
        }
        instrumentation.sendStatus(0, Bundle().apply {
            putString("stream", "MANUAL_RECHECK_CONTROL_FAILURE ${current.receipt} " +
                "PRODUCT_COMMITS_BEFORE=${before.commits} PRODUCT_COMMITS_AFTER=${current.commits} " +
                "PRODUCT_CONFIRMATION=${current.confirmation} DRAFT=${current.draft} " +
                "EXACT_ONCE=${receiver.exactOnce} RESULT_COPIES=${receiver.copies} " +
                "ORIGINAL_CARET=${receiver.originalCaretStart}_${receiver.originalCaretEnd} " +
                "ORIGINAL_FOCUSED=${receiver.originalFocused} " +
                "ALTERNATE_UNCHANGED=${receiver.alternateUnchanged} " +
                "SOURCE_UNCHANGED=${receiver.sourceUnchanged} " +
                "ORIGINAL_READS=${proof.originalStyledReads} " +
                "ALTERNATE_READS=${proof.alternateStyledReads} " +
                "COMMIT_A=${proof.originalCommitCalls} COMMIT_B=${proof.alternateCommitCalls} " +
                "IME=${imeVisible()} SWIFTKEY=${selectedSwiftKey()}\n")
        })
    }

    private fun ownId(name: String): AccessibilityNodeInfo? {
        require(name in setOf("review_english", "review_confirm", "review_cancel",
            "instagram_preview_text", "instagram_preview_confirm", "instagram_preview_cancel",
            "ready_result_text", "ready_insert", "ready_cancel"))
        val matches = nodes(product).filter {
            it.viewIdResourceName == "$product:id/$name" && it.isVisibleToUser
        }
        if (matches.size > 1) throw AssertionError("AMBIGUOUS_OWN_ID_$name")
        return matches.singleOrNull()
    }

    private fun ownButton(label: String): AccessibilityNodeInfo? {
        require(label in setOf("Ko", "Close", "요", "Stop", "Cancel"))
        val matches = nodes(product).filter {
            it.className?.toString() == "android.widget.Button" && it.isVisibleToUser &&
                it.isEnabled && it.isClickable &&
                (matchesOwnButtonLabel(it.text, label) ||
                    (label == "Ko" && it.viewIdResourceName == "$product:id/collapsed_bubble"))
        }
        if (matches.size > 1) throw AssertionError("AMBIGUOUS_OWN_BUTTON_$label")
        return matches.singleOrNull()
    }

    private fun fixtureNode(name: String): AccessibilityNodeInfo? {
        require(name in setOf("local_test_editor", "local_recheck_original_editor",
            "local_recheck_alternate_editor"))
        val matches = nodes(fixturePackage).filter {
            it.viewIdResourceName == "$fixturePackage:id/$name" && it.isVisibleToUser
        }
        if (matches.size > 1) throw AssertionError("AMBIGUOUS_FIXTURE_NODE_$name")
        return matches.singleOrNull()
    }

    private fun nodes(requested: String): List<AccessibilityNodeInfo> {
        require(requested == product || requested == fixturePackage)
        val result = ArrayList<AccessibilityNodeInfo>()
        for (window in automation().windows) {
            if (window.displayId != Display.DEFAULT_DISPLAY) continue
            val root = window.getRoot(0) ?: continue
            if (root.packageName?.toString() != requested) continue
            val queue = ArrayDeque<AccessibilityNodeInfo>()
            queue.add(root)
            while (queue.isNotEmpty()) {
                val node = queue.removeFirst()
                if (node.packageName?.toString() != requested) continue
                result.add(node)
                for (index in 0 until node.childCount) node.getChild(index)?.let(queue::addLast)
            }
        }
        return result
    }

    private fun clickOwnId(name: String) {
        val node = await("OWN_ID_NOT_AVAILABLE_$name") { ownId(name)?.takeIf {
            it.isEnabled && it.isClickable
        } }
        assertTrue("OWN_ID_CLICK_FAILED_$name", node.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }

    private fun clickOwnButton(label: String) {
        val node = await("OWN_BUTTON_NOT_AVAILABLE_$label") { ownButton(label) }
        assertTrue("OWN_BUTTON_CLICK_FAILED_$label", node.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }

    private fun selectedSwiftKey() = Settings.Secure.getString(
        instrumentation.context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) == swiftKey
    private fun imeVisible() = automation().windows.any {
        it.displayId == Display.DEFAULT_DISPLAY && it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD
    }
    private fun automation(): UiAutomation = instrumentation.getUiAutomation(
        UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        ?: throw AssertionError("UI_AUTOMATION_UNAVAILABLE")

    private fun <T : Any> await(code: String, timeoutMs: Long = 8_000,
        probe: () -> T?): T {
        val end = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < end) {
            probe()?.let { return it }
            SystemClock.sleep(80)
        }
        throw AssertionError(code)
    }
}
