package studio.services.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.services.core.fake.FakeIdentity
import studio.services.core.identity.IdentityState
import studio.services.core.identity.PlayerRef
import studio.services.core.outbound.Outbound
import studio.services.core.outbound.OutboundGate
import studio.services.core.outbound.OutboundKind
import studio.services.core.outbound.OutboundKind.AchievementUnlock
import studio.services.core.outbound.OutboundKind.CloudSave

class OutboundTest {
    private val player = IdentityState.SignedIn(PlayerRef(), "A")
    private val identity = FakeIdentity(player)
    private var generation = Any()
    private var consent = false
    private var title = false
    private val gate: Outbound = OutboundGate(identity, { generation }, { consent }, { title })

    @Test fun declinedSeasonHasZeroCloudSendsEvenOnSignedInTitle() {
        repeat(6) {
            title = true
            assertNull(gate.send(CloudSave) { error("episode end") })
            assertEquals(it, gate.send(AchievementUnlock) { it })
            title = false
            assertNull(gate.send(CloudSave) { error("background") })
        }
        assertEquals(0, gate.count(CloudSave))
        assertEquals(6, gate.count(AchievementUnlock))
    }

    @Test fun saveConsentDoesNotAuthorizeUnlockAndWithdrawalIsImmediate() {
        consent = true
        assertEquals("sent", gate.send(CloudSave) { "sent" })
        assertNull(gate.send(AchievementUnlock) { error("outside title") })
        consent = false
        assertNull(gate.send(CloudSave) { error("withdrawn") })
        assertEquals(1, gate.count(CloudSave))
        assertEquals(0, gate.count(AchievementUnlock))
    }

    @Test fun playerOrSessionChangeBlocksBothKinds() {
        consent = true
        title = true
        for (state in listOf(IdentityState.SignedOut, IdentityState.Unavailable,
            IdentityState.SignedIn(PlayerRef(), "A"))) {
            identity.publish(state)
            for (kind in OutboundKind.entries) assertNull(gate.send(kind) { error("stale") })
        }
        generation = Any()
        identity.publish(player)
        for (kind in OutboundKind.entries) assertNull(gate.send(kind) { error("reentered") })
        assertEquals(0, identity.requests)
    }

    @Test fun transitionDuringAuthorizationIsCheckedBeforeDispatch() {
        val changing = OutboundGate(identity, { generation }, {
            generation = Any()
            true
        }, { true })
        assertNull(changing.send(CloudSave) { error("stale") })
        assertEquals(0, changing.count(CloudSave))
    }

    @Test fun countAttemptsIncludingFailureButRefuseNestedCalls() {
        consent = true
        title = true
        assertThrows(IllegalStateException::class.java) {
            gate.send(CloudSave) {
                assertNull(gate.send(AchievementUnlock) { error("nested") })
                error("offline")
            }
        }
        assertEquals(0, gate.count(AchievementUnlock))
        assertEquals(1, gate.count(CloudSave))
        assertEquals(false, gate.send(CloudSave) { false })
        assertEquals(2, gate.count(CloudSave))
    }
}
