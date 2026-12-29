package studio.engine.casefile

import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.runBlocking
import studio.engine.query.CaseFile
import studio.engine.query.Cases
import studio.engine.query.pinOrigin
import studio.engine.session.History
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.engine.world.SeasonState
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.story.StoryEvents
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class CaseFilesTest {
    private val roads =
        listOf(
            emptyMap(),
            mapOf(FourDays.ANY to SECOND_OPTION, FourDays.DRAWER to SECOND_OPTION),
            mapOf(FourDays.CUPBOARD to FourDays.NOT_TARN),
            mapOf(FourDays.DRAWER to THIRD_OPTION, FourDays.ONCE to SECOND_OPTION),
        ).map(::FourDays)

    private fun FourDays.history(days: List<EpisodePack> = FourDays.packs) = History(title) { days[it.episode.dec()] }

    private fun CaseFile.texts(): List<String> =
        people.map { it.name } + exhibits.flatMap { listOfNotNull(it.title, it.words, it.from) } +
            days.flatMap { day -> day.moments.map { it.words } } +
            proved.flatMap { listOf(it.answer.asked, it.answer.said) } +
            open.map { it.words } + sealed.mapNotNull { it.said } + suspected.map { it.name } +
            scenes.flatMap { listOfNotNull(it.words, it.from, it.answer?.asked, it.answer?.said) }

    @Test
    fun nothingInTheFileIsOlderThanTheRowsHeHasRead() {
        for (days in roads) {
            val season = days.play()
            val history = days.history()
            for ((index, evening) in season.evenings.withIndex()) {
                val before = season.evenings.take(index).flatMap { it.read(it.world.seq) }
                for (frame in evening.frames()) {
                    val read = before + evening.read(frame.view.revealed)
                    val file = season.book(frame, history).caseFile()
                    val early = file.texts().filter { text -> read.none { text in it } }
                    assertEquals(emptyList(), early, "${frame.episode} at row ${frame.view.revealed}")
                }
            }
        }
    }

    @Test
    fun fourDaysAreInTheFileAsHeLivedThem() {
        val days = roads.last()
        val season = days.play()
        val file = season.book(season.evenings.last().frame(), days.history()).caseFile()
        assertEquals(listOf("Olm", "Tarn", "Wick", MASKED), file.people.map { it.name })
        assertEquals("1 08:41, 1 08:42, 1 08:43, 2 08:50", file.people.joinToString { file.at(it.met) })
        val company = listOf("olm tarn wick", "tarn wick olm sedge", "tarn olm", "sedge olm")
        assertEquals(company, file.days.map { day -> day.people.joinToString(" ") { it.value } })
        assertEquals((FourDays.FIRST..FourDays.LAST).toList(), file.days.map { it.number })
        val moments =
            listOf(
                "FOUND A key tag, DECIDED I will tell nobody that you asked., FOUND Sign-in sheet, " +
                    "FOUND Corridor photo, FOUND A bus ticket, PROVED Wick, with the second key",
                "FOUND List of keys, SEALED Put a name in the drawer., FOUND A strange number, DECIDED Who are you?, " +
                    "FOUND Porter's page",
                "FOUND Oil on the lock, FOUND What the porter said, FOUND Day sheet, " +
                    "PROVED The one from the workshop, SEALED Say it once, for the drawer.",
                "FOUND A name for the number, OPENED Somebody else, OPENED " +
                    FourDays.sentence("He took it for somebody"),
            )
        assertEquals(moments, file.days.map { day -> day.moments.joinToString { "${it.kind} ${it.words}" } })
        val from = listOf(null, "Olm", "Tarn", "Tarn", "Tarn", MASKED, "Olm", null, "Tarn", "Tarn", MASKED)
        assertEquals(from, file.exhibits.map { it.from })
        assertEquals((FourDays.FIRST..from.size).toList(), file.exhibits.map { it.number })
        val minutes =
            listOf(
                "1 08:40, 1 08:46, 1 08:50, 1 08:52",
                "2 08:31, 2 08:50, 2 08:50",
                "3 08:30, 3 08:36, 3 08:36",
                "4 08:31",
            )
        assertEquals(minutes.joinToString(), file.exhibits.joinToString { file.at(it.at) })
        assertEquals(
            listOf("P01 P02", "P07 P08"),
            file.proved.map { fact ->
                fact.exhibits.joinToString(" ") { file.pin(it) }
            },
        )
        assertEquals(listOf("Somebody else", FourDays.sentence("He took it for somebody")), file.sealed.map { it.said })
    }

    /** The day in the story and the minute. */
    private fun CaseFile.at(minute: StoryInstant?): String =
        assertNotNull(minute).let { "${days.single { day -> day.date == it.date }.number} ${it.clock.format()}" }

    private fun CaseFile.pin(number: Int): String = exhibits.single { it.number == number }.pin.value

    @Test
    fun everyPaperLeadsBackToItsMessage() {
        val days = roads.first()
        val season = days.play()
        val history = days.history()
        for (evening in season.evenings) {
            val frame = evening.frame()
            val file = season.book(frame, history).caseFile()
            for (paper in file.exhibits) {
                val tonight = frame.pinOrigin(paper.pin)
                // Only the case file still knows where an older paper came from.
                if (paper.episode != frame.episode.episode) assertNull(tonight)
                if (tonight != null) assertEquals(tonight.thread to tonight.seq, paper.thread to paper.row)
                val chat = paper.thread ?: continue
                val before =
                    SeasonState(
                        season.file.season.results
                            .take(frame.episode.episode.dec())
                            .toPersistentList(),
                    )
                val rows = runBlocking { history.thread(chat, before, frame.view) }
                val row = rows.single { it.episode == paper.episode && it.item.seq == paper.row }.item
                assertTrue(row is Item.Pill || (row as Item.Bubble).from != frame.view.raw.player, "${paper.pin}")
            }
            assertEquals(CHATS.take(evening.pack.header.episode).flatten(), file.exhibits.map { it.thread?.value })
            assertEquals(APPS.take(evening.pack.header.episode).flatten(), file.exhibits.map { it.app?.value })
        }
    }

    @Test
    fun aNumberStaysANumberUntilTheEnd() {
        for (days in roads) {
            val season = days.play()
            val history = days.history()
            for (evening in season.evenings) {
                for (frame in evening.frames()) {
                    val file = season.book(frame, history).caseFile()
                    val said = evening.read(frame.view.revealed).any { "My name is Sedge" in it }
                    val named = file.texts().filter { "Sedge" in it }
                    assertTrue(named.isEmpty() || said, "$named")
                    assertTrue(
                        file.people.none { "Sedge" in it.name } && file.exhibits.none { "Sedge" in it.from.orEmpty() },
                    )
                }
            }
        }
    }

    @Test
    fun anEnvelopeIsEmptyUntilTheStoryHasOpenedIt() {
        for (days in roads) {
            val season = days.play()
            val history = days.history()
            for (frame in season.evenings.flatMap { it.frames() }) {
                val sealed = season.book(frame, history).caseFile().sealed
                val open = frame.view.pills(StoryEvents.SEAL_OPENED).map { it.event.fields.getValue("id") }
                assertEquals(open, sealed.filter { it.said != null }.map { it.id })
                assertTrue(sealed.filter { it.id !in open }.all { it.exhibits.isEmpty() })
                if ("wednesday" in open) assertTrue(sealed.last().exhibits.isNotEmpty())
            }
        }
    }

    @Test
    fun aWordToAGroupIsAWordToNobodyInParticular() {
        val first = FourDays.packs.first()
        val line = first.ops.indexOfFirst { ((it as? Op.Say)?.body as? Body.Text)?.text.orEmpty().startsWith(GONE) }
        val own =
            first.ops.mapIndexed { pc, op ->
                if (pc ==
                    line
                ) {
                    (op as Op.Say).copy(from = ContactId("ash"))
                } else {
                    op
                }
            }
        val pack = first.run { EpisodePack(header, own, interactions, pages, pins, places, assets, direction) }
        val days = FourDays(days = listOf(pack))
        val season = days.play()
        val evening = season.evenings.single()
        val spoken = evening.frames().first { frame -> evening.read(frame.view.revealed).any { GONE in it } }
        val then = season.book(spoken, days.history(listOf(pack))).caseFile()
        assertTrue(then.people.isEmpty() && then.days.all { it.people.isEmpty() })
        val file = season.book(evening.frame(), days.history(listOf(pack))).caseFile()
        assertEquals(listOf("Tarn", "Wick", "Olm"), file.people.map { it.name })
    }

    @Test
    fun theBoardAsksInTheSameWords() {
        val season = roads.first().play()
        val evening = season.evenings.first()
        val asked = evening.journal.inputs.indexOfFirst { it is Input.Submit }
        val board = assertNotNull(Cases.board(evening.frame(asked)))
        val file = season.book(evening.frame(), roads.first().history()).caseFile()
        assertEquals("Who could open it after six?", board.asked)
        assertEquals(
            board.asked,
            file.proved
                .first()
                .answer.asked,
        )
    }

    /** Only a word of the title that opens a tool goes. A time, a name or a word without capital letters is the writer's. */
    @Test
    fun aQuestionKeepsEverythingButTheWordThatOpensItsTool() {
        val monday = FourDays.packs.first()
        for (asked in listOf("रात · किसने देखा?", "18.45 · Who was still here?", "KEY 3 · Who had it?")) {
            for (written in listOf(asked, "CASE · $asked")) {
                val pack =
                    monday.with(
                        monday.interactions.map {
                            if (FourDays.CUPBOARD in
                                it.prompt
                            ) {
                                it.saying(written)
                            } else {
                                it
                            }
                        },
                    )
                val days = FourDays(days = listOf(pack))
                val season = days.play()
                val evening = season.evenings.single()
                val open = evening.journal.inputs.indexOfFirst { it is Input.Submit }
                assertEquals(asked, Cases.board(evening.frame(open))?.asked)
                val file = season.book(evening.frame(), days.history(listOf(pack))).caseFile()
                assertEquals(listOf(asked), file.proved.map { it.answer.asked })
            }
        }
    }

    private fun InteractionDef.saying(words: String) =
        InteractionDef(present, tool, resolve, words, anchor, options, closesAt)

    private companion object {
        const val SECOND_OPTION = 1
        const val THIRD_OPTION = 2
        const val GONE = "The blue folder is gone."
        val CHATS =
            listOf(
                listOf(null, null, "tarn", "tarn"),
                listOf("tarn", "unknown", null),
                listOf(null, "tarn", null),
                listOf("unknown"),
            )
        val APPS =
            listOf(
                listOf(null, "files", null, null),
                listOf(null, null, "files"),
                listOf(null, null, "files"),
                listOf(null),
            )
    }
}
