package studio.engine.casefile

import kotlinx.coroutines.runBlocking
import studio.engine.ending.Seasons
import studio.engine.referenceId
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.SeasonState
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Presentation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.measureTime

internal class ChaptersTest {
    private val days = FourDays(mapOf(FourDays.ANY to SECOND_OPTION))
    private val season = days.play()

    private fun book(load: (Int) -> EpisodePack?): Book {
        val last = season.evenings.last()
        val tonight = Tonight(last.pack, last.carry, last.seed, last.journal)
        return runBlocking { Chapters(days.title) { load(it.episode) }.book(season.file.season, tonight, last.frame()) }
    }

    @Test
    fun tonightAtItsEndIsTheChapterOfTomorrow() {
        val chapters = Chapters(days.title) { FourDays.packs[it.episode.dec()] }
        val finished = book { FourDays.packs[it.dec()] }.chapters
        for ((evening, tomorrow) in season.evenings.zip(finished)) {
            val live = chapters.at(season, evening, evening.frame()).chapters.last()
            assertEquals(tomorrow, live)
            assertTrue(live.answers.isNotEmpty() || evening === season.evenings.last())
        }
    }

    @Test
    fun numbersAndDaysStayWhenMoreComesAndWhenAPackIsGone() {
        val all = book { FourDays.packs[it.dec()] }
        val chapters = Chapters(days.title) { FourDays.packs[it.episode.dec()] }
        val pins =
            season.evenings
                .last()
                .world.inventory.pins.keys
        assertEquals((FourDays.FIRST..pins.size).toList(), pins.map(all::number).sorted())
        for (evening in season.evenings) {
            for (frame in evening.frames()) {
                val now = chapters.at(season, evening, frame)
                val held =
                    frame.view.raw.inventory.pins
                        .filterValues { it.grantedSeq <= frame.view.revealed }
                for (pin in held.keys) assertEquals(all.number(pin), now.number(pin), "$pin in ${frame.episode}")
            }
        }
        for (gone in FourDays.FIRST..FourDays.LAST) {
            val rest = book { number -> FourDays.packs[number.dec()].takeIf { number != gone } }
            assertEquals(Chapter(gone), rest.chapters[gone.dec()])
            assertEquals(all.chapters - all.chapters[gone.dec()], rest.chapters - rest.chapters[gone.dec()])
            assertEquals(pins.map(all::number), pins.map(rest::number))
            val dates = all.chapters.map { assertNotNull(it.date) }
            assertEquals((FourDays.FIRST..FourDays.LAST).toList(), dates.map(rest::day))
        }
    }

    @Test
    fun aPackThatTellsAnotherStoryNowKeepsItsDayAndNothingElse() {
        val own = FourDays.packs.first()
        val turned = own.with(own.interactions.map { it.with(it.options.reversed()) })
        // His old answers would pass here, but the first of them answers something else now.
        val reply = own.interactions.first()
        val card = InteractionDef(Presentation.CARD, null, reply.resolve, reply.prompt, null, reply.options)
        for (changed in listOf(turned, own.with(listOf(card) + own.interactions.drop(FourDays.FIRST)))) {
            val rest = book { if (it == FourDays.FIRST) changed else FourDays.packs[it.dec()] }
            assertEquals(Chapter(FourDays.FIRST, own.header.date), rest.chapters.first())
        }
    }

    @Test
    fun nothingBehindTheScreenIsInTheBook() {
        val chapters = Chapters(days.title) { FourDays.packs[it.episode.dec()] }
        for (evening in season.evenings) {
            for (frame in evening.frames()) {
                val tonight = chapters.at(season, evening, frame).chapters.last()
                val seen = frame.view.revealed
                assertEquals((FourDays.FIRST..seen).toList(), tonight.rows.map { it.item.seq })
                assertTrue((tonight.flags.values + tonight.passed.values).all { it <= seen }, "mark at $seen")
            }
        }
    }

    @Test
    fun hisWordsAreThereAtOnceAndTheRestOnceTheReactionIsRead() {
        val chapters = Chapters(days.title) { FourDays.packs[it.episode.dec()] }
        val counts =
            season.evenings.map { evening ->
                val answered =
                    evening.journal.inputs.indices
                        .filter { evening.journal.inputs[it] !is Input.Send }
                for (before in answered) {
                    val step = evening.steps[before.inc()]
                    val own =
                        step.emits
                            .filterIsInstance<Emit.ItemAdded>()
                            .takeWhile { it.pc == null }
                            .map { it.item.seq }
                    for (seen in own.first().dec()..own.last()) {
                        val now = chapters.at(season, evening, evening.frame(before.inc(), seen)).chapters.last()
                        val since = now.answers.drop(answered.indexOf(before)).map { it.told }
                        assertEquals(if (seen < own.first()) emptyList() else listOf(seen == own.last()), since)
                        val world = evening.steps[if (seen < own.last()) before else before.inc()].world
                        assertEquals(world.flags - evening.carry.flags, now.flags.keys)
                    }
                }
                answered.size
            }
        assertEquals(listOf(TWO, TWO, TWO, NONE), counts)
    }

    @Test
    fun sixChaptersAreReadQuickly() {
        val seasons = Seasons(referenceId)
        val file = seasons.play(SEED)
        val six = SeasonState(file.season.results)
        val times =
            List(RUNS) {
                measureTime {
                    for (number in seasons.episodes) {
                        val result = six.results[number.dec()]
                        assertNotNull(seasons.title.chapter(seasons.pack(number), six.carryFor(number), result))
                    }
                }.inWholeMilliseconds
            }
        assertEquals(SIX, seasons.episodes.count())
        System.out.appendLine("$SIX chapters: first ${times.first()} ms, best ${times.min()} ms")
        assertTrue(times.min() < BUDGET_MS, "$times")
    }

    private companion object {
        const val NONE = 0
        const val SECOND_OPTION = 1
        const val TWO = 2
        const val RUNS = 5
        const val SIX = 6
        const val BUDGET_MS = 200L
        const val SEED = 0L
    }
}
