package studio.ui.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.ui.phone.lock.MidEpisodeReturn
import studio.ui.phone.lock.MidEpisodeReturn.*

private const val THREE_DAYS_MS = 3L * 24 * 60 * 60 * 1_000

class MidEpisodeReturnTest {
    private val resumeLine = "El reloj seguirá al volver al juego."
    private var wallMs = 10_000L
    private var reads = 0
    private fun open(state: Saved) = MidEpisodeReturn(state, resumeLine) {
        reads++
        wallMs
    }

    private fun MidEpisodeReturn.advance() = check(dismiss(screen))
    private fun MidEpisodeReturn.leave() = checkNotNull(suspendPlay())
    private val scene = Scene(42, beatCount = 4, revealedCount = 2)
    private val deadline = Windows(deadlineMs = 18_000)
    private val notices = listOf(
        Notice(9, true), Notice(2, true), Notice(6, false), Notice(5, true), Notice(3, true), Notice(1, false),
    )

    @Test fun threeDaysAwayAndBothReadingIntervalsCostZero() {
        val first = open(Saved(notices, windows = deadline))
        first.advance()
        first.advance()
        wallMs += 3_731
        val state = first.leave()
        assertEquals(14_269L, state.windows.deadlineMs)
        val before = reads
        val departed = wallMs
        wallMs += THREE_DAYS_MS
        val back = open(state)
        assertEquals(259_200_000L, wallMs - departed)
        assertEquals(listOf(2, 5, 3), (back.screen as Recap).ids)
        wallMs += 120_000
        check(back.live() == null)
        back.advance()
        assertEquals(listOf(resumeLine), (back.screen as ResumeNotice).line.lines())
        wallMs += 300_000
        check(back.live() == null)
        assertEquals(before, reads)
        back.advance()
        check(back.screen is Playing)
        assertEquals(before + 1, reads)
        assertEquals(14_269L, back.live()?.remaining?.deadlineMs)
        wallMs++
        assertEquals(14_268L, back.leave().windows.deadlineMs)
    }

    @Test fun caseSlotsAndOpenQuestionAreFrozenOnEntryAndSurviveAnotherReturn() {
        val exhibits = mutableListOf(8, null, null, 4)
        val fields = mutableListOf(null, 5)
        val gathered = mutableListOf(10, 7)
        val placed = mutableListOf(null, 8, null)
        val input = Saved(question = Question(gathered, placed), page = Page(exhibits, fields))
        val first = open(input)
        exhibits.reverse()
        fields.clear()
        gathered.clear()
        placed[1] = 88
        first.advance()
        val view = first.screen as Playing
        assertThrows(UnsupportedOperationException::class.java) {
            (checkNotNull(view.page).exhibits as MutableList)[0] = 99
        }
        val back = open(first.leave())
        back.advance()
        val restored = back.screen as Playing
        assertEquals(Page(listOf(8, null, null, 4), listOf(null, 5)), restored.page)
        assertEquals(Question(listOf(10, 7), listOf(null, 8, null)), restored.question)
        assertEquals(0, reads)
    }

    @Test fun interruptedRecapNoticeOrHeadingNeverStartsClocksOrConsumesBeats() {
        val both = Windows(deadlineMs = 400, spanMs = 1_200, ring = Ring(1, 400, 500))
        val original = Saved(notices, scene = scene, windows = both)
        var state = original
        for (steps in 0..2) {
            val back = open(state)
            repeat(steps) { back.advance() }
            when (steps) {
                0 -> check(back.screen is Recap)
                1 -> check(back.screen is ResumeNotice)
                2 -> assertEquals(42, (back.screen as Heading).id)
            }
            wallMs += THREE_DAYS_MS
            check(back.live() == null && back.revealNext() == null)
            state = back.leave()
            assertEquals(original, state)
            check(back.screen === Closed && back.suspendPlay() == null && !back.dismiss(back.screen))
        }
        assertEquals(0, reads)
        val back = open(state)
        repeat(3) { back.advance() }
        assertEquals(Live(original.windows, 0), back.live())
        assertEquals(2, back.revealNext())
        wallMs += 225
        assertEquals(Windows(175, 975, Ring(1, 400, 275)), back.leave().windows)
    }

    @Test fun awaySceneReopensAtHeadingThenContinuesUntilExhausted() {
        var state = Saved(scene = scene)
        for (expected in listOf(2, 3, null)) {
            wallMs += THREE_DAYS_MS
            val back = open(state)
            check(back.revealNext() == null)
            back.advance()
            assertEquals(42, (back.screen as Heading).id)
            check(back.revealNext() == null)
            back.advance()
            assertEquals(expected, back.revealNext())
            state = back.leave()
            check(back.revealNext() == null)
            assertEquals(expected?.plus(1) ?: 4, state.scene?.revealedCount)
        }
        assertEquals(0, reads)
    }

    @Test fun repeatedRingRestartsDoNotRefillAnswerTime() {
        var state = Saved(windows = Windows(ring = Ring(9, cycleMs = 80, answerMs = 900)))
        for (answer in listOf(900L, 600L, 300L)) {
            wallMs += THREE_DAYS_MS
            val back = open(state)
            check(back.live() == null)
            back.advance()
            assertEquals(Live(Windows(ring = Ring(9, 80, answer)), 0), back.live())
            wallMs += 250
            assertEquals(10L, back.live()?.toneOffsetMs)
            wallMs += 50
            state = back.leave()
        }
        assertEquals(null, state.windows.ring)
        val after = open(state)
        after.advance()
        assertEquals(Live(Windows(), null), after.live())
    }

    @Test fun overlappingDeadlineAndSpanResumeFromOneSampleAcrossClockOrigins() {
        val back = open(Saved(windows = Windows(deadlineMs = 300, spanMs = 1_000)))
        back.advance()
        check(back.screen is ResumeNotice)
        back.advance()
        wallMs += 300
        val state = back.leave()
        assertEquals(Windows(0, 700), state.windows)
        assertEquals(2, reads)
        wallMs = 0
        val later = open(state)
        later.advance()
        check(later.screen is ResumeNotice)
        later.advance()
        assertEquals(Windows(0, 700), later.live()?.remaining)
        wallMs = Long.MAX_VALUE
        val expired = later.leave()
        assertEquals(Windows(0, 0), expired.windows)
        val done = open(expired)
        done.advance()
        check(done.screen is Playing)
        assertEquals(Windows(0, 0), done.leave().windows)
    }

    @Test fun staleDismissalsCannotSkipTheNoticeOrStartPlayTwice() {
        val first = open(Saved(windows = deadline))
        first.advance()
        val stale = first.screen
        val back = open(first.leave())
        val recap = back.screen as Recap
        check(!back.dismiss(Recap(recap.ids)) && back.dismiss(recap))
        check(!back.dismiss(recap) && !back.dismiss(stale) && back.screen is ResumeNotice)
        assertEquals(0, reads)
        val notice = back.screen
        back.advance()
        wallMs += 700
        check(!back.dismiss(notice) && !back.dismiss(back.screen))
        assertEquals(17_300L, back.leave().windows.deadlineMs)
    }

    @Test fun timeSourceFailuresAllowRetryWithoutRetiringScreenOrReplayingBeat() {
        var sample: Long? = null
        val back = MidEpisodeReturn(Saved(scene = scene, windows = deadline), resumeLine) { checkNotNull(sample) }
        back.advance()
        back.advance()
        val heading = back.screen as Heading
        assertThrows(IllegalStateException::class.java) { back.dismiss(heading) }
        sample = -1
        assertThrows(IllegalArgumentException::class.java) { back.dismiss(heading) }
        check(back.screen === heading)
        sample = 0
        back.advance()
        val playing = back.screen as Playing
        assertEquals(2, back.revealNext())
        sample = 150
        assertEquals(17_850L, back.live()?.remaining?.deadlineMs)
        sample = 149
        assertThrows(IllegalArgumentException::class.java) { back.suspendPlay() }
        sample = null
        assertThrows(IllegalStateException::class.java) { back.suspendPlay() }
        check(back.screen === playing)
        sample = 220
        val saved = back.leave()
        assertEquals(17_780L, saved.windows.deadlineMs)
        assertEquals(3, saved.scene?.revealedCount)
    }

    @Test fun resumeNoticeUsesOneNonblankLineFromTheHostLexicon() {
        val state = Saved(windows = Windows(spanMs = 300))
        for (bad in listOf("", "  ", "a\rb", "a\nb", "a\u0085b", "a\u2028b", "a\u2029b", "a\u000Bb", "a\u000Cb")) {
            assertThrows(IllegalArgumentException::class.java) { MidEpisodeReturn(state, bad) { error("clock") } }
        }
        val localized = "Le minuteur reprendra à votre retour."
        val back = MidEpisodeReturn(state, localized) { error("clock") }
        back.advance()
        assertEquals(localized, (back.screen as ResumeNotice).line)
        assertEquals(state, back.leave())
    }

    @Test fun invalidStateIsRefusedBeforeAnyClockRead() {
        assertThrows(IllegalArgumentException::class.java) { Windows(deadlineMs = -1) }
        assertThrows(IllegalArgumentException::class.java) { Windows(spanMs = -1) }
        assertThrows(IllegalArgumentException::class.java) { Ring(1, 0, 1) }
        assertThrows(IllegalArgumentException::class.java) { Ring(1, 1, 0) }
        assertThrows(IllegalArgumentException::class.java) { scene.copy(revealedCount = -1) }
        assertThrows(IllegalArgumentException::class.java) { scene.copy(revealedCount = 5) }
        assertEquals(0, reads)
    }
}
