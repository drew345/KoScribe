package com.koscribe.prototype

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KarrotManualTrialModeTest {
    private val allowed = KarrotManualTrialScope(
        debug = true, armed = true, startupArm = "REVIEW", visualTest = false,
        speech = false, translation = false, autoInsert = false, serviceProbe = false,
        emptyConnectionProbe = false, noReadProbe = false, reviewSurfaceProbe = "OFF",
        stableOverlayAuto = false, relativeEmptyInsert = false, relativeEmptyReplay = false,
        relativeEmptyCompare = false, karrotReadOnlyDecision = false
    )

    @Test fun newAuthorizationHasItsOwnDurableCampaignId() {
        assertEquals(
            "karrot_manual_trial_20261120_postcommit_diagnostic_v2",
            KarrotManualTrialMode.CAMPAIGN_PREFERENCES
        )
        assertFalse(
            KarrotManualTrialMode.CAMPAIGN_PREFERENCES == "karrot_manual_trial_20261120_v1"
        )
    }

    @Test fun scopeIsOnlyAnIsolatedDebugReviewTrial() {
        assertTrue(allowed.allowsTrial())
        assertEquals("com.towneers.www", KarrotManualTrialMode.PACKAGE)
        assertEquals("테스트 문구입니다.", KarrotManualTrialMode.SAMPLE)
        val rejected = listOf(
            allowed.copy(debug = false), allowed.copy(armed = false),
            allowed.copy(startupArm = "OFF"), allowed.copy(startupArm = "RESELECT"),
            allowed.copy(visualTest = true), allowed.copy(speech = true),
            allowed.copy(translation = true), allowed.copy(autoInsert = true),
            allowed.copy(serviceProbe = true), allowed.copy(emptyConnectionProbe = true),
            allowed.copy(noReadProbe = true), allowed.copy(reviewSurfaceProbe = "ACTIVITY"),
            allowed.copy(reviewSurfaceProbe = "OVERLAY"),
            allowed.copy(stableOverlayAuto = true), allowed.copy(relativeEmptyInsert = true),
            allowed.copy(relativeEmptyReplay = true), allowed.copy(relativeEmptyCompare = true),
            allowed.copy(karrotReadOnlyDecision = true)
        )
        rejected.forEachIndexed { index, scope ->
            assertFalse("incompatible configuration $index", scope.allowsTrial())
        }
    }

    private class MemoryStore(var used: Boolean = false, var writeSucceeds: Boolean = true) : TrialUseStore {
        var writes = 0
        override fun consumed() = used
        override fun persistConsumed(): Boolean {
            writes++
            if (writeSucceeds) used = true
            return writeSucceeds
        }
    }

    @Test fun consumedBeforeActionAndNeverRearmedByANewGateInstance() {
        val store = MemoryStore()
        val first = OneShotTrialClaim(store)
        assertTrue(first.claim())
        assertTrue(store.used)
        assertEquals(1, store.writes)
        assertFalse(first.claim())
        assertFalse(OneShotTrialClaim(store).claim())
        assertEquals(1, store.writes)
    }

    @Test fun preexistingClaimAndFailedDurableWriteStayClosed() {
        val used = MemoryStore(used = true)
        assertFalse(OneShotTrialClaim(used).claim())
        assertEquals(0, used.writes)

        val failing = MemoryStore(writeSucceeds = false)
        val gate = OneShotTrialClaim(failing)
        assertFalse(gate.claim())
        failing.writeSucceeds = true
        assertFalse(gate.claim())
        assertEquals(1, failing.writes)
    }

    @Test fun storageExceptionNeverExposesAnAction() {
        val gate = OneShotTrialClaim(object : TrialUseStore {
            override fun consumed(): Boolean = false
            override fun persistConsumed(): Boolean = throw IllegalStateException("disk unavailable")
        })
        assertFalse(gate.claim())
        assertFalse(gate.claim())
    }
}
