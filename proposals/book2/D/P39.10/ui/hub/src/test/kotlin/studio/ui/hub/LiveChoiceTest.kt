package studio.ui.hub

import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test
import studio.services.core.access.AccessPolicy
import studio.services.core.access.EpisodeAccess
import studio.services.core.access.Gate
import studio.services.core.access.Handover
import studio.services.core.access.NoNextReason
import studio.services.core.access.Pace
import studio.services.core.access.TitleSnapshot
import studio.services.core.access.WaitReason
import studio.ui.hub.live.ChoiceCadence
import studio.ui.hub.live.LiveChoice
import studio.ui.hub.live.NotificationPermission
import studio.ui.hub.live.Preference
import studio.ui.hub.live.Surface
import studio.ui.hub.live.Visit

class LiveChoiceTest {
    private val default = ChoiceCadence(true, Pace.Live, LocalTime.of(8, 30), LocalTime.of(22, 0), LocalTime.of(7, 0))
    private fun page(
        title: String = "one",
        surface: Surface = Surface.TitlePage,
        episode: Int = 1,
        access: EpisodeAccess? = EpisodeAccess.Ready,
        cadence: ChoiceCadence? = default,
        permission: NotificationPermission = NotificationPermission.MayAsk,
    ) = Visit(title, surface, episode, access, cadence, permission)

    private var current: Visit? = page()
    private val choice = LiveChoice({ current }, alreadyAsked = false)

    @Test fun firstEndingMustFinishAndReturnToTitle() {
        for (visit in listOf(null, page(surface = Surface.Playing), page(surface = Surface.Ending),
            page(episode = 0), page(episode = 2), page(title = " "))) {
            current = visit
            assertNull(choice.show())
        }
        current = page()
        assertNotNull(choice.show())
        assertNull(choice.show())
        choice.dismiss(requireNotNull(current))
        current = page()
        assertNull(choice.show())
        current = page(title = "two")
        assertNotNull(choice.show())
    }

    @Test fun holdUnknownUnavailableAndWaitingUntilAccessIsReady() {
        var now = 9L
        val policy = AccessPolicy { now }
        val title = TitleSnapshot(Handover.Next, Pace.Live, Gate(10, WaitReason.NextDay))
        current = page(access = null)
        assertNull(choice.show())
        current = page(access = policy.access(title.copy(handover = Handover.NoNext(object : NoNextReason {}))))
        assertNull(choice.show())
        current = page(access = policy.access(title))
        assertNull(choice.show())
        now = 10
        current = page(access = policy.access(title))
        assertNotNull(choice.show())
    }

    @Test fun losingReadyRetiresCardsAndExplanationEvenIfReadyReturns() {
        val sheet = assertNotNull(choice.show())
        current = page(access = EpisodeAccess.Unavailable(object : NoNextReason {}))
        assertNull(choice.choose(sheet, Pace.Own))
        current = page()
        assertNull(choice.choose(sheet, Pace.Live))
        assertNull(choice.preference("one"))
        assertNull(choice.show())

        current = page(title = "two")
        val screen = assertNotNull(choice.choose(assertNotNull(choice.show()), Pace.Live))
        current = page(title = "two", access = EpisodeAccess.Waiting(10, WaitReason.StoryHour))
        assertFalse(choice.request(screen))
        current = page(title = "two")
        assertFalse(choice.request(screen))
        assertEquals(Preference(Pace.Live, default.opening), choice.preference("two"))
    }

    @Test fun disabledOrMalformedCadenceDoesNotSpendAnOffer() {
        for (cadence in listOf(null, default.copy(offered = false), default.copy(opening = LocalTime.of(6, 59)),
            default.copy(quietEnd = LocalTime.of(5, 59)), default.copy(quietStart = default.quietEnd),
            default.copy(quietEnd = LocalTime.of(7, 0, 1)), default.copy(opening = default.opening.plusNanos(1)))) {
            current = page(cadence = cadence)
            assertNull(choice.show())
        }
        current = page()
        val sheet = assertNotNull(choice.show())
        assertEquals(listOf(Pace.Live, Pace.Own), sheet.order)
        assertEquals(default.opening, sheet.opening)
        assertNull(choice.preference("one"))
    }

    @Test fun ownPaceHasNoQuestionAndDuplicateTapCannotChangeIt() {
        current = page(cadence = default.copy(suggested = Pace.Own))
        val sheet = assertNotNull(choice.show())
        assertEquals(listOf(Pace.Own, Pace.Live), sheet.order)
        assertNull(choice.choose(sheet, Pace.Own))
        assertNull(choice.choose(sheet, Pace.Live))
        assertEquals(Preference(Pace.Own, null), choice.preference("one"))
        assertFalse(choice.notificationsEnabled())
    }

    @Test fun quietHoursAreHalfOpenAndEditingDoesNotSelectImplicitly() {
        val sheet = assertNotNull(choice.show())
        for (hour in listOf(default.quietStart, LocalTime.MIDNIGHT, default.quietEnd.minusMinutes(1),
            default.opening.plusSeconds(1))) {
            assertNull(choice.choose(sheet, Pace.Live, hour))
            assertNull(choice.preference("one"))
        }
        assertNotNull(choice.choose(sheet, Pace.Live, default.quietEnd))
        assertEquals(Preference(Pace.Live, default.quietEnd), choice.preference("one"))
        val daytime = default.copy(quietStart = LocalTime.of(9, 0), quietEnd = LocalTime.of(17, 0))
        assertTrue(daytime.permits(default.opening))
        assertFalse(daytime.permits(LocalTime.NOON))
        assertTrue(daytime.permits(daytime.quietEnd))
    }

    @Test fun refusalKeepsEditedHourAndSuppressesAnotherAutomaticAskAcrossTitles() {
        val at = LocalTime.of(7, 15)
        val screen = assertNotNull(choice.choose(assertNotNull(choice.show()), Pace.Live, at))
        assertFalse(choice.notificationsEnabled())
        assertTrue(choice.request(screen))
        assertFalse(choice.request(screen))
        current = page(permission = NotificationPermission.Disabled)
        assertEquals(Preference(Pace.Live, at), choice.preference("one"))
        assertFalse(choice.notificationsEnabled())
        assertNull(choice.show())
        current = page(title = "two")
        assertNull(choice.choose(assertNotNull(choice.show()), Pace.Live))
        assertEquals(Preference(Pace.Live, default.opening), choice.preference("two"))
        assertFalse(choice.notificationsEnabled())
    }

    @Test fun onlyFreshSystemStatusEnablesNotifications() {
        current = page(permission = NotificationPermission.Granted)
        assertNull(choice.choose(assertNotNull(choice.show()), Pace.Live))
        assertTrue(choice.notificationsEnabled())
        current = page(permission = NotificationPermission.Disabled)
        assertFalse(choice.notificationsEnabled())
        current = page(title = "two", permission = NotificationPermission.Disabled)
        assertNull(choice.choose(assertNotNull(choice.show()), Pace.Live))
        current = page(title = "three")
        val prior = LiveChoice({ current }, alreadyAsked = true)
        assertNull(prior.choose(assertNotNull(prior.show()), Pace.Live))
        assertFalse(prior.notificationsEnabled())
    }

    @Test fun staleSheetExplanationAndDismissalCannotAffectNewVisit() {
        val old = requireNotNull(current)
        val stale = assertNotNull(choice.show())
        current = page()
        assertNull(choice.choose(stale, Pace.Live))
        assertNull(choice.preference("one"))
        current = page(title = "two")
        val two = assertNotNull(choice.show())
        choice.dismiss(old)
        val screen = assertNotNull(choice.choose(two, Pace.Live))
        current = page(title = "two")
        assertFalse(choice.request(screen))
        current = page(title = "three")
        val fresh = assertNotNull(choice.choose(assertNotNull(choice.show()), Pace.Live))
        assertFalse(choice.request(screen))
        assertTrue(choice.request(fresh))
    }
}
