package studio.ui.hub

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset.UTC
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.test.*
import studio.engine.director.GateControl
import studio.platform.notify.*
import studio.services.core.access.*
import studio.ui.hub.live.*
import studio.ui.hub.live.LiveSettings.Display
import studio.ui.phone.lock.*
import studio.ui.phone.lock.AnchorOffer.Outcome

/** Independent synthetic surfaces. Only the wait and its read-only phone share a handover. */
internal class LiveScenes {
    private val cadence = ChoiceCadence(true, Pace.Live, LocalTime.of(8, 30), LocalTime.of(22, 0), LocalTime.of(7, 0))
    private val first = Visit("one", Surface.TitlePage, 1, EpisodeAccess.Ready, cadence, NotificationPermission.MayAsk)
    val choice = LiveChoice({ first }, false)
    var explanation: LiveA11y.ExplanationPanel? = null
    var requests = 0
    fun cards(): LiveA11y.RadioGroup {
        val sheet = assertNotNull(choice.show())
        return LiveA11y.cards(choice, sheet, sheet.opening, { pace, time ->
            if (pace == Pace.Live) "Daily at $time" else "Own pace"
        }) {
            explanation = LiveA11y.explanation(choice, it, "One preview", "Allow") { requests++ }
        }
    }

    private val start = Instant.parse("2026-01-01T18:00:00Z").toEpochMilli()
    val due = CadenceMath.nextOpen(start, UTC, cadence.opening, LocalTime.of(4, 0))
    var now = start
    private val policy = AccessPolicy { now }
    var selected: Long? = 41
    private val original = GateControl.Saved(41, GateControl.SetGate(due, GateControl.Reason.NextDay))
    val copies = List(2) { original.copy() }
    private var receipt = GateControl.Receipt(original, start)
    private val journal = object : GateControl.Journal {
        override fun selected() = receipt.takeIf { it.initial.occurrence == selected }
        override fun replace(previous: GateControl.Receipt, next: GateControl.Receipt): Boolean {
            if (selected() != previous) return false
            receipt = next
            return true
        }
    }
    var reveals = 0
    private var owner: GateControl? = null
    private var page: Visit? = null
    private var lock: BetweenEpisodes.Visit? = null
    private fun currentPhone() = lock?.takeIf { it.occurrence == selected }
    val phone = BetweenEpisodes(::currentPhone) { _, event ->
        assertEquals(BetweenEpisodes.ViewIntent.Unlock, event)
    }
    private fun access(saved: GateControl.Saved) = policy.access(TitleSnapshot(
        Handover.Next, Pace.Live, saved.gate?.let { Gate(it.untilEpochMs, WaitReason.NextDay) },
    ))
    private val formatter = DateTimeFormatter.ofPattern("EEEE, HH:mm", Locale.ENGLISH).withZone(UTC)
    private val row = WaitingRow({
        val saved = owner?.saved
        page?.takeIf { saved != null && journal.selected()?.current == saved && it.access == access(saved) }
    }, { formatter.format(Instant.ofEpochMilli(it)) }) { visit ->
        assertSame(page, visit)
        val gate = assertNotNull(owner)
        assertEquals(GateControl.Result.Released, gate.resume(assertNotNull(gate.saved), GateControl.OpenNow) { true })
    }

    // Rebuild from the independent selection. A save can identify a view, never authorize a release.
    fun restore(copy: GateControl.Saved): EpisodeAccess? {
        page = null
        lock = null
        owner = null
        if (copy.occurrence != selected) return null
        val gate = GateControl.recover(selected, journal, { now }, CadenceMath::effectiveEnd) { reveals++ }
            ?: return null
        gate.resume(assertNotNull(gate.saved)) { false } // Observe eligibility without starting an episode.
        val saved = gate.saved ?: return null
        if (journal.selected()?.current != saved) return null
        owner = gate
        val answer = access(saved)
        page = Visit("one", Surface.TitlePage, 1, answer, cadence, NotificationPermission.Granted)
        return answer
    }

    fun waiting(): LiveA11y.WaitingPanel? {
        val display = row.observe() ?: return null
        return LiveA11y.waiting(row, display, "Phone", "Open now") {
            val saved = assertNotNull(owner?.saved)
            lock = BetweenEpisodes.Visit(saved.occurrence, 2, "Earlier", display.arrival)
            page = null
            true
        }
    }

    fun between() = LiveLockA11y.between(phone, ::currentPhone, "Unlock")

    var elapsed = 0L
    var allowed = true
    val answers = mutableListOf<AnchorOffer.Intent>()
    private val anchor = AnchorOffer.Visit("15:00", 1420, true, true)
    private val words = object : AnchorOffer.Lexicon {
        private fun hour(minute: Int) = LocalTime.ofSecondOfDay(minute * 60L)
        override fun until(minute: Int) = "Quiet until ${hour(minute)}"
        override fun tonight(minute: Int) = "Tonight ${hour(minute)}"
        override fun onlyTonight(minute: Int, notificationsAllowed: Boolean) =
            if (notificationsAllowed) "One notice tonight" else "No notice"
        override val now = "Continue now"
    }
    private val offer = AnchorOffer({ anchor }, words, { elapsed }, 300, { allowed }) { _, intent ->
        answers.add(intent)
        when (intent) {
            is AnchorOffer.Intent.Wait -> Outcome.TitlePage(Instant.parse("2026-01-01T23:40:00Z").toEpochMilli())
            AnchorOffer.Intent.Now -> Outcome.Continued
            AnchorOffer.Intent.Close -> Outcome.Closed
        }
    }
    fun tonight() = LiveLockA11y.offer(offer, assertNotNull(offer.observe()), "Close")

    private val hints = object : LiveSettings.Lexicon {
        override fun pace(value: Pace) = "Mode $value"
        override fun opening(hour: LocalTime) = "Open at $hour"
        override fun display(value: Display) = "Preview $value"
        override fun askAboutHours(enabled: Boolean) = "Night offers $enabled"
    }
    private fun visit(values: LiveSettings.Values) =
        LiveSettings.Visit("one", cadence, true, NotificationPermission.Granted, values)
    var preferences = visit(LiveSettings.Values(Pace.Live, cadence.opening, Display.Story, false))
    private val settings = LiveSettings({ preferences }, hints) { source, next, _ ->
        assertSame(preferences, source)
        preferences = visit(next)
        true
    }
    fun section() = LiveA11y.settings(settings, assertNotNull(settings.observe())) { fail() }
}

class LiveA11yTest {
    private val scene = LiveScenes()

    @Test fun equalUnselectedRadiosAndExplicitPermissionOnlyAfterLive() = with(scene) {
        val buttons = cards().buttons
        assertEquals(listOf("Daily at 08:30", "Own pace"), buttons.map { it.label })
        assertEquals(listOf(1, 1), buttons.map { it.weight })
        assertTrue(buttons.none { it.selected })
        buttons.first().select()
        buttons.last().select()
        assertEquals(Pace.Live, choice.preference("one")?.pace)
        assertEquals(0, requests)
        val panel = assertNotNull(explanation)
        assertEquals("One preview", panel.description)
        assertEquals("Allow", panel.allow.label)
        assertTrue(panel.allow.click())
        assertFalse(panel.allow.click())
        assertEquals(1, requests)
    }

    @Test fun ownPaceEndsTheChoiceWithoutARequest() = with(scene) {
        cards().buttons.last().select()
        assertEquals(Pace.Own, choice.preference("one")?.pace)
        assertNull(explanation)
        assertEquals(0, requests)
    }

    @Test fun phoneAndFreeExitShareTheSpokenDeadlineAndSpendOnceAcrossBothRestores() = with(scene) {
        assertIs<EpisodeAccess.Waiting>(restore(copies.first()))
        val old = assertNotNull(waiting())
        assertEquals("Friday, 08:30", old.dayAndHour)
        assertEquals("Phone", old.phone.label)
        assertEquals("Open now", old.openNow.label)
        assertTrue(old.phone.click())
        assertFalse(old.phone.click())
        val lock = assertNotNull(between())
        assertEquals("Earlier\n${old.dayAndHour}", lock.description)
        assertEquals("Unlock", lock.unlockLabel)
        assertTrue(lock.unlock())
        assertSame(BetweenEpisodes.Screen.Home, phone.observe())
        assertEquals(0, reveals)
        restore(copies.last())
        val fresh = assertNotNull(waiting())
        assertFalse(old.openNow.click())
        assertFalse(lock.unlock())
        assertTrue(fresh.openNow.click())
        for (copy in copies) {
            assertNull(restore(copy))
            assertFalse(fresh.openNow.click())
            assertNull(waiting())
        }
        assertEquals(1, reveals)
    }

    @Test fun dueTimeRetiresTheActionWithoutAStartEvenIfWallTimeMovesBack() = with(scene) {
        now = due - 1
        assertIs<EpisodeAccess.Waiting>(restore(copies.first()))
        val old = assertNotNull(waiting())
        now++
        assertFalse(old.openNow.click())
        for (copy in copies) {
            assertSame(EpisodeAccess.Ready, restore(copy))
            assertNull(waiting())
            now -= 60000
        }
        assertEquals(0, reveals)
    }

    @Test fun missingOrChangedSelectionCannotUseEitherCopyOrBothOldButtons() = with(scene) {
        restore(copies.first())
        val old = assertNotNull(waiting())
        for (id in listOf(null, 42L)) {
            selected = id
            assertFalse(old.phone.click())
            assertFalse(old.openNow.click())
            for (copy in copies) assertNull(restore(copy))
            assertNull(restore(copies.first().copy(occurrence = 42)))
        }
        assertEquals(0, reveals)
    }

    @Test fun offerKeepsTheClockAndBothActionsUntilThePlayerActs() = with(scene) {
        val first = tonight()
        assertNull(first.announcement)
        assertTrue(first.actions.isEmpty())
        elapsed = 300
        val shown = tonight()
        assertEquals("15:00", shown.clock)
        assertEquals(first.clock, shown.clock)
        assertEquals(listOf("Tonight 23:40", "Continue now"), shown.actions.map { it.label })
        assertEquals("Quiet until 23:40\nOne notice tonight\nTonight 23:40\nContinue now", shown.announcement)
        elapsed += 90000
        assertEquals(shown.announcement, tonight().announcement)
        assertTrue(answers.isEmpty())
        allowed = false
        assertIs<Outcome.TitlePage>(shown.actions.first().click())
        assertSame(Outcome.Held, shown.actions.last().click())
        assertEquals(AnchorOffer.Intent.Wait(false), answers.single())
    }

    @Test fun closeBeforeTheBreathOrChooseNowAfterIt() {
        assertSame(Outcome.Closed, scene.tonight().close.click())
        assertSame(AnchorOffer.Intent.Close, scene.answers.single())
        val second = LiveScenes()
        second.tonight()
        second.elapsed = 300
        assertSame(Outcome.Continued, second.tonight().actions.last().click())
        assertSame(AnchorOffer.Intent.Now, second.answers.single())
    }

    @Test fun settingsActionsAndArrivalDescriptionsFollowTheCurrentPrivacyChoice() = with(scene) {
        val notice = ArrivalNotification("one", "Sender", "Synthetic preview", PublicArrival("Sample", "Ready"))
        fun spoken() = preferences.delivery.main(notice.contentDescription, notice.publicVersion.contentDescription)
        assertEquals("Sender\nSynthetic preview\nSample", spoken())
        val old = section()
        assertEquals("Open at 08:30", old.opening.description)
        assertTrue(old.opening.set(LocalTime.of(7, 15)))
        assertEquals("Open at 07:15", section().opening.description)
        assertFalse(old.display.set(Display.Title))
        assertTrue(section().display.set(Display.Title))
        assertEquals("Sample\nReady", spoken())
        assertTrue(assertNotNull(section().storyHours).set(true))
        assertTrue(preferences.values.askAboutHours)
        assertTrue(section().display.set(Display.Nothing))
        assertNull(spoken())
        assertTrue(section().pace.set(Pace.Own))
        assertEquals(Pace.Own, preferences.values.pace)
    }
}
