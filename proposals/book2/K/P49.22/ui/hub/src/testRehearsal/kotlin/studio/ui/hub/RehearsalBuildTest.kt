package studio.ui.hub

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import studio.ui.hub.dev.RehearsalBuild
import studio.ui.hub.dev.RehearsalBuild.Consent
import studio.ui.hub.dev.RehearsalBuild.Outbound
import studio.ui.hub.dev.RehearsalBuild.Purpose
import studio.ui.hub.dev.RehearsalBuild.Result

class RehearsalBuildTest {
    private val policy = RehearsalBuild(6)

    @Test fun bothPurposesRemainDeclinedRegardlessOfAgeOrOrder() {
        for (purpose in Purpose.entries) {
            assertEquals(Consent.Declined, policy.state(purpose))
            for (adult in listOf(true, false, true)) {
                assertEquals(Consent.Declined, policy.grant(purpose, adult))
                assertTrue(Purpose.entries.all { policy.state(it) == Consent.Declined })
            }
            assertEquals(Consent.Declined, policy.decline(purpose))
        }
    }

    @Test fun everyOutboundOperationStopsLocallyEvenAfterConsentRequests() {
        for (purpose in Purpose.entries) policy.grant(purpose, true)
        for (request in Outbound.entries) assertEquals(Result.Disconnected, policy.request(request))
    }

    @Test fun bannerAccessAndSkippableDirectorWaits() {
        assertTrue(policy.banner.contains("REHEARSAL BUILD"))
        assertTrue((1..6).all(policy::granted))
        assertFalse(policy.granted(0))
        assertFalse(policy.granted(7))
        assertFailsWith<IllegalArgumentException> { RehearsalBuild(0) }
        assertTrue(policy.skipWait(true))
        assertFalse(policy.skipWait(false))
    }
}
