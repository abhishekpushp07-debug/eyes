package studio.engine.casefile

import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.runBlocking
import studio.engine.director.silent
import studio.engine.ending.Seasons
import studio.engine.referenceId
import studio.engine.session.History
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.EpisodeKey
import studio.engine.world.SeasonState
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Presentation
import studio.script.model.story.Mark
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.measureTime

internal class ChaptersTest {
    private val days = FourDays(mapOf(FourDays.ANY to SECOND_OPTION))
    private val season = days.play()
    private val history = history { FourDays.packs[it.dec()] }
    private val numbers = FourDays.FIRST..FourDays.LAST

    private fun history(load: (Int) -> EpisodePack?) = History(days.title) { load(it.episode) }

    private fun finished(history: History = this.history): Book =
        runBlocking { history.book(season.evenings.last().frame(), season.file.season) }

    private fun Book.pages(): List<List<Any>> = chapters.map { it.page() }

    @Test
    fun tonightAtItsEndIsTheChapterOfTomorrow() {
        val tomorrow = finished()
        for (evening in season.evenings) {
            val live = season.book(evening.frame(), history)
            val number = live.chapters.last().number
            assertEquals(tomorrow.pages()[number.dec()], live.pages().last())
            for (op in evening.pack.ops.indices) {
                val mark = Mark.Reached(number, op)
                assertEquals(tomorrow.reached(mark), live.reached(mark), "op $op")
            }
        }
    }

    @Test
    fun numbersAndDaysStayWhenMoreComesAndWhenAPackIsGone() {
        val all = finished()
        val pins =
            season.evenings
                .last()
                .world.inventory.pins.keys
        assertEquals((FourDays.FIRST..pins.size).toList(), pins.map { assertNotNull(all.number(it)) }.sorted())
        for (evening in season.evenings) {
            for (frame in evening.frames()) {
                val now = season.book(frame, history)
                val held =
                    frame.view.raw.inventory.pins
                        .filterValues { it.grantedSeq <= frame.view.revealed }
                for (pin in held.keys) assertEquals(all.number(pin), now.number(pin), "$pin in ${frame.episode}")
            }
        }
        for (gone in numbers) {
            val rest = finished(history { number -> FourDays.packs[number.dec()].takeIf { number != gone } })
            assertEquals(numbers - gone, rest.chapters.map { it.number })
            assertEquals(all.pages() - listOf(all.pages()[gone.dec()]), rest.pages())
            assertEquals(pins.map(all::number), pins.map(rest::number))
        }
    }

    @Test
    fun daysStayWhereTheyAreAcrossAPauseAndAreUnknownWithoutTheFirst() {
        val dates =
            FourDays.packs.map { it.header.date }.map {
                if (it ==
                    FourDays.packs
                        .first()
                        .header.date
                ) {
                    it
                } else {
                    it.copy(day = it.day + PAUSE)
                }
            }
        val packs = FourDays.packs.zip(dates) { pack, date -> pack.on(date) }
        val own = packs.first()
        val turned = own.with(own.interactions.map { it.with(it.options.reversed()) })
        val counted = listOf(FourDays.FIRST) + (FourDays.SECOND..FourDays.LAST).map { it + PAUSE }

        fun days(load: (Int) -> EpisodePack?) = finished(history(load)).let { dates.map(it::day) }
        assertEquals(counted, days { packs[it.dec()] })
        assertEquals(counted, days { if (it == FourDays.FIRST) turned else packs[it.dec()] })
        assertEquals(counted, days { number -> packs[number.dec()].takeIf { number == FourDays.FIRST } })
        assertEquals(dates.map { null }, days { number -> packs[number.dec()].takeIf { number > FourDays.FIRST } })
        val first = season.evenings.first()
        assertEquals(FourDays.FIRST, season.book(first.frame(), history).day(dates.first()))
    }

    /** Row by row what the engine gave out, without the silent rows, which only the program reads. */
    private fun Evening.shown(seen: Int): List<Int> =
        steps
            .flatMap { it.emits }
            .mapNotNull { (it as? Emit.ItemAdded)?.item }
            .filter { it.seq in FourDays.FIRST..seen && !it.silent }
            .map { it.seq }

    /** The engine has the whole evening in the save while its last rows are still coming. */
    @Test
    fun anEveningInTheSaveIsNotToldBeforeItIsRead() {
        for (evening in season.evenings) {
            val inputs = evening.journal.inputs.size
            val number = evening.pack.header.episode
            val saved =
                SeasonState(
                    season.file.season.results
                        .take(number)
                        .toPersistentList(),
                )
            val end = evening.steps[inputs].world.seq
            for (seen in (if (inputs == NONE) NONE else evening.steps[inputs.dec()].world.seq)..end) {
                val book = runBlocking { history.book(evening.frame(inputs, seen), saved) }
                assertEquals(number, book.chapters.last().number)
                val rows = book.chapters.last().rows
                assertEquals(evening.shown(seen), rows.map { it.item.seq })
            }
        }
    }

    @Test
    fun aPackThatTellsAnotherStoryNowIsLeftOut() {
        val own = FourDays.packs.first()
        val turned = own.with(own.interactions.map { it.with(it.options.reversed()) })
        // His old answers would pass here, but the first of them answers something else now.
        val reply = own.interactions.first()
        val card = InteractionDef(Presentation.CARD, null, reply.resolve, reply.prompt, null, reply.options)
        for (changed in listOf(turned, own.with(listOf(card) + own.interactions.drop(FourDays.FIRST)))) {
            val rest = finished(history { if (it == FourDays.FIRST) changed else FourDays.packs[it.dec()] })
            assertEquals(numbers - FourDays.FIRST, rest.chapters.map { it.number })
        }
    }

    @Test
    fun nothingBehindTheScreenIsInTheBook() {
        for (evening in season.evenings) {
            for (frame in evening.frames()) {
                val tonight = season.book(frame, history).chapters.last()
                val shown = evening.shown(frame.view.revealed)
                assertEquals(shown, tonight.rows.map { it.item.seq })
            }
        }
    }

    @Test
    fun hisWordsAreThereAtOnceAndTheRestOnceTheReactionIsRead() {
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
                        val now = season.book(evening.frame(before.inc(), seen), history).chapters.last()
                        val since = now.answers.drop(answered.indexOf(before)).map { it.told }
                        assertEquals(if (seen < own.first()) emptyList() else listOf(seen == own.last()), since)
                        val world = evening.steps[if (seen < own.first()) before else before.inc()].world
                        assertEquals(world.flags, now.flags)
                    }
                }
                answered.size
            }
        assertEquals(listOf(TWO, TWO, TWO, NONE), counts)
    }

    @Test
    fun aFlagIsReachedWithTheAnswerThatBroughtIt() {
        val all = finished()
        val given = all.chapters.flatMap { it.answers }
        for ((flag, index) in listOf("WICK" to SECOND_OPTION, "SAID_T" to TWO)) {
            val place = assertNotNull(all.reached(FourDays.flag(flag)))
            assertEquals(given[index].answer.episode to given[index].from, place.episode to place.row)
            assertEquals(given[index].answer.at, place.at)
        }
        assertNull(all.reached(FourDays.flag("QUIET")))
    }

    @Test
    fun sixChaptersAreReadQuickly() {
        val seasons = Seasons(referenceId)
        val file = seasons.play(SEED)
        val packs = seasons.episodes.associateWith(seasons::pack)
        val key =
            assertNotNull(
                file.season.results.size
                    .takeIf { it == SIX },
            )
        val times =
            List(RUNS) {
                measureTime {
                    val history = History(seasons.title) { packs[it.episode] }
                    val last =
                        EpisodeKey(
                            seasons.title.manifest.id,
                            packs.values
                                .first()
                                .header.season,
                            key.inc(),
                        )
                    val evenings = runBlocking { history.episodes(last, file.season) }
                    val day = runBlocking { history.firstDay() }
                    val book = Book(seasons.title, evenings, file.season.results.map { it.carry }, day)
                    assertEquals(SIX, book.chapters.count { it.rows.isNotEmpty() && it.answers.size < Int.MAX_VALUE })
                }.inWholeMilliseconds
            }
        System.out.appendLine("$SIX chapters: first ${times.first()} ms, best ${times.min()} ms")
        assertTrue(times.min() < BUDGET_MS, "$times")
    }

    private companion object {
        const val NONE = 0
        const val SECOND_OPTION = 1
        const val TWO = 2
        const val PAUSE = 3
        const val RUNS = 5
        const val SIX = 6
        const val BUDGET_MS = 200L
        const val SEED = 0L
    }
}
