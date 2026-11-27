package com.koscribe.smoke

import android.content.Context
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.ContentInfo
import android.view.DragEvent
import android.view.KeyEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import android.view.inputmethod.InputContentInfo
import android.view.inputmethod.CompletionInfo
import android.view.inputmethod.CorrectionInfo
import android.view.inputmethod.SurroundingText
import android.view.inputmethod.TextAttribute
import android.widget.EditText
import java.util.ArrayDeque

/**
 * Debug-only receiver for one fixed-phrase, external black-box dictation trial.
 * It observes the editor boundary; a callback does not identify the caller.
 * Neither the trace nor Snapshot contains editor contents, clipboard contents or key codes.
 */
class WisprProbeEditor(context: Context) : EditText(context) {
    data class Snapshot(val events: List<String>, val finalCategory: String,
        val occurrences: Int, val length: Int, val droppedEvents: Int,
        val traceTruncated: Boolean)

    /** The host must install a code-only sink before beginTrace(). */
    var traceSink: ((String) -> Unit)? = null

    /** Read by node and connection creation; the host restarts input after switching modes. */
    var maskedMetadata: Boolean = true

    private val traceLock = Any()
    private val depth = ThreadLocal.withInitial { 0 }
    private val events = ArrayDeque<String>()
    private var traceActive = false
    private var sequence = 0
    private var readEvents = 0
    private var keyOtherEvents = 0
    private var keyPasteEvents = 0
    private var omittedReads = false
    private var omittedKeys = false
    private var omittedTrace = false
    private var droppedEvents = 0
    private var firstEditSeen = false
    private var reportedOccurrence = -1

    init {
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        imeOptions = EditorInfo.IME_ACTION_NONE or EditorInfo.IME_FLAG_NO_EXTRACT_UI or
            EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        importantForContentCapture = View.IMPORTANT_FOR_CONTENT_CAPTURE_NO
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val content = s ?: return
                if (!firstEditSeen) {
                    firstEditSeen = true
                    record("EDIT_FIRST", Kind.IMPORTANT)
                }
                val count = phraseOccurrences(content)
                if (count != reportedOccurrence) {
                    reportedOccurrence = count
                    record("PHRASE_${count.coerceAtMost(2)}${if (count > 2) "PLUS" else ""}",
                        Kind.IMPORTANT)
                }
            }
        })
    }

    /** Starts a new observation without altering the editor or its current selection. */
    fun beginTrace() {
        synchronized(traceLock) {
            events.clear()
            traceActive = true
            sequence = 0
            readEvents = 0
            keyOtherEvents = 0
            keyPasteEvents = 0
            omittedReads = false
            omittedKeys = false
            omittedTrace = false
            droppedEvents = 0
            firstEditSeen = false
            reportedOccurrence = -1
            publish("TRACE_BEGIN_${if (maskedMetadata) "MASKED" else "STANDARD"}")
        }
    }

    /** Ends the bounded window. Later editor callbacks keep normal behavior but are not traced. */
    fun endTrace() {
        synchronized(traceLock) {
            if (traceActive) emit("TRACE_END")
            traceActive = false
        }
    }

    /** The host calls this only after confirming the intended empty field is served. */
    fun markReady() = record("READY", Kind.IMPORTANT)

    /** Call on the UI thread. It inspects the owned field only, then returns codes and counts. */
    fun snapshot(): Snapshot {
        check(Looper.myLooper() == Looper.getMainLooper())
        val content = text
        val count = phraseOccurrences(content)
        val category = when {
            content.isEmpty() -> "EMPTY"
            content.length == FIXED_PHRASE.length && matchesAt(content, 0) -> "EXACT_ONCE"
            wordsOnlyMatch(content) -> "WORDS_ONLY_ONCE"
            count > 1 -> "CONTAINS_MULTIPLE"
            count == 0 -> "OTHER"
            else -> "CONTAINS_ONCE"
        }
        return synchronized(traceLock) {
            Snapshot(events.toList(), category, count, content.length, droppedEvents,
                omittedTrace || omittedReads || omittedKeys || droppedEvents > 0)
        }
    }

    private enum class Kind { IMPORTANT, READ, KEY }

    private fun record(code: String, kind: Kind) {
        synchronized(traceLock) {
            if (!traceActive) return
            when (kind) {
                Kind.READ -> {
                    if (readEvents++ >= MAX_READ_EVENTS) {
                        if (!omittedReads) {
                            omittedReads = true
                            publish("READ_EVENTS_OMITTED")
                        }
                        return
                    }
                }
                Kind.KEY -> {
                    val paste = code.contains("PASTE_SHORTCUT")
                    val seen = if (paste) keyPasteEvents++ else keyOtherEvents++
                    val limit = if (paste) MAX_PASTE_KEY_EVENTS else MAX_OTHER_KEY_EVENTS
                    if (seen >= limit) {
                        if (!omittedKeys) {
                            omittedKeys = true
                            publish("KEY_EVENTS_OMITTED")
                        }
                        return
                    }
                }
                Kind.IMPORTANT -> Unit
            }
            publish(code)
        }
    }

    /** Called under traceLock, including the sink, to preserve callback receipt order. */
    private fun publish(code: String) {
        if (sequence >= MAX_PUBLISHED_EVENTS) {
            if (!omittedTrace) {
                omittedTrace = true
                emit("TRACE_EVENTS_OMITTED")
            }
            return
        }
        emit(code)
    }

    private fun emit(code: String) {
        if (events.size == MAX_TRACE_EVENTS) {
            events.removeFirst()
            droppedEvents++
        }
        val item = "${++sequence}@${SystemClock.uptimeMillis()}:d${depth.get()}:$code"
        events.addLast(item)
        // The host owns persistence; a diagnostic sink must never break editor delegation.
        try { traceSink?.invoke(item) } catch (_: Exception) { }
    }

    private inline fun <T> route(code: String, kind: Kind = Kind.IMPORTANT,
        outcome: (T) -> String = { "DONE" }, operation: () -> T): T {
        record("${code}_ENTER", kind)
        depth.set(depth.get() + 1)
        try {
            val result = operation()
            record("${code}_EXIT_${outcome(result)}", kind)
            return result
        } catch (failure: Throwable) {
            record("${code}_THREW", kind)
            throw failure
        } finally {
            depth.set(depth.get() - 1)
        }
    }

    private inline fun routeBool(code: String, kind: Kind = Kind.IMPORTANT,
        operation: () -> Boolean): Boolean =
        route(code, kind, { if (it) "TRUE" else "FALSE" }, operation)

    private inline fun <T> routeRead(code: String, operation: () -> T?): T? =
        route(code, Kind.READ, { if (it == null) "NULL" else "PRESENT" }, operation)

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        if (!maskedMetadata) return
        // Match the existing RelativeReadEditor fixture's incomplete Karrot-like node.
        info.isFocused = false
        info.isEditable = false
        info.inputType = InputType.TYPE_NULL
        info.setTextSelection(-1, -1)
        info.viewIdResourceName = null
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        val code = when (action) {
            AccessibilityNodeInfo.ACTION_SET_TEXT -> "A11Y_SET_TEXT"
            AccessibilityNodeInfo.ACTION_PASTE -> "A11Y_PASTE"
            else -> return super.performAccessibilityAction(action, arguments)
        }
        return routeBool(code) { super.performAccessibilityAction(action, arguments) }
    }

    override fun onTextContextMenuItem(id: Int): Boolean {
        val code = when (id) {
            android.R.id.paste -> "VIEW_CONTEXT_PASTE"
            android.R.id.pasteAsPlainText -> "VIEW_CONTEXT_PASTE_PLAIN"
            else -> return super.onTextContextMenuItem(id)
        }
        return routeBool(code) { super.onTextContextMenuItem(id) }
    }

    override fun onReceiveContent(payload: ContentInfo): ContentInfo? =
        route("VIEW_RECEIVE_CONTENT", outcome = { if (it == null) "CONSUMED" else "REMAINDER" }) {
            super.onReceiveContent(payload)
        }

    override fun onDragEvent(event: DragEvent): Boolean {
        if (event.action != DragEvent.ACTION_DROP) return super.onDragEvent(event)
        return routeBool("VIEW_DROP") { super.onDragEvent(event) }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return super.dispatchKeyEvent(event)
        val code = if (isPasteShortcut(event)) "VIEW_KEY_PASTE_SHORTCUT" else "VIEW_KEY_OTHER"
        return routeBool(code, Kind.KEY) { super.dispatchKeyEvent(event) }
    }

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        val delegate = super.onCreateInputConnection(outAttrs) ?: return null
        record("IC_CREATED_${if (maskedMetadata) "MASKED" else "STANDARD"}", Kind.IMPORTANT)
        return object : InputConnectionWrapper(delegate, true) {
            override fun getTextBeforeCursor(n: Int, flags: Int): CharSequence? =
                routeRead("IC_GET_BEFORE") { delegate.getTextBeforeCursor(n, flags) }

            override fun getTextAfterCursor(n: Int, flags: Int): CharSequence? =
                routeRead("IC_GET_AFTER") { delegate.getTextAfterCursor(n, flags) }

            override fun getSelectedText(flags: Int): CharSequence? =
                routeRead("IC_GET_SELECTED") {
                    if (maskedMetadata) null else delegate.getSelectedText(flags)
                }

            override fun getSurroundingText(beforeLength: Int, afterLength: Int,
                flags: Int): SurroundingText? = routeRead("IC_GET_SURROUNDING") {
                if (!maskedMetadata) delegate.getSurroundingText(beforeLength, afterLength, flags)
                else {
                    // Same unknown-relative-offset fallback as RelativeReadEditor.
                    val before = getTextBeforeCursor(beforeLength, flags) ?: return@routeRead null
                    val after = getTextAfterCursor(afterLength, flags) ?: return@routeRead null
                    val selected = getSelectedText(flags) ?: ""
                    SurroundingText(TextUtils.concat(before, selected, after), before.length,
                        before.length + selected.length, -1)
                }
            }

            override fun beginBatchEdit(): Boolean =
                routeBool("IC_BEGIN_BATCH") { delegate.beginBatchEdit() }

            override fun endBatchEdit(): Boolean =
                routeBool("IC_END_BATCH") { delegate.endBatchEdit() }

            override fun finishComposingText(): Boolean =
                routeBool("IC_FINISH_COMPOSING") { delegate.finishComposingText() }

            override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean =
                routeBool("IC_SET_COMPOSING") { delegate.setComposingText(text, newCursorPosition) }

            override fun setComposingText(text: CharSequence, newCursorPosition: Int,
                textAttribute: TextAttribute?): Boolean = routeBool("IC_SET_COMPOSING_ATTR") {
                delegate.setComposingText(text, newCursorPosition, textAttribute)
            }

            override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean =
                routeBool("IC_COMMIT_TEXT") { delegate.commitText(text, newCursorPosition) }

            override fun commitText(text: CharSequence, newCursorPosition: Int,
                textAttribute: TextAttribute?): Boolean = routeBool("IC_COMMIT_TEXT_ATTR") {
                delegate.commitText(text, newCursorPosition, textAttribute)
            }

            override fun performContextMenuAction(id: Int): Boolean {
                val code = when (id) {
                    android.R.id.paste -> "IC_CONTEXT_PASTE"
                    android.R.id.pasteAsPlainText -> "IC_CONTEXT_PASTE_PLAIN"
                    else -> "IC_CONTEXT_OTHER"
                }
                return routeBool(code) { delegate.performContextMenuAction(id) }
            }

            override fun sendKeyEvent(event: KeyEvent): Boolean {
                val code = if (event.action == KeyEvent.ACTION_DOWN && isPasteShortcut(event))
                    "IC_KEY_PASTE_SHORTCUT" else "IC_KEY_OTHER"
                return routeBool(code, Kind.KEY) { delegate.sendKeyEvent(event) }
            }

            override fun commitContent(inputContentInfo: InputContentInfo, flags: Int,
                opts: Bundle?): Boolean = routeBool("IC_COMMIT_CONTENT") {
                delegate.commitContent(inputContentInfo, flags, opts)
            }

            @androidx.annotation.RequiresApi(34)
            override fun replaceText(start: Int, end: Int, text: CharSequence,
                newCursorPosition: Int, textAttribute: TextAttribute?): Boolean =
                routeBool("IC_REPLACE_TEXT") {
                    delegate.replaceText(start, end, text, newCursorPosition, textAttribute)
                }

            override fun commitCompletion(text: CompletionInfo?): Boolean =
                routeBool("IC_COMMIT_COMPLETION") { delegate.commitCompletion(text) }

            override fun commitCorrection(correctionInfo: CorrectionInfo?): Boolean =
                routeBool("IC_COMMIT_CORRECTION") { delegate.commitCorrection(correctionInfo) }

            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean =
                routeBool("IC_DELETE_SURROUNDING") {
                    delegate.deleteSurroundingText(beforeLength, afterLength)
                }

            override fun deleteSurroundingTextInCodePoints(beforeLength: Int,
                afterLength: Int): Boolean = routeBool("IC_DELETE_CODEPOINTS") {
                delegate.deleteSurroundingTextInCodePoints(beforeLength, afterLength)
            }
        }
    }

    private fun isPasteShortcut(event: KeyEvent): Boolean =
        (event.keyCode == KeyEvent.KEYCODE_V && event.isCtrlPressed) ||
            (event.keyCode == KeyEvent.KEYCODE_INSERT && event.isShiftPressed)

    private fun phraseOccurrences(value: CharSequence): Int {
        var count = 0
        var index = 0
        while (index <= value.length - FIXED_PHRASE.length) {
            if (matchesAt(value, index)) {
                count++
                index += FIXED_PHRASE.length
            } else index++
        }
        return count
    }

    private fun matchesAt(value: CharSequence, start: Int): Boolean {
        if (start + FIXED_PHRASE.length > value.length) return false
        for (offset in FIXED_PHRASE.indices) {
            if (value[start + offset] != FIXED_PHRASE[offset]) return false
        }
        return true
    }

    /** Case, omitted final period, and trailing whitespace do not change spoken words. */
    private fun wordsOnlyMatch(value: CharSequence): Boolean {
        var end = value.length
        while (end > 0 && value[end - 1].isWhitespace()) end--
        if (end > 0 && value[end - 1] == '.') end--
        if (end != FIXED_PHRASE.length - 1) return false
        for (index in 0 until end) {
            if (!value[index].equals(FIXED_PHRASE[index], ignoreCase = true)) return false
        }
        return true
    }

    private companion object {
        const val FIXED_PHRASE = "The blue lantern is ready."
        const val MAX_READ_EVENTS = 48
        const val MAX_OTHER_KEY_EVENTS = 2
        const val MAX_PASTE_KEY_EVENTS = 8
        const val MAX_TRACE_EVENTS = 512
        const val MAX_PUBLISHED_EVENTS = 1024
    }
}
