package com.koscribe.prototype

/** Classifies only a bounded read result. A relative local zero is not an independent absolute caret. */
internal enum class KarrotReadOnlyDecisionResult {
    EMPTY_RELATIVE_LOCAL_ZERO,
    EMPTY_ABSOLUTE_ZERO,
    NONEMPTY_REJECTED,
    LOCAL_CARET_NOT_ZERO,
    COMPOSING_REJECTED,
    EMPTY_OFFSET_OTHER;

    companion object {
        fun classify(length: Int, offset: Int, selectionStart: Int, selectionEnd: Int,
            composing: Boolean): KarrotReadOnlyDecisionResult = when {
            // Reject content before interpreting any of its other metadata.
            length != 0 -> NONEMPTY_REJECTED
            composing -> COMPOSING_REJECTED
            selectionStart != 0 || selectionEnd != 0 -> LOCAL_CARET_NOT_ZERO
            offset == -1 -> EMPTY_RELATIVE_LOCAL_ZERO
            offset == 0 -> EMPTY_ABSOLUTE_ZERO
            else -> EMPTY_OFFSET_OTHER
        }
    }
}
