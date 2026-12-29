package studio.ui.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.ui.hub.TitleHistory
import studio.ui.phone.lock.EpisodeOpening
import studio.ui.phone.lock.MemoryA11y
import studio.ui.phone.lock.MemoryA11y.Action
import studio.ui.phone.lock.MemoryA11y.Announcements
import studio.ui.phone.lock.MemoryA11y.Arrival
import studio.ui.phone.lock.MemoryA11y.Button
import studio.ui.phone.lock.MemoryA11y.Decision
import studio.ui.phone.lock.MemoryA11y.Labels
import studio.ui.phone.lock.MemoryA11y.Opening
import studio.ui.phone.lock.MemoryA11y.Return
import studio.ui.phone.lock.MidEpisodeReturn.*

class MemoryA11yTest {
    private val page = EpisodeOpening.PageKey(1, "page")
    private val ending = "  α / é …  "
    private val yesterday = EpisodeOpening.Finished(1, ending, page)
    private val first = EpisodeOpening.Notice("n1", 80)
    private val lexicon = EpisodeOpening.Lexicon("earlier", "open yesterday's page")
    private val arrival = Arrival("sender, preview", "sender, preview, opens chat")
    private val silence = Announcements(emptyList(), null)
    private fun dayTwo(line: Boolean = true, chip: Boolean = true) =
        EpisodeOpening(2, "D2", yesterday, lexicon, first, line, chip)

    private fun Opening.press(action: Action) =
        assertTrue(perform(buttons.single { it.action == action }))

    @Test fun secondDayUsesOnlySemanticsActionsAndArrivalDoesNotInterruptReading() {
        val model = dayTwo()
        val due = mutableListOf<EpisodeOpening.Notice>()
        val view = Opening(model, "back") {
            due.add(it)
            arrival
        }
        val intro = listOf("D2", lexicon.earlier, ending, lexicon.page)
        assertEquals(Announcements(intro, null), view.announcements())
        assertEquals(lexicon.page, view.buttons.single().label)
        view.advanceTo(79)
        assertTrue(due.isEmpty())
        assertEquals(silence, view.announcements())
        view.press(Action.OpenPage)
        val visit = model.screen as EpisodeOpening.ReadOnlyPage
        assertEquals(page, visit.target)
        val back = view.buttons.single()
        assertEquals("back", back.label)
        view.advanceTo(80)
        assertEquals(Announcements(emptyList(), arrival.banner), view.announcements())
        view.advanceTo(120)
        assertEquals(listOf(first), due)
        assertSame(visit, model.screen)
        assertTrue(view.perform(back))
        assertEquals(silence, view.announcements())
        assertEquals(arrival.open, view.buttons.last().label)
        view.press(Action.OpenNotice)
        assertSame(EpisodeOpening.Opened, model.screen)
        assertTrue(view.buttons.isEmpty())
        assertEquals(silence, view.announcements())
    }

    @Test fun disabledLineAndChipRemainIndependentAndArrivalFollowsTheIntro() {
        for (line in listOf(true, false)) for (chip in listOf(true, false)) {
            val view = Opening(dayTwo(line, chip), "back") { arrival }
            view.advanceTo(81)
            val parts = mutableListOf("D2")
            if (line) parts.addAll(listOf(lexicon.earlier, ending))
            if (chip) parts.add(lexicon.page)
            assertEquals(Announcements(parts, arrival.banner), view.announcements())
            assertEquals(chip, view.buttons.any { it.action == Action.OpenPage })
            assertEquals(silence, view.announcements())
            view.press(Action.OpenNotice)
        }
    }

    @Test fun equalLookingButtonsFromPriorScreensAndOtherVisitsAreStale() {
        val view = Opening(dayTwo(), "back") { arrival }
        val other = Opening(dayTwo(), "back") { arrival }
        val before = view.buttons.single()
        assertFalse(other.perform(before))
        view.advanceTo(80)
        assertFalse(view.perform(before))
        val notice = view.buttons.last()
        view.press(Action.OpenPage)
        val back = view.buttons.single()
        assertTrue(view.perform(back))
        assertFalse(view.perform(notice))
        view.press(Action.OpenPage)
        assertFalse(view.perform(back))
        val current = view.buttons.single()
        view.close()
        assertFalse(view.perform(current))
        assertEquals(silence, view.announcements())
    }

    @Test fun dueOnAttachAndTransientLookupFailureKeepTheOriginalNotice() {
        val model = dayTwo()
        model.advanceTo(80)
        val ready = Opening(model, "back") { arrival }
        assertEquals(arrival.banner, ready.announcements().arrival)
        ready.advanceTo(100)
        assertEquals(silence, ready.announcements())
        ready.press(Action.OpenNotice)

        var fail = true
        val retry = Opening(dayTwo(), "back") {
            assertSame(first, it)
            if (fail) error("lookup")
            arrival
        }
        val stale = retry.buttons.single()
        assertThrows(IllegalStateException::class.java) { retry.advanceTo(80) }
        assertFalse(retry.perform(stale))
        fail = false
        retry.advanceTo(100)
        assertEquals(arrival.banner, retry.announcements().arrival)
        retry.press(Action.OpenNotice)
    }

    @Test fun aLookupCanRetireTheVisitWithoutReopeningOrRecursing() {
        lateinit var view: Opening
        var calls = 0
        view = Opening(dayTwo(), "back") {
            calls++
            view.advanceTo(81)
            view.close()
            arrival
        }
        val stale = view.buttons.single()
        view.advanceTo(80)
        assertEquals(1, calls)
        assertTrue(view.buttons.isEmpty())
        assertEquals(silence, view.announcements())
        assertFalse(view.perform(stale))
    }

    private val labels = Labels("phone", "question", "page", "call", "clock resumes on continue", "continue")
    private val timed = Saved(
        question = Question(listOf(4), listOf(null)),
        page = Page(listOf(3), listOf(null)),
        windows = Windows(deadlineMs = 50, spanMs = 100),
    )
    private var time = 0L
    private var samples = 0
    private fun returning(saved: Saved = timed) = Return(saved, labels, { "heading $it" }, { true }) {
        samples++
        time
    }

    private fun Return.read(vararg expected: String): Button {
        val speech = checkNotNull(takeSpeech())
        assertEquals(expected.toList(), speech.parts)
        assertNull(takeSpeech())
        assertNull(button)
        assertTrue(finish(speech, completed = true))
        assertNull(takeSpeech())
        return checkNotNull(button).also {
            assertEquals(Action.Continue, it.action)
            assertEquals(labels.proceed, it.label)
        }
    }

    @Test fun completedWarningStillWaitsForExplicitContinueBeforeTheFirstClockSample() {
        val view = returning()
        val recap = view.read(labels.question, labels.page)
        assertTrue(view.perform(recap))
        val warning = checkNotNull(view.takeSpeech())
        assertEquals(listOf(labels.resume), warning.parts)
        assertFalse(view.perform(recap))
        assertNull(view.button)
        assertNull(view.playing)
        time += 259_200_000
        assertTrue(view.finish(warning, completed = true))
        time += 8000
        assertEquals(0, samples)
        val proceed = checkNotNull(view.button)
        assertTrue(view.perform(proceed))
        assertFalse(view.perform(proceed))
        assertEquals(1, samples)
        assertEquals(timed.windows, view.playing?.live()?.remaining)
        time++
        assertEquals(Windows(49, 99), view.suspendPlay()?.windows)
    }

    @Test fun interruptedSpeechAndAnotherVisitCannotEnableContinue() {
        val view = returning()
        assertTrue(view.perform(view.read(labels.question, labels.page)))
        val cancelled = checkNotNull(view.takeSpeech())
        assertTrue(view.finish(cancelled, false))
        val retry = checkNotNull(view.takeSpeech())
        assertFalse(view.finish(cancelled, true))
        assertNull(view.button)
        val other = returning()
        assertFalse(view.finish(checkNotNull(other.takeSpeech()), true))
        assertEquals(timed, view.suspendPlay())
        assertFalse(view.finish(retry, true))
        assertNull(view.takeSpeech())
        assertEquals(0, samples)
    }

    @Test fun ringAloneWarnsBeforeItsAnswerWindowStarts() {
        val windows = Windows(ring = Ring(4, 35, 90))
        val view = returning(Saved(windows = windows))
        val button = view.read(labels.call, labels.resume)
        time += 300
        assertEquals(0, samples)
        assertTrue(view.perform(button))
        assertEquals(Live(windows, 0), view.playing?.live())
    }

    @Test fun sceneHeadingAndTimedCallShareOneWarningAndOneClockStart() {
        val windows = Windows(spanMs = 80, ring = Ring(5, 12, 40))
        val saved = Saved(scene = Scene(12, 4, 1), windows = windows)
        val view = returning(saved)
        assertTrue(view.perform(view.read("heading 12", labels.call)))
        assertTrue(view.perform(view.read(labels.resume)))
        val proceed = view.read("heading 12")
        assertEquals(0, samples)
        assertTrue(view.perform(proceed))
        assertEquals(1, samples)
        assertEquals(1, view.playing?.revealNext())
    }

    @Test fun expiredClocksDoNotPromptAndLeavingRetiresTheButton() {
        val saved = Saved(windows = Windows(0, 0))
        val view = returning(saved)
        val old = view.read(labels.phone)
        assertEquals(saved, view.suspendPlay())
        assertFalse(view.perform(old))
        val next = returning(saved)
        val current = next.read(labels.phone)
        assertFalse(next.perform(old))
        assertTrue(next.perform(current))
        assertTrue(next.screen is Playing)
        assertNull(next.takeSpeech())
        assertEquals(0, samples)
    }

    @Test fun historyProjectsOnlyCurrentFinishedRowsAndPreservesOrderAndExactText() {
        fun selection(): TitleHistory {
            val selected = TitleHistory.Snapshot(1, 2, 4)
            return checkNotNull(TitleHistory.from(
                3, selected, { TitleHistory.Episode("name $it", "D$it") },
                { TitleHistory.Finished(selected, it, ending) },
            ))
        }
        val history = selection()
        fun read(row: TitleHistory.Row): List<String>? {
            val selected = history.open(row) ?: return null
            row as TitleHistory.Done
            return MemoryA11y.finished(selected.number, row.episode.name, row.episode.storyDate, row.notificationLine)
        }
        assertEquals(listOf("1", "name 1", "D1", ending), read(history.rows.first()))
        assertNull(read(history.rows[1]))
        assertNull(read(history.rows[2]))
        assertNull(read(selection().rows.first()))
        assertEquals(listOf("1", "name 1"), MemoryA11y.finished(1, "name 1", null, null))
    }

    @Test fun sheetRetainsOrderAndDuplicatesWithoutCombiningOrScoring() {
        val one = Decision("01", "prompt, one", "choice 1")
        val two = Decision("02", "prompt 2", "  Ω  ")
        val selected = mutableListOf(two, one, one)
        val speech = MemoryA11y.decisions(selected)
        selected.clear()
        val first = listOf("01", "prompt, one", "choice 1")
        assertEquals(listOf(listOf("02", "prompt 2", "  Ω  "), first, first), speech)
        assertTrue(MemoryA11y.decisions(selected).isEmpty())
    }
}
