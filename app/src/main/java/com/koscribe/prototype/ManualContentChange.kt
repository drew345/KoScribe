package com.koscribe.prototype

import android.view.accessibility.AccessibilityEvent

/** For target-window notices during precommit. Only the existing final read can authorize a write. */
internal object ManualContentChange {
    fun deferToFinalRead(ordinaryManual: Boolean, eventType: Int, changeTypes: Int): Boolean =
        ordinaryManual && eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            // Exact equality excludes mixed masks, including SUBTREE combined with TEXT.
            (changeTypes == AccessibilityEvent.CONTENT_CHANGE_TYPE_UNDEFINED ||
                changeTypes == AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE)
}
