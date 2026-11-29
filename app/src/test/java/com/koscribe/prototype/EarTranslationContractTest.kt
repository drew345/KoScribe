package com.koscribe.prototype

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class EarTranslationContractTest {
    private fun speech(mode: OutputMode = OutputMode.POLITE): UnboundDraftState {
        val state = UnboundDraftState { "draft" }
        state.beginSpeech(mode, "See you soon")
        if (mode == OutputMode.ENGLISH) state.confirm("draft") else {
            state.confirm("draft")
            state.translationSucceeded("draft", 1, "곧 봐요.")
        }
        return state
    }

    @Test fun storesOnlyFinalEditedSpeechKoreanAtSuccessfulCompletion() {
        val state = speech()
        state.editKoreanResult("draft", "곧 봐요.", "조금 뒤에 봐요!")
        assertNull(EarTranslationContract.eligible(state.current()!!, "CANCELLED"))
        assertNull(EarTranslationContract.eligible(state.current()!!, "INSERT_CONFIRMED"))
        assertEquals("조금 뒤에 봐요!", EarTranslationContract.eligible(state.current()!!, "COPIED"))
        state.markAttempted("draft")
        assertEquals("조금 뒤에 봐요!", EarTranslationContract.eligible(state.current()!!, "INSERT_CONFIRMED"))
        assertEquals("조금 뒤에 봐요!", EarTranslationContract.eligible(state.current()!!, "COPIED"))
        assertNull(EarTranslationContract.eligible(state.current()!!, "INSERT_UNCERTAIN"))
    }

    @Test fun excludesEnglishSamplesAndFailedTranslation() {
        val english = speech(OutputMode.ENGLISH)
        assertNull(EarTranslationContract.eligible(english.current()!!, "COPIED"))
        val sample = UnboundDraftState { "sample" }
        sample.begin(OutputMode.POLITE)
        sample.confirm("sample")
        assertNull(EarTranslationContract.eligible(sample.current()!!, "COPIED"))
        val failed = UnboundDraftState { "failed" }
        failed.beginSpeech(OutputMode.CASUAL, "Hello")
        failed.confirm("failed")
        failed.translationFailed("failed", 1)
        assertNull(EarTranslationContract.eligible(failed.current()!!, "COPIED"))
    }

    @Test fun acceptsOnlyBoundedAscendingCursorContract() {
        assertEquals(0L, EarTranslationContract.afterId(null, null, null))
        assertEquals(24L, EarTranslationContract.afterId("_id > ?", arrayOf("24"), null))
        for (bad in arrayOf("-1", "+1", " 1", "1.0", "１２", "999999999999999999999")) {
            assertThrows(IllegalArgumentException::class.java) {
                EarTranslationContract.afterId("_id > ?", arrayOf(bad), null)
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            EarTranslationContract.afterId("korean LIKE ?", arrayOf("가"), null)
        }
        assertThrows(IllegalArgumentException::class.java) {
            EarTranslationContract.afterId("_id > ?", arrayOf("0"), "_id DESC")
        }
        assertEquals(listOf("_id", "korean"), EarTranslationContract.COLUMNS.toList())
        assertEquals(100, EarTranslationContract.PAGE_SIZE)
        assertTrue(EarTranslationContract.validProjection(arrayOf("_id", "korean")))
        assertFalse(EarTranslationContract.validProjection(arrayOf("english")))
        assertFalse(EarTranslationContract.validProjection(arrayOf("korean", "_id")))
    }

    @Test fun callerRequiresExactPackageAndKnownSigner() {
        assertTrue(EarTranslationContract.trustedCaller(arrayOf("local.koreanear"), true))
        assertFalse(EarTranslationContract.trustedCaller(arrayOf("local.koreanear"), false))
        assertFalse(EarTranslationContract.trustedCaller(arrayOf("other.app"), true))
    }
}
