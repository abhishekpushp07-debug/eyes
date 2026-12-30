package studio.services.core

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.services.core.fake.FakeAchievements
import studio.services.core.fake.FakeIdentity
import studio.services.core.games.AchievementReport
import studio.services.core.games.AchievementReport.Surface
import studio.services.core.identity.IdentityState
import studio.services.core.identity.PlayerRef

class AchievementReportTest {
    private val player = IdentityState.SignedIn(PlayerRef(), "A")
    private val identity = FakeIdentity(player)
    private val service = FakeAchievements()
    private val reporter = AchievementReport(identity, { identity.session }, service)
    private val earned = setOf("id1")

    @Test fun skipsFictionAndConfirmedIds() = runBlocking {
        assertNull(reporter.enter(Surface.Phone))
        assertNull(reporter.enter(Surface.Other))
        assertEquals(emptyList<String>(), service.attempts)
        reporter.enter(Surface.TitlePage)!!.report(earned)
        reporter.enter(Surface.TitlePage)!!.report(earned + "id2")
        assertEquals(listOf("id1", "id2"), service.attempts)
    }

    @Test fun earningsSurviveSignOutAndUnavailableService() = runBlocking {
        for (state in listOf(IdentityState.SignedOut, IdentityState.Unavailable)) {
            identity.publish(state)
            assertNull(reporter.enter(Surface.TitlePage))
        }
        assertEquals(0, identity.requests)
        assertEquals(emptyList<String>(), service.attempts)
        identity.publish(player)
        reporter.enter(Surface.TitlePage)!!.report(earned)
        assertEquals(listOf("id1"), service.attempts)
    }

    @Test fun retriesOnlyAtAnotherVisit() = runBlocking {
        service.confirm = false
        val visit = reporter.enter(Surface.TitlePage)!!
        visit.report(earned)
        service.confirm = true
        visit.report(earned)
        assertEquals(listOf("id1"), service.attempts)
        reporter.enter(Surface.TitlePage)!!.report(earned)
        assertEquals(listOf("id1", "id1"), service.attempts)
    }

    @Test fun navigationDuringSuspensionRetiresTheWholeBatch() = runBlocking {
        val ready = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        service.beforeSubmit = {
            ready.complete(Unit)
            resume.await()
        }
        val visit = reporter.enter(Surface.TitlePage)!!
        val job = launch { visit.report(earned + "id2") }
        ready.await()
        reporter.enter(Surface.Phone)
        reporter.enter(Surface.TitlePage)
        resume.complete(Unit)
        job.join()
        assertEquals(emptyList<String>(), service.attempts)
    }

    @Test fun samePlayerReturnCannotReviveAnOldSubmission() = runBlocking {
        service.beforeSubmit = {
            identity.publish(IdentityState.SignedOut)
            identity.publish(player)
        }
        reporter.enter(Surface.TitlePage)!!.report(earned)
        assertEquals(emptyList<String>(), service.attempts)
        service.beforeSubmit = {}
        reporter.enter(Surface.TitlePage)!!.report(earned)
        identity.publish(IdentityState.SignedIn(PlayerRef(), "B"))
        reporter.enter(Surface.TitlePage)!!.report(earned)
        assertEquals(listOf("id1", "id1"), service.attempts)
    }

    @Test fun lateConfirmationCannotSuppressTheNextVisit() = runBlocking {
        var attempts = 0
        val owner = AchievementReport(identity, { identity.session }) { _, allowed ->
            if (allowed()) attempts++
            identity.publish(IdentityState.SignedOut)
            identity.publish(player)
            true
        }
        owner.enter(Surface.TitlePage)!!.report(earned)
        owner.enter(Surface.TitlePage)!!.report(earned)
        assertEquals(2, attempts)
    }

    @Test fun hubDefersUntilTitleAndRetiresEarlierVisit() = runBlocking {
        val earlier = reporter.enter(Surface.TitlePage)!!
        assertNull(reporter.enter(Surface.Hub))
        earlier.report(earned)
        assertEquals(emptyList<String>(), service.attempts)
        reporter.enter(Surface.TitlePage)!!.report(earned)
        assertEquals(listOf("id1"), service.attempts)
    }

    @Test fun twoPlayersCannotShareConfirmationsEvenWithAReusedGeneration() = runBlocking {
        val generation = Any()
        val owner = AchievementReport(identity, { generation }, service)
        owner.enter(Surface.TitlePage)!!.report(earned)
        identity.publish(IdentityState.SignedIn(PlayerRef(), "A"))
        owner.enter(Surface.TitlePage)!!.report(earned)
        assertEquals(listOf("id1", "id1"), service.attempts)
    }

    @Test fun withdrawingAnAcceptedSetWhileSuspendedStopsTheEntireBatch() = runBlocking {
        val accepted = mutableSetOf("a", "b")
        val ready = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        service.beforeSubmit = {
            ready.complete(Unit)
            resume.await()
        }
        val visit = reporter.enter(Surface.TitlePage)!!
        val pending = launch { visit.report(accepted) }
        ready.await()
        accepted.clear()
        accepted.add("c")
        resume.complete(Unit)
        pending.join()
        visit.report(accepted)
        assertEquals(emptyList<String>(), service.attempts)
        reporter.enter(Surface.TitlePage)!!.report(accepted)
        assertEquals(listOf("c"), service.attempts)
    }

    @Test fun losingAcceptanceAfterDispatchCannotConfirmTheNextVisit() = runBlocking {
        val accepted = mutableSetOf("a", "b")
        val sent = mutableListOf<String>()
        val owner = AchievementReport(identity, { identity.session }) { id, allowed ->
            check(allowed())
            sent.add(id)
            accepted.remove("b")
            true
        }
        owner.enter(Surface.TitlePage)!!.report(accepted)
        owner.enter(Surface.TitlePage)!!.report(accepted)
        assertEquals(listOf("a", "a"), sent)
    }

    @Test fun replacedPlayerGetsOnlyTheirNewlyAcceptedSet() = runBlocking {
        val ready = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        service.beforeSubmit = {
            ready.complete(Unit)
            resume.await()
        }
        val old = reporter.enter(Surface.TitlePage)!!
        val pending = launch { old.report(setOf("a", "b")) }
        ready.await()
        identity.publish(IdentityState.SignedIn(PlayerRef(), "A"))
        service.beforeSubmit = {}
        reporter.enter(Surface.TitlePage)!!.report(setOf("c"))
        resume.complete(Unit)
        pending.join()
        reporter.enter(Surface.TitlePage)!!.report(setOf("c"))
        assertEquals(listOf("c"), service.attempts)
    }

    @Test fun replacedRevisionCannotUseIdenticalIdsOrReviveADeniedDispatch() = runBlocking {
        val revision = Any()
        var live = revision
        val owner = AchievementReport(identity, { identity.session }) { _, allowed ->
            live = Any()
            check(!allowed())
            live = revision
            check(!allowed())
            true
        }
        owner.enter(Surface.TitlePage)!!.report(earned) { live === revision }
        var observations = 0
        owner.enter(Surface.TitlePage)!!.report(earned) {
            observations++
            live === revision
        }
        check(observations >= 2)
    }

    @Test fun acceptanceLookupMayReplaceThePlayerOrLeaveThePage() = runBlocking {
        reporter.enter(Surface.TitlePage)!!.report(earned) {
            identity.publish(IdentityState.SignedIn(PlayerRef(), "A"))
            true
        }
        reporter.enter(Surface.TitlePage)!!.report(earned) {
            reporter.enter(Surface.Phone)
            true
        }
        assertEquals(emptyList<String>(), service.attempts)
        reporter.enter(Surface.TitlePage)!!.report(setOf("c")) { true }
        assertEquals(listOf("c"), service.attempts)
    }

    @Test fun withdrawalInsideTheLastRevisionCheckBlocksSubmission() = runBlocking {
        val accepted = mutableSetOf("a", "b")
        var dispatching = false
        service.beforeSubmit = { dispatching = true }
        reporter.enter(Surface.TitlePage)!!.report(accepted) {
            if (dispatching) accepted.remove("a")
            true
        }
        assertEquals(emptyList<String>(), service.attempts)
        reporter.enter(Surface.TitlePage)!!.report(accepted) { true }
        assertEquals(listOf("b"), service.attempts)
    }
}
