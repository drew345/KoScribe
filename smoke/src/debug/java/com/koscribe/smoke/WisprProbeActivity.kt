package com.koscribe.smoke

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.util.AtomicFile
import android.view.Gravity
import android.view.WindowInsets
import android.view.inputmethod.InputMethodManager
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/** Human-run, debug-only observation of Wispr in our own empty editor. */
class WisprProbeActivity : Activity() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var editor: WisprProbeEditor
    private lateinit var statusView: TextView
    private lateinit var standardButton: Button
    private lateinit var statusFile: AtomicFile
    private lateinit var maskedStatusFile: AtomicFile
    private var session = ""
    private var mode = "MASKED"
    private var readySeen = false
    private var standardChosen = false
    private var lastWritten = ""
    private var lastStatusWriteSuccessful = false
    private var polling = false
    private var imeRequested = false
    private val traceRefreshQueued = AtomicBoolean(false)
    private var readyElapsedMs = -1L
    private var readyEventSequence = -1
    private var expired = false
    private var lifecycleCode = "CREATED"
    private var sessionStartedElapsedMs = SystemClock.elapsedRealtime()
    private var lastEditElapsedMs = -1L

    private val poll = object : Runnable {
        override fun run() {
            if (!isFinishing && !isDestroyed) {
                refreshStatus()
                if (!expired) mainHandler.postDelayed(this, 250L)
            }
        }
    }
    private val flushTrace = Runnable {
        traceRefreshQueued.set(false)
        refreshStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
            android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        statusFile = AtomicFile(File(filesDir, STATUS_FILE))
        maskedStatusFile = AtomicFile(File(filesDir, MASKED_STATUS_FILE))
        maskedStatusFile.delete()
        // Every Activity creation starts a new observation. Never restore draft text or trace.
        session = java.lang.Long.toHexString(SystemClock.elapsedRealtimeNanos())

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(16))
            isFocusableInTouchMode = true
        }
        root.addView(TextView(this).apply {
            text = "Wispr insertion test"
            textSize = 22f
        })
        root.addView(TextView(this).apply {
            text = "1. Keep SwiftKey selected. The empty box should focus automatically; tap it if needed.\n" +
                "2. Use Wispr to dictate: The blue lantern is ready.\n" +
                "3. Stop Wispr. Leave the result in the box.\n" +
                "Use Wispr only for this test; do not type, paste, or send."
            textSize = 16f
            setPadding(0, dp(12), 0, dp(12))
        })

        editor = WisprProbeEditor(this).apply {
            id = R.id.local_relative_read_editor
            isSaveEnabled = false
            maskedMetadata = true
            hint = "Tap here, then use Wispr"
            minLines = 4
            maxLines = 7
            gravity = Gravity.TOP or Gravity.START
            traceSink = { queueTraceRefresh() }
        }
        root.addView(editor, LinearLayout.LayoutParams(-1, 0, 1f))

        statusView = TextView(this).apply {
            textSize = 15f
            setPadding(0, dp(12), 0, dp(8))
        }
        root.addView(statusView)
        standardButton = Button(this).apply {
            text = "Wispr unavailable? Use standard field"
            setOnClickListener { useStandardField() }
        }
        root.addView(standardButton)
        setContentView(root)
        root.requestFocus()

        editor.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                lastEditElapsedMs = SystemClock.elapsedRealtime()
                standardButton.isEnabled = !standardChosen && editor.length() == 0
                queueTraceRefresh()
            }
        })
        editor.setOnFocusChangeListener { _, _ -> queueTraceRefresh() }
        root.setOnApplyWindowInsetsListener { _, insets ->
            queueTraceRefresh()
            insets
        }
        editor.beginTrace()
        refreshStatus(force = true)
    }

    private fun useStandardField() {
        if (standardChosen || expired || editor.length() != 0) return
        // Preserve the masked observation before creating a separate fallback session.
        editor.endTrace()
        refreshStatus(force = true)
        if (expired || !lastStatusWriteSuccessful || lastWritten.isEmpty() ||
            !writeAtomic(maskedStatusFile, lastWritten)) {
            standardButton.text = "Status unavailable; leave this session open"
            return
        }
        standardChosen = true
        session = java.lang.Long.toHexString(SystemClock.elapsedRealtimeNanos())
        sessionStartedElapsedMs = SystemClock.elapsedRealtime()
        lastEditElapsedMs = -1L
        mode = "STANDARD"
        readySeen = false
        readyElapsedMs = -1L
        readyEventSequence = -1
        lastWritten = ""
        lastStatusWriteSuccessful = false
        editor.maskedMetadata = false
        editor.beginTrace()
        standardButton.isEnabled = false
        standardButton.text = "Standard field selected"
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).restartInput(editor)
        refreshStatus(force = true)
        editor.requestFocus()
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .showSoftInput(editor, InputMethodManager.SHOW_IMPLICIT)
    }

    override fun onResume() {
        super.onResume()
        lifecycleCode = "RESUMED"
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (!polling) {
            polling = true
            mainHandler.post(poll)
        }
    }

    override fun onPause() {
        lifecycleCode = "PAUSED"
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        refreshStatus()
        super.onPause()
    }

    override fun onStop() {
        lifecycleCode = "STOPPED"
        refreshStatus()
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (::editor.isInitialized) {
            queueTraceRefresh()
            if (hasFocus && !imeRequested) {
                imeRequested = true
                mainHandler.postDelayed({
                    if (!isFinishing && !isDestroyed && hasWindowFocus()) {
                        editor.requestFocus()
                        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                            .showSoftInput(editor, InputMethodManager.SHOW_IMPLICIT)
                        queueTraceRefresh()
                    }
                }, 150L)
            }
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(poll)
        polling = false
        lifecycleCode = "DESTROYED"
        if (::editor.isInitialized) {
            editor.endTrace()
            mainHandler.removeCallbacks(flushTrace)
            traceRefreshQueued.set(false)
            refreshStatus()
        }
        super.onDestroy()
    }

    private fun queueTraceRefresh() {
        if (!traceRefreshQueued.compareAndSet(false, true)) return
        mainHandler.post(flushTrace)
    }

    private fun refreshStatus(force: Boolean = false) {
        if (!::editor.isInitialized || !::statusView.isInitialized || !::statusFile.isInitialized) return
        if (expired) return
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { refreshStatus(force) }
            return
        }
        val fieldFocused = editor.isFocused
        val windowFocused = hasWindowFocus()
        val imeVisible = editor.rootWindowInsets?.isVisible(WindowInsets.Type.ime()) == true
        val selectedIme = Settings.Secure.getString(contentResolver,
            Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty()
        val swiftKey = selectedIme == SWIFTKEY_COMPONENT
        val served = (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .isActive(editor)
        val freshEmpty = editor.length() == 0 && editor.selectionStart == 0 &&
            editor.selectionEnd == 0
        val observationTimedOut = SystemClock.elapsedRealtime() -
            (if (readyElapsedMs >= 0) readyElapsedMs else sessionStartedElapsedMs) >=
            OBSERVATION_LIMIT_MS
        if (!observationTimedOut && !readySeen && fieldFocused && windowFocused &&
            imeVisible && swiftKey && served &&
            freshEmpty) {
            editor.markReady()
            readySeen = true
            readyElapsedMs = SystemClock.elapsedRealtime()
            readyEventSequence = editor.snapshot().events.lastOrNull()
                ?.substringBefore('@')?.toIntOrNull() ?: -1
        }
        if (observationTimedOut) {
            expired = true
            editor.endTrace()
            editor.traceSink = null
            standardButton.isEnabled = false
        }

        val snapshot = editor.snapshot()
        val state = when {
            expired -> "EXPIRED"
            readySeen -> "READY"
            else -> "WAITING"
        }
        val displayStatus = if (expired) {
            "Observation window ended. Reopen this test for a fresh session."
        } else if (readySeen) {
            "Ready observed. Dictate once with Wispr, then leave this screen open."
        } else if (!swiftKey) {
            "Select SwiftKey, then tap the empty box."
        } else {
            "Tap the empty box and wait for SwiftKey."
        }
        if (statusView.text.toString() != displayStatus) statusView.text = displayStatus
        val report = buildString {
            append("version=1\n")
            append("session=").append(session).append('\n')
            append("mode=").append(mode).append('\n')
            append("state=").append(state).append('\n')
            append("lifecycle=").append(lifecycleCode).append('\n')
            append("ready_seen=").append(if (readySeen) 1 else 0).append('\n')
            append("ready_elapsed_ms=").append(readyElapsedMs).append('\n')
            append("ready_event_sequence=").append(readyEventSequence).append('\n')
            append("field_focus=").append(if (fieldFocused) 1 else 0).append('\n')
            append("window_focus=").append(if (windowFocused) 1 else 0).append('\n')
            append("ime_visible=").append(if (imeVisible) 1 else 0).append('\n')
            append("swiftkey_selected=").append(if (swiftKey) 1 else 0).append('\n')
            append("editor_served=").append(if (served) 1 else 0).append('\n')
            append("final_category=").append(snapshot.finalCategory).append('\n')
            append("phrase_occurrences=").append(snapshot.occurrences).append('\n')
            append("length=").append(snapshot.length).append('\n')
            append("result_stable=").append(if (readySeen && snapshot.length > 0 &&
                lastEditElapsedMs >= 0 &&
                SystemClock.elapsedRealtime() - lastEditElapsedMs >= 1_000L) 1 else 0)
                .append('\n')
            append("trace_dropped=").append(snapshot.droppedEvents).append('\n')
            append("trace_truncated=").append(if (snapshot.traceTruncated) 1 else 0).append('\n')
            append("trace=").append(snapshot.events.joinToString("|")).append('\n')
        }
        if (!force && report == lastWritten) return
        lastStatusWriteSuccessful = writeAtomic(statusFile, report)
        if (lastStatusWriteSuccessful) lastWritten = report
    }

    private fun writeAtomic(file: AtomicFile, report: String): Boolean {
        val output = try { file.startWrite() } catch (_: Exception) { return false }
        try {
            output.write(report.toByteArray(Charsets.UTF_8))
            file.finishWrite(output)
            return true
        } catch (_: Exception) {
            file.failWrite(output)
            return false
        }
    }

    private fun dp(value: Int): Int = (resources.displayMetrics.density * value + 0.5f).toInt()

    companion object {
        const val STATUS_FILE = "wispr-probe-status.txt"
        const val MASKED_STATUS_FILE = "wispr-probe-masked-status.txt"
        private const val SWIFTKEY_COMPONENT =
            "com.touchtype.swiftkey/com.touchtype.KeyboardService"
        private const val OBSERVATION_LIMIT_MS = 300_000L
    }
}
