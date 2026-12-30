package studio.surfaces.timeline

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.Lexicon
import studio.script.model.Words
import studio.script.model.story.LaneId
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** What stays of his hand while the tool is closed and the story runs on. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class NightBookTest {
    private val story = LineStory()
    private val book = NightBook(story.frame.playback)
    private val english = Words.of("en")
    private val view get() = checkNotNull(book.view)

    @AfterTest
    fun close() = story.close()

    @Test
    fun theSameThingsAreTheSameNightHoweverOftenItIsLaid() {
        lay()
        assertNull(book.view)
        lay(LineStory.SEEN, LineStory.BOOK)
        val first = view
        lay()
        assertSame(first, view)
        lay(LineStory.RANG)
        assertNotSame(first, view)
        val second = view
        lay(words = Words.of("hi"))
        assertNotSame(second, view)
    }

    @Test
    fun somethingNewFallsIntoTheNightAsHeLeftIt() {
        lay(LineStory.SEEN, LineStory.BOOK)
        assertEquals(listOf(LineStory.SEEN, LineStory.BOOK), fresh())
        view.resize(HIGH)
        view.look(checkNotNull(view.axis).step(HIGH / TWO, nearer = true))
        val near = checkNotNull(view.axis).scale
        view.take(view.night.dials.single())
        view.choose(right = true)
        lay(LineStory.RANG)
        view.resize(HIGH)
        assertEquals(setOf("book"), view.plan.turned)
        assertEquals(listOf(LineStory.RANG), fresh())
        assertEquals(near, checkNotNull(view.axis).scale)
    }

    @Test
    fun whatHeHoldsStaysInHisHandAsFarAsTheNightHasIt() {
        lay(LineStory.SEEN, LineStory.BOOK, LineStory.RANG)
        story.keepRow()
        lay()
        view.marks.touch(rows<NightRow.Bare>().last())
        view.asks = setOf("book")
        assertEquals("21:15-21:32", held())
        val before = view
        lay(LineStory.TOLD)
        assertNotSame(before, view)
        assertEquals("21:15-21:32", held())
        assertEquals(SilenceMark.DONE, view.marks.grown)
        assertEquals(setOf("book"), view.asks)
        // Somebody rang at 21:26: nobody can say any more that nothing was between the two.
        story.keepCall()
        lay()
        assertNull(view.marks.silence)
        view.marks.touch(rows<NightRow.Double>().single())
        view.peek.lie(view.marks.holding)
        lay(LineStory.YARD)
        val things = view.marks.holding.things
        assertEquals(listOf(LineStory.SEEN, LineStory.BOOK), things.map { it.note.words })
        assertTrue(things.all { it in view.plan.things })
        assertEquals(things, view.peek.shown.things)
        story.drop(LineStory.BOOK)
        lay()
        assertEquals(
            listOf(LineStory.SEEN),
            view.marks.holding.things
                .map { it.note.words },
        )
    }

    @Test
    fun whatHeSawWholeStaysWhole() {
        lay(LineStory.SEEN, LineStory.BOOK)
        view.resize(HIGH)
        val near = checkNotNull(view.axis).scale
        lay(LineStory.TOLD)
        view.resize(HIGH)
        val axis = checkNotNull(view.axis)
        assertTrue(axis.isWhole && axis.scale < near)
        view.resize(HIGH / TWO)
        assertTrue(checkNotNull(view.axis).isWhole)
    }

    @Test
    fun hisOwnThreadsStayAndTheNewOneComesLast() {
        lay(LineStory.SEEN, LineStory.TOLD)
        view.choose(LaneId("kit"), fitting = ONE)
        assertEquals(listOf("kit", "mina"), chosen())
        lay(LineStory.RANG)
        assertEquals(listOf("kit", "mina", "desk"), chosen())
    }

    @Test
    fun eachNightHasOnlyItsOwnThingsAndClocks() {
        lay(LineStory.YARD, LineStory.DARK, LineStory.SEEN, LineStory.BOOK, LineStory.RANG)
        val (before, last) = book.nights
        assertSame(last, view.night)
        assertEquals(
            listOf(listOf("Mina"), listOf("Mina", "Desk")),
            book.nights.map { night ->
                night.lanes.map { it.name }
            },
        )
        assertEquals(listOf(emptyList(), listOf("book")), book.nights.map { night -> night.dials.map { it.id } })
        assertEquals(listOf("28 Feb", "14 Mar"), book.nights.map { it.date(last) })
        assertEquals(listOf(listOf(FORTY), listOf(NINETEEN)), book.nights.map { it.lengths(emptySet()) })
        assertEquals(listOf(TWELVE), last.lengths(setOf("book")))
        assertEquals(listOf(NONE, ONE), book.nights.map { it.reading.doubles(emptySet()).size })
        assertTrue(before.sources.none(last.sources::contains))
    }

    @Test
    fun heStaysOnTheNightHeTurnedTo() {
        lay(LineStory.YARD, LineStory.SEEN, LineStory.BOOK)
        view.take(view.night.dials.single())
        view.choose(right = true)
        book.turnTo(book.nights.first())
        assertEquals(listOf(LineStory.YARD), fresh())
        lay(LineStory.DARK, LineStory.RANG)
        assertSame(book.nights.first(), view.night)
        assertEquals(listOf(LineStory.DARK), fresh())
        book.turnTo(book.nights.last())
        assertEquals(setOf("book"), view.plan.turned)
        assertEquals(listOf(LineStory.RANG), fresh())
        book.turnTo(book.nights.first())
        assertTrue(fresh().isEmpty())
        // The button he touches may still name the night as it was laid before.
        val old = book.nights.last()
        lay(LineStory.TOLD)
        book.turnTo(old)
        assertSame(book.nights.last(), view.night)
    }

    @Test
    fun aClockOnItsWayIsInHisHandAndAThingIsTheSameWhateverTheClockSays() {
        lay(LineStory.SEEN, LineStory.BOOK)
        assertTrue(!book.isInHand)
        view.take(view.night.dials.single())
        assertTrue(book.isInHand)
        view.choose(right = true)
        view.turns.lie()
        assertTrue(!book.isInHand)
        assertEquals(view.plan.things, NightPlan(view.night).things.map(view.plan::of))
    }

    /** The paper names what the clock was off by. Until he has read it, the clock says nothing of it. */
    @Test
    fun theClockShowsWhereItIsToldOnlyOnceHeHasReadIt() {
        lay(LineStory.BOOK)
        val dial = view.night.dials.single()
        assertEquals(listOf("Gate book", LineStory.TOLD, "Chat with Kit"), listOf(dial.name, dial.told, dial.paper))
    }

    /** The operator's list has a word of ours for how a call went. He reads it as the paper says it, in his language. */
    @Test
    fun aCallIsSaidInTheLanguageOfHisPhone() {
        story.keepCall()
        lay()
        assertEquals(listOf("Missed · 40114"), fresh())
        lay(words = Words.of("hi"))
        assertEquals(listOf("छूटी · 40114"), said())
    }

    @Test
    fun theYearIsSaidOnlyWhereItIsAnother() {
        val old = night("a 21:00", "b 21:30")
        val last = night("a 8784:00", "b 8785:00")
        assertEquals(listOf("22 Feb 2028", "22 Feb"), listOf(old, last).map { it.date(last) })
    }

    private fun lay(
        vararg keep: String,
        words: Lexicon = english,
    ) {
        story.keep(*keep)
        book.lay(story.board(), words)
    }

    private inline fun <reified R : NightRow> rows(): List<R> = view.plan.rows().filterIsInstance<R>()

    private fun held(): String? =
        view.marks.silence
            ?.gap
            ?.run { "${at.clock}-${until.clock}" }

    private fun fresh(): List<String> {
        val arrival = checkNotNull(view.arrival)
        return view.plan.lanes
            .flatMap { it.things }
            .filter { arrival.part(it, elapsed = START) < FULL }
            .map { it.note.words }
    }

    private fun said(): List<String> =
        view.plan.lanes
            .flatMap { it.things }
            .map { it.note.words }

    private fun chosen(): List<String> = view.chosen.map { it.value }

    private fun Night.lengths(turned: Set<String>): List<Int> = reading.silences(turned).map { it.minutes }

    private companion object {
        const val START = 0.0
        const val FULL = 1.0
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
        const val TWELVE = 12
        const val NINETEEN = 19
        const val FORTY = 40
        const val HIGH = 500.0
    }
}
