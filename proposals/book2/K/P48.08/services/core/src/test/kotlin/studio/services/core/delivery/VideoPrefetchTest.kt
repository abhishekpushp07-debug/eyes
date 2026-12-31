package studio.services.core.delivery

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.services.core.delivery.PrefetchPolicy.Asset
import studio.services.core.delivery.PrefetchPolicy.Decision
import studio.services.core.delivery.PrefetchPolicy.Facts
import studio.services.core.delivery.PrefetchPolicy.FileKey
import studio.services.core.delivery.PrefetchPolicy.Network
import studio.services.core.delivery.PrefetchPolicy.Status
import studio.services.core.delivery.PrefetchPolicy.Transfer
import studio.services.core.delivery.PrefetchPolicy.Trigger

class VideoPrefetchTest {
    private val base = Asset(FileKey("sample", 2, "episode", "v"), Status.Verified)
    private val optional = Asset(base.key.copy(name = "video_2"), Status.Missing)
    private val policy = PrefetchPolicy
    private val facts = Facts(Trigger.Finished, "sample", 1, 1, mapOf(2 to listOf(base)),
        setOf("sample" to 1), Network.Unmetered)

    @Test fun requiredFilesAloneAreReadyOffline() {
        val selected = facts.copy(chapter = 2, trigger = Trigger.CurrentRequested, network = Network.Offline)
        assertTrue(policy.ready(selected))
        assertFalse(policy.ready(selected.copy(catalogue = mapOf(2 to listOf(base.copy(status = Status.Missing))))))
        assertFalse(policy.ready(selected.copy(completed = emptySet())))
    }

    @Test fun allRequiredFilesGoFirstAndOnlyOneSlotCanBeUsed() {
        val missing = Asset(base.key.copy(name = "more"), Status.Missing)
        val pending = facts.copy(catalogue = mapOf(2 to listOf(base, missing)))
        assertEquals(Decision.Fetch(missing.key, false), policy.decide(pending))
        assertEquals(Decision.Idle, policy.videoDecision(pending, optional, true, false))
        assertEquals(Decision.Idle, policy.videoDecision(facts, optional, true, false, Transfer(missing.key, false)))
        assertEquals(Decision.Idle, policy.decide(facts))
        assertEquals(Decision.Fetch(optional.key, false), policy.videoDecision(facts, optional, true, false))
    }

    @Test fun meteredOverridesNeverApplyToVideoAndLiteNeverFetches() {
        for (network in Network.entries) for (wifi in listOf(true, false)) for (lite in listOf(true, false)) {
            val now = facts.copy(network = network, allowMetered = true)
            val result = policy.videoDecision(now, optional, wifi, lite)
            assertEquals(network == Network.Unmetered && wifi && !lite, result is Decision.Fetch)
        }
    }

    @Test fun staleOrUnconfirmedOffersAreIgnored() {
        for (key in listOf(optional.key.copy(version = "old"), optional.key.copy(chapter = 3, name = "video_3"),
            optional.key.copy(title = "other"), base.key)) {
            assertEquals(Decision.Idle, policy.videoDecision(facts, optional.copy(key = key), true, false))
        }
        for (now in listOf(facts.copy(completed = emptySet()), facts.copy(trigger = Trigger.Retry),
            facts.copy(catalogue = emptyMap()), facts.copy(catalogue = mapOf(2 to listOf(base, base))))) {
            assertEquals(Decision.Idle, policy.videoDecision(now, optional, true, false))
        }
        assertEquals(Decision.Idle, policy.videoDecision(facts, optional.copy(fits = false), true, false))
        assertEquals(Decision.Idle, policy.videoDecision(facts, optional.copy(status = Status.Verified), true, false))
    }

    @Test fun replacementCancelsOnlyThePreviousOptionalTransfer() {
        val old = Transfer(optional.key.copy(version = "old"), false)
        val metered = facts.copy(network = Network.Metered, allowMetered = true)
        for (offer in listOf(optional, null)) {
            assertEquals(Decision.CancelPartial(old.file), policy.videoDecision(metered, offer, false, true, old))
            assertEquals(Decision.Idle, policy.videoDecision(metered, offer, false, true, Transfer(base.key, false)))
        }
    }

    private val current = Asset(FileKey("sample", 1, "episode", "v2"), Status.Verified)
    private val mixed = facts.copy(trigger = Trigger.Entered, catalogue = mapOf(1 to listOf(current), 2 to listOf(base)))

    @Test fun aVerifiedPreviousEditionCannotStartACompanionAfterReplacement() {
        val next = base.copy(key = base.key.copy(version = "v2"))
        val aligned = mixed.copy(catalogue = mixed.catalogue + (2 to listOf(next)))
        val offer = optional.copy(key = optional.key.copy(version = "v2"))
        assertEquals(Decision.Fetch(offer.key, false), policy.videoDecision(aligned, offer, true, false))
        assertEquals(Decision.Idle, policy.videoDecision(mixed, optional, true, false))
    }

    @Test fun retireTheOldCompanionEvenWhenItsMatchingRequiredFileRemainsInstalled() {
        val pending = current.copy(status = Status.Missing)
        val demand = mixed.copy(trigger = Trigger.CurrentRequested, catalogue = mixed.catalogue + (1 to listOf(pending)))
        val transfer = Transfer(pending.key, current = true)
        assertEquals(Decision.Fetch(pending.key, true), policy.decide(demand))
        assertEquals(Decision.Idle, policy.decide(demand, transfer))
        assertEquals(Decision.Idle, policy.videoDecision(demand, optional, true, false, transfer))
        val retired = Transfer(optional.key, current = false)
        assertEquals(Decision.CancelPartial(retired.file), policy.videoDecision(mixed, optional, true, false, retired))
    }

    @Test fun aCurrentFlagCannotKeepARetiredCompanionAlive() {
        val next = optional.copy(key = optional.key.copy(version = "v2"))
        val replacement = base.copy(key = base.key.copy(version = "v2"))
        val upgraded = facts.copy(catalogue = mapOf(2 to listOf(replacement)))
        val old = Transfer(optional.key, current = true)
        for (offer in listOf(next, null, optional)) {
            assertEquals(Decision.CancelPartial(old.file), policy.videoDecision(upgraded, offer, true, false, old))
            val required = Transfer(base.key, current = true)
            assertEquals(Decision.Idle, policy.videoDecision(upgraded, offer, true, false, required))
        }
        assertEquals(Decision.Idle, policy.videoDecision(upgraded, optional, true, false))
        assertEquals(Decision.Fetch(next.key, false), policy.videoDecision(upgraded, next, true, false))
    }

    @Test fun aCompanionCannotUseCurrentTransferPrivileges() {
        val promoted = Transfer(optional.key, current = true)
        for (network in Network.entries) {
            val now = facts.copy(network = network, allowMetered = true)
            assertEquals(Decision.CancelPartial(promoted.file), policy.videoDecision(now, optional, true, false, promoted))
        }
        assertEquals(Decision.Idle, policy.videoDecision(facts, optional, true, false, promoted.copy(current = false)))
    }

    @Test fun activeVideoStopsOnLostWifiLiteOrPressureAndEvictsBeforeBase() {
        val active = Transfer(optional.key, false)
        val cancel = Decision.CancelPartial(optional.key)
        assertEquals(cancel, policy.videoDecision(facts, optional, false, false, active))
        assertEquals(cancel, policy.videoDecision(facts, optional, true, true, active))
        assertEquals(cancel, policy.videoDecision(facts, optional, true, false, active.copy(fits = false)))
        val installed = listOf(base, optional.copy(status = Status.Verified))
        assertEquals(optional.key, policy.firstVideoToDrop(installed, true))
        assertNull(policy.firstVideoToDrop(installed, false))
        assertNull(policy.firstVideoToDrop(listOf(base, optional), true))
    }
}
