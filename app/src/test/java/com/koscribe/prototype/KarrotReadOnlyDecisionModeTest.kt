package com.koscribe.prototype

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KarrotReadOnlyDecisionModeTest {
    @Test fun gmailTargetIsExactAndDistinctFromExistingReadOnlyTargets() {
        val gmail = KarrotReadOnlyDecisionMode.Target.GMAIL
        assertEquals(gmail, KarrotReadOnlyDecisionMode.targetFor("GMAIL"))
        assertEquals("com.google.android.gm", gmail.packageName)
        assertEquals("GMAIL_READ_ONLY_DECISION_V1", gmail.receipt)
        assertEquals("FOCUSED_GMAIL_NO_WRITE", gmail.scope)
        assertEquals("com.koscribe.prototype.GMAIL_READ_ONLY_DECISION_ONCE", gmail.action)
        assertEquals("KoScribeGmailDecision", gmail.tag)
        assertNull(KarrotReadOnlyDecisionMode.targetFor("OFF"))
        assertNull(KarrotReadOnlyDecisionMode.targetFor("com.google.android.gm"))
        assertEquals(KarrotReadOnlyDecisionMode.Target.KARROT,
            KarrotReadOnlyDecisionMode.targetFor("KARROT"))
        assertEquals(KarrotReadOnlyDecisionMode.Target.CHATGPT,
            KarrotReadOnlyDecisionMode.targetFor("CHATGPT"))
        assertEquals(3, KarrotReadOnlyDecisionMode.Target.values().map { it.packageName }.toSet().size)
    }

    @Test fun onlyNamedDumpCommandsSelectTheGmailOneShotAndStatus() {
        val target = KarrotReadOnlyDecisionMode.Target.GMAIL
        assertEquals(target, KarrotReadOnlyDecisionMode.targetForDumpCommand(
            "--gmail-read-only-decision-once"))
        assertEquals(target, KarrotReadOnlyDecisionMode.targetForDumpCommand(
            "--gmail-read-only-decision-status"))
        assertNull(KarrotReadOnlyDecisionMode.targetForDumpCommand(
            "--gmail-read-only-decision-repeat"))
        assertNull(KarrotReadOnlyDecisionMode.targetForDumpCommand(
            "--chatgpt-read-only-decision-gmail"))
        assertEquals(KarrotReadOnlyDecisionMode.Target.KARROT,
            KarrotReadOnlyDecisionMode.targetForDumpCommand("--karrot-read-only-decision-once"))
        assertEquals(KarrotReadOnlyDecisionMode.Target.CHATGPT,
            KarrotReadOnlyDecisionMode.targetForDumpCommand("--chatgpt-read-only-decision-status"))
        assertTrue(KarrotReadOnlyDecisionMode.Target.values().all { it.action.endsWith("_ONCE") })
    }

    @Test fun gmailNodeMetadataUsesOnlyFixedTypeAndBooleanCodes() {
        val nullType = KarrotReadOnlyDecisionMode.NodeMetadata.classify(0, false, true, false)
        assertEquals("TYPE_NULL", nullType.type)
        assertEquals("SAFE_TEXT",
            KarrotReadOnlyDecisionMode.NodeMetadata.classify(1, true, true, true).type)
        assertEquals("OTHER",
            KarrotReadOnlyDecisionMode.NodeMetadata.classify(2, false, false, false).type)
        assertEquals(nullType,
            KarrotReadOnlyDecisionMode.NodeMetadata.classify(0, false, true, false))
        assertTrue(nullType !=
            KarrotReadOnlyDecisionMode.NodeMetadata.classify(0, false, true, true))
        assertEquals("TYPE_NULL_F1_E0_EN1_V1_P0_SZERO", nullType.code())
        val unknown = KarrotReadOnlyDecisionMode.NodeMetadata.classify(0, false, true, false,
            selectionStart = -1, selectionEnd = -1)
        assertEquals("NODE_SELECTION_CHANGED", unknown.changeFrom(nullType))
        val editable = KarrotReadOnlyDecisionMode.NodeMetadata.classify(0, false, true, true)
        assertEquals("NODE_METADATA_CHANGED", editable.changeFrom(nullType))
        assertEquals(null, nullType.changeFrom(nullType))
    }

    @Test fun gmailEventPolicyDefersOnlyGenericTargetContent() {
        val decide = KarrotReadOnlyDecisionMode::eventDecision
        val content = KarrotReadOnlyDecisionMode.EventKind.CONTENT
        assertEquals(KarrotReadOnlyDecisionMode.EventDecision.DEFER_GENERIC_CONTENT,
            decide(content, true, true))
        assertEquals(KarrotReadOnlyDecisionMode.EventDecision.STOP_TARGET_CONTENT,
            decide(content, true, false))
        assertEquals(KarrotReadOnlyDecisionMode.EventDecision.STOP_TARGET_TEXT,
            decide(KarrotReadOnlyDecisionMode.EventKind.TEXT, true, false))
        assertEquals(KarrotReadOnlyDecisionMode.EventDecision.STOP_TARGET_SELECTION,
            decide(KarrotReadOnlyDecisionMode.EventKind.SELECTION, true, false))
        assertEquals(KarrotReadOnlyDecisionMode.EventDecision.STOP_WINDOW_OR_FOCUS,
            decide(KarrotReadOnlyDecisionMode.EventKind.WINDOW_OR_FOCUS, false, false))
        for (other in listOf(content, KarrotReadOnlyDecisionMode.EventKind.TEXT,
                KarrotReadOnlyDecisionMode.EventKind.SELECTION))
            assertEquals(KarrotReadOnlyDecisionMode.EventDecision.IGNORE,
                decide(other, false, false))
        assertEquals(KarrotReadOnlyDecisionMode.EventDecision.IGNORE,
            decide(KarrotReadOnlyDecisionMode.EventKind.OTHER, true, false))
    }
}
