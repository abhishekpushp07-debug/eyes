package studio.engine.casefile

import kotlinx.coroutines.runBlocking
import studio.engine.query.CaseFile
import studio.engine.query.visibleFragment
import studio.engine.session.History
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.Threads
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class OpenThingsTest {
    private val quiet = FourDays()
    private val loud = FourDays(mapOf(FourDays.ANY to SECOND_OPTION, FourDays.CUPBOARD to FourDays.NOT_TARN))

    @Test
    fun aPromiseIsOpenFromTheLineThatMadeItToTheLineThatKeptIt() {
        for (days in listOf(quiet, loud)) {
            val season = days.play()
            val history = History(days.title) { FourDays.packs[it.episode.dec()] }
            val read = mutableSetOf<String>()
            for (evening in season.evenings) {
                val lines =
                    evening.world.threads.values
                        .flatMap { it.items }
                        .filterIsInstance<Item.Bubble>()
                for (frame in evening.frames()) {
                    lines.filter { it.seq in FourDays.FIRST..frame.view.revealed }.mapTo(read) { it.visibleFragment() }
                    val open = season.book(frame, history).caseFile().open
                    val owed =
                        PROMISES.filter { (_, made, kept) ->
                            read.any { made in it } && read.none { kept in it }
                        }
                    assertEquals(owed.map { it.first }, open.map { it.id })
                }
            }
        }
    }

    @Test
    fun whatIsOwedStandsInTheWordsOfTheWriterWithItsMinute() {
        val history = History(quiet.title) { FourDays.packs[it.episode.dec()] }
        val open =
            quiet
                .play()
                .run { book(evenings.first().frame(), history) }
                .caseFile()
                .open
        val words =
            listOf(
                "I will bring the copy, if I can find it.",
                "I will tell you why it matters.",
                "I will tell nobody that you asked.",
                "I will send you the list of keys tomorrow.",
            )
        assertEquals(words, open.map { it.words })
        val minutes = open.map { assertNotNull(it.since) }
        assertEquals(minutes.sorted(), minutes)
        assertEquals(listOf("08:43", "08:46", "08:46", "08:50"), minutes.map { it.clock.format() })
    }

    /** Whoever promises the same again owes it since the first time, and it keeps its place. */
    @Test
    fun aPromiseMadeAgainIsAsOldAsTheFirst() {
        val monday = FourDays.packs.first()
        val again = FourDays.op(FourDays.FIRST, "Keep the sheet.")
        val made =
            assertNotNull(Threads.TABLE.of(monday)).all.map { promise ->
                promise.run { Threads.Promise(id, words, if (id == "copy") listOf(again) + opens else opens, closes) }
            }
        val table = monday.direction + (Threads.TABLE.name to Threads.TABLE.encode(Threads(made)))
        val pack = monday.with(monday.interactions, table)
        val season = FourDays(days = listOf(pack)).play()
        val first =
            season
                .book(season.evenings.single().frame(), History(quiet.title) { pack })
                .caseFile()
                .open
                .first()
        assertEquals("copy" to "08:43", first.id to first.since?.clock?.format())
    }

    /** Whoever names nobody hears of the copy from the one he did not name. */
    @Test
    fun theSecondRoadOwesNothingInTheEnd() {
        assertEquals(emptyList(), loud.play().after { FourDays.packs[it.dec()] })
    }

    @Test
    fun anEveningThatIsGoneMayHaveKeptIt() {
        val season = quiet.play()
        assertEquals(listOf("copy"), season.after { FourDays.packs[it.dec()] })
        for (gone in FourDays.FIRST..FourDays.LAST) {
            assertEquals(emptyList(), season.after { number -> FourDays.packs[number.dec()].takeIf { number != gone } })
        }
    }

    /** What is owed when everything is over. */
    private fun Season.after(load: (Int) -> EpisodePack?): List<String> {
        val history = History(quiet.title) { load(it.episode) }
        return runBlocking { history.book(evenings.last().frame(), file.season) }.caseFile().open.map { it.id }
    }

    @Test
    fun aQuestionLiesThereFromTheNextRowUntilHeAnswersIt() {
        val pack = asking("You were here first.")
        val season = FourDays(mapOf(QUESTION to SECOND_OPTION), listOf(pack)).play()
        val history = History(quiet.title) { pack }
        val evening = season.evenings.single()
        val answered = evening.journal.inputs.indexOf(Input.Choose(pack.interactions.lastIndex, SECOND_OPTION))
        val asked = evening.steps[answered].world
        val next =
            asked.threads.values
                .flatMap { it.items }
                .single { (it as? Item.Bubble)?.visibleFragment() == WHY }
        for (inputs in evening.steps.indices) {
            for (row in FourDays.FIRST..evening.steps[inputs].world.seq) {
                val open = season.book(evening.frame(inputs, row), history).caseFile().open
                val lying = open.filter { it.id.startsWith("${FourDays.FIRST}.") }
                val expected = if (inputs == answered && row >= next.seq) listOf(QUESTION) else emptyList()
                assertEquals(expected, lying.map { it.words }, "row $row after $inputs")
                if (lying.isNotEmpty()) assertEquals(lying, open.takeLast(lying.size))
                assertTrue(lying.all { it.since?.clock?.format() == "08:43" }, "the last thing said before it")
            }
        }
    }

    @Test
    fun nobodyCanAnswerOnceTheEveningIsOver() {
        val pack = asking("Keep the sheet.")
        val season = FourDays(days = listOf(pack)).play()
        val history = History(quiet.title) { pack }
        val evening = season.evenings.single()
        for (frame in evening.frames()) {
            val open = season.book(frame, history).caseFile().open
            assertTrue(open.none { it.words == QUESTION })
        }
    }

    /** The first day with a question that he may leave, in place of a [line]. */
    private fun asking(line: String): EpisodePack {
        val day = FourDays.packs.first()
        val at = FourDays.op(FourDays.FIRST, line).op
        val options = listOf(OptionDef("In the drawer"), OptionDef("Under the lamp"))
        val question = InteractionDef(Presentation.CARD, null, Resolution.OPTIONAL, QUESTION, null, options)
        val ops = day.ops.mapIndexed { pc, op -> if (pc == at) Op.Ask(day.interactions.size) else op }
        return day.run {
            EpisodePack(header, ops, interactions + question, pages, pins, places, assets, direction, infoPages, tables)
        }
    }

    private companion object {
        const val SECOND_OPTION = 1
        const val QUESTION = "Where do you look first?"
        const val WHY = "I will tell you why it matters. Not today."

        /** The name of a promise, the line that makes it and the line that keeps it, in the order in which they are made. */
        val PROMISES =
            listOf(
                Triple("copy", "I will bring the copy", "I found the copy"),
                Triple("why", "I will tell you why it matters", "You wanted to know why it matters"),
                Triple("silence", "I will tell nobody that you asked", "Nobody told you that I had asked"),
                Triple("list", "I will send you the list of keys", "Here is the list"),
            )
    }
}
