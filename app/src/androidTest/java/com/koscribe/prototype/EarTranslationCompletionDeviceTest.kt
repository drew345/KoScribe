package com.koscribe.prototype

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/** Synthetic, emulator-only storage boundary. No editor, network, or phone content. */
@RunWith(AndroidJUnit4::class)
class EarTranslationCompletionDeviceTest {
    @Test fun completionPersistsOnlyApprovedKoreanAndDeduplicates() {
        val hardware = Build.HARDWARE.lowercase(Locale.ROOT)
        assumeTrue("Synthetic storage test requires an emulator and explicit opt-in",
            hardware in setOf("ranchu", "goldfish") &&
                InstrumentationRegistry.getArguments().getString("earTranslationSynthetic") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = EarTranslationStore.get(context)
        store.setEnabled(false)
        store.writableDatabase.delete("sentences", null, null)
        try {
            val off = speech("off", OutputMode.POLITE, "안녕히 가세요.")
            EarTranslationCompletion.record(context, off.current()!!, "COPIED")
            assertEquals(0, rows(store).size)

            store.setEnabled(true)
            val inserted = speech("insert", OutputMode.POLITE, "곧 봐요.")
            assertTrue(inserted.editKoreanResult("insert", "곧 봐요.", "조금 뒤에 봐요!"))
            assertTrue(inserted.markAttempted("insert"))
            EarTranslationCompletion.record(context, inserted.current()!!, "INSERT_UNCERTAIN")
            assertEquals(0, rows(store).size)
            EarTranslationCompletion.record(context, inserted.current()!!, "INSERT_CONFIRMED")
            EarTranslationCompletion.record(context, inserted.current()!!, "INSERT_CONFIRMED")

            val copied = speech("copy", OutputMode.CASUAL, "내일 봐.")
            EarTranslationCompletion.record(context, copied.current()!!, "COPIED")
            val english = UnboundDraftState { "english" }
            english.beginSpeech(OutputMode.ENGLISH, "See you later")
            english.confirm("english")
            EarTranslationCompletion.record(context, english.current()!!, "COPIED")
            val sample = UnboundDraftState { "sample" }
            sample.begin(OutputMode.POLITE)
            sample.confirm("sample")
            EarTranslationCompletion.record(context, sample.current()!!, "COPIED")
            EarTranslationCompletion.record(context, copied.current()!!, "CANCELLED")

            val saved = rows(store)
            assertEquals(2, saved.size)
            assertTrue(saved[0].first > 0 && saved[1].first > saved[0].first)
            assertEquals("조금 뒤에 봐요!", saved[0].second)
            assertEquals("내일 봐.", saved[1].second)

            store.setEnabled(false)
            val afterStop = speech("stopped", OutputMode.POLITE, "다음에 봐요.")
            EarTranslationCompletion.record(context, afterStop.current()!!, "COPIED")
            assertEquals(saved, rows(store))
        } finally {
            store.setEnabled(false)
            store.writableDatabase.delete("sentences", null, null)
        }
    }

    private fun speech(id: String, mode: OutputMode, result: String): UnboundDraftState {
        val state = UnboundDraftState { id }
        state.beginSpeech(mode, "Synthetic English")
        state.confirm(id)
        assertTrue(state.translationSucceeded(id, 1, result))
        return state
    }

    private fun rows(store: EarTranslationStore): List<Pair<Long, String>> =
        store.page(0).use { cursor ->
            val result = mutableListOf<Pair<Long, String>>()
            while (cursor.moveToNext()) result.add(cursor.getLong(0) to cursor.getString(1))
            result
        }
}
