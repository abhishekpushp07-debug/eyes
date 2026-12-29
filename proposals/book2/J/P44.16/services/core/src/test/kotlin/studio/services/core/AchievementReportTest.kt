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
        reporter.enter(Surface.Hub)!!.report(earned + "id2")
        assertEquals(listOf("id1", "id2"), service.attempts)
    }

    @Test fun earningsSurviveSignOutAndUnavailableService() = runBlocking {
        for (state in listOf(IdentityState.SignedOut, IdentityState.Unavailable)) {
            identity.publish(state)
            assertNull(reporter.enter(Surface.Hub))
        }
        assertEquals(0, identity.requests)
        assertEquals(emptyList<String>(), service.attempts)
        identity.publish(player)
        reporter.enter(Surface.Hub)!!.report(earned)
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
        val visit = reporter.enter(Surface.Hub)!!
        val job = launch { visit.report(earned + "id2") }
        ready.await()
        reporter.enter(Surface.Phone)
        reporter.enter(Surface.Hub)
        resume.complete(Unit)
        job.join()
        assertEquals(emptyList<String>(), service.attempts)
    }

    @Test fun samePlayerReturnCannotReviveAnOldSubmission() = runBlocking {
        service.beforeSubmit = {
            identity.publish(IdentityState.SignedOut)
            identity.publish(player)
        }
        reporter.enter(Surface.Hub)!!.report(earned)
        assertEquals(emptyList<String>(), service.attempts)
        service.beforeSubmit = {}
        reporter.enter(Surface.TitlePage)!!.report(earned)
        identity.publish(IdentityState.SignedIn(PlayerRef(), "B"))
        reporter.enter(Surface.Hub)!!.report(earned)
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
        owner.enter(Surface.Hub)!!.report(earned)
        owner.enter(Surface.TitlePage)!!.report(earned)
        assertEquals(2, attempts)
    }
}
