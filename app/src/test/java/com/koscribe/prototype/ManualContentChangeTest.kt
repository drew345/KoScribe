package com.koscribe.prototype

import android.view.accessibility.AccessibilityEvent as Event
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ManualContentChangeTest {
    private val editor = EditorSnapshot("chat.app", 7, "node-42", "chat.app:id/message",
        "EditText", 21, 1, "beforeafter", 0, 6, 6, false)

    private fun preparedGuard(): Pair<SessionGuard, String> {
        val guard = SessionGuard()
        val id = guard.begin(OutputMode.POLITE, editor, 100)!!.id
        assertTrue(guard.publish(id, "곧 도착할게요."))
        return guard to id
    }

    private fun SessionGuard.notice(id: String, changeTypes: Int,
        eventType: Int = Event.TYPE_WINDOW_CONTENT_CHANGED, ordinaryManual: Boolean = true) {
        if (!ManualContentChange.deferToFinalRead(ordinaryManual, eventType, changeTypes))
            invalidate(id)
    }

    @Test fun generalUpdatesLeaveAnUnchangedEditorEligibleForExactlyOneReservation() {
        val (guard, id) = preparedGuard()
        guard.notice(id, Event.CONTENT_CHANGE_TYPE_UNDEFINED)
        guard.notice(id, Event.CONTENT_CHANGE_TYPE_SUBTREE)
        assertEquals(GuardDecision.Ready, guard.reserveCommit(id, editor, 200))
        guard.notice(id, Event.CONTENT_CHANGE_TYPE_SUBTREE)
        assertEquals(GuardDecision.Refused(GuardFailure.ALREADY_ATTEMPTED),
            guard.reserveCommit(id, editor, 201))
    }

    @Test fun genericNoticeStillRequiresTheSameTargetContextAndCollapsedCaret() {
        val changes = listOf(
            editor.copy(uniqueNodeId = "other") to GuardFailure.TARGET_CHANGED,
            editor.copy(windowId = 8) to GuardFailure.TARGET_CHANGED,
            editor.copy(surroundingText = "BEFOREafter") to GuardFailure.CONTEXT_CHANGED,
            editor.copy(selectionStart = 5, selectionEnd = 5) to GuardFailure.SELECTION_CHANGED,
            editor.copy(selectionEnd = 7) to GuardFailure.SELECTION_CHANGED,
            editor.copy(composing = true) to GuardFailure.COMPOSING,
            null to GuardFailure.TARGET_CHANGED
        )
        for ((observed, failure) in changes) {
            val (guard, id) = preparedGuard()
            guard.notice(id, Event.CONTENT_CHANGE_TYPE_SUBTREE)
            assertEquals(GuardDecision.Refused(failure), guard.reserveCommit(id, observed, 200))
            assertFalse(guard.session(id)!!.attempted)
        }
    }

    @Test fun specificMixedAndUnknownContentChangesInvalidateEvenWhenFollowedByAGenericUpdate() {
        for (mask in listOf(Event.CONTENT_CHANGE_TYPE_TEXT, Event.CONTENT_CHANGE_TYPE_ERROR,
            Event.CONTENT_CHANGE_TYPE_CONTENT_INVALID, Event.CONTENT_CHANGE_TYPE_PANE_TITLE,
            Event.CONTENT_CHANGE_TYPE_PANE_APPEARED, Event.CONTENT_CHANGE_TYPE_PANE_DISAPPEARED,
            Event.CONTENT_CHANGE_TYPE_SUBTREE or Event.CONTENT_CHANGE_TYPE_TEXT, Int.MIN_VALUE)) {
            val (guard, id) = preparedGuard()
            guard.notice(id, mask)
            guard.notice(id, Event.CONTENT_CHANGE_TYPE_UNDEFINED)
            assertEquals(GuardDecision.Refused(GuardFailure.TARGET_CHANGED),
                guard.reserveCommit(id, editor, 200))
        }
    }

    @Test fun explicitChangesAndOtherRoutesKeepExistingInvalidation() {
        for (type in listOf(Event.TYPE_VIEW_TEXT_CHANGED, Event.TYPE_VIEW_TEXT_SELECTION_CHANGED,
            Event.TYPE_WINDOWS_CHANGED, Event.TYPE_WINDOW_STATE_CHANGED, Event.TYPE_VIEW_FOCUSED)) {
            val (guard, id) = preparedGuard()
            guard.notice(id, Event.CONTENT_CHANGE_TYPE_UNDEFINED, eventType = type)
            guard.notice(id, Event.CONTENT_CHANGE_TYPE_SUBTREE)
            assertEquals(GuardDecision.Refused(GuardFailure.TARGET_CHANGED),
                guard.reserveCommit(id, editor, 200))
        }
        val (guard, id) = preparedGuard()
        guard.notice(id, Event.CONTENT_CHANGE_TYPE_SUBTREE, ordinaryManual = false)
        assertEquals(GuardDecision.Refused(GuardFailure.TARGET_CHANGED),
            guard.reserveCommit(id, editor, 200))
    }
}
