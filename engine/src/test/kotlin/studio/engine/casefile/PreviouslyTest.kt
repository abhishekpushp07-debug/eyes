package studio.engine.casefile

import kotlinx.collections.immutable.toPersistentList
import studio.engine.ending.Seasons
import studio.engine.query.CaseFile
import studio.engine.query.CaseFile.About
import studio.engine.query.CaseFile.Scene
import studio.engine.query.visibleFragment
import studio.engine.session.History
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.story.Threads
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class PreviouslyTest {
    private val days = FourDays()
    private val me =
        days.title.cast.contacts
            .single { it.kind == ContactKind.ME }
            .id

    private val photo = Body.Media("photo", assets = listOf(AssetId("corridor")))

    private fun Season.fileAfter(
        evening: Int,
        pack: EpisodePack? = null,
        row: Int? = null,
    ): CaseFile {
        val history =
            History(days.title) { key ->
                pack?.takeIf { it.header.episode == key.episode }
                    ?: FourDays.packs[key.episode.dec()]
            }
        val night = evenings[evening.dec()]
        val inputs = night.steps.indexOfFirst { it.world.seq >= (row ?: night.world.seq) }
        return book(night.frame(inputs, row ?: night.world.seq), history).caseFile()
    }

    private fun CaseFile.told(away: Long = MONTH): List<String> =
        previously(
            away,
        ).map { "${it.day} ${it.about} ${it.from.orEmpty()}: ${it.words} / ${it.answer?.said.orEmpty()}" }

    @Test
    fun theLongerHeWasAwayTheMoreHeIsTold() {
        val start =
            FourDays.packs
                .first()
                .header.date
        val scenes =
            "5 1 7 2 8 3 6 4"
                .split(
                    " ",
                ).map { Scene(it.toInt(), start.copy(day = it.toInt()), About.OPEN, it) }
        val file = CaseFile(scenes = scenes.toPersistentList())
        val told =
            listOf(
                -DAY to "",
                DAY - HOUR to "",
                DAY to "5",
                WEEK.dec() to "5",
                WEEK to "1 5 7",
                MONTH.dec() to "1 5 7",
                MONTH to "1 2 3 5 7 8",
                Long.MAX_VALUE to "1 2 3 5 7 8",
            )
        for ((away, days) in told) assertEquals(days, file.previously(away).joinToString(" ") { it.words }, "$away")
        assertEquals("1 5", file.previously(MONTH, most = TWO).joinToString(" ") { it.words })
        assertEquals("5", file.previously(DAY, most = TWO).joinToString(" ") { it.words })
        assertEquals("", file.previously(MONTH, most = NONE).joinToString(" ") { it.words })
    }

    @Test
    fun oneDecisionIsNotToldInSixWays() {
        val file = days.play().fileAfter(FourDays.FIRST)
        assertEquals(listOf("1 DECIDED : $WHY / I will tell nobody that you asked."), file.told())
    }

    @Test
    fun whatHeDecidedLastComesFirstAndThenWhatIsOpen() {
        val season = days.play()
        val copy = "1 OPEN : I will bring the copy, if I can find it. / "
        val number = "2 DECIDED : You are looking for something blue. So was I. / Who are you?"
        val drawer = "Say it once, for the drawer. / "
        assertEquals(listOf(copy, number), season.fileAfter(FourDays.SECOND).told())
        assertEquals(listOf(copy, number, "3 SEALED : $drawer"), season.fileAfter(FourDays.THIRD).told())
        val last = "3 DECIDED : $drawer" + FourDays.sentence("He took it for himself")
        assertEquals(listOf(copy, number, last), season.fileAfter(FourDays.LAST).told())
        assertEquals(listOf(last), season.fileAfter(FourDays.LAST).told(DAY))
        // He had proved something that day, and nobody had asked him for more yet.
        val more = season.evenings[FourDays.THIRD.dec()].row("One more, and I will not say")
        val proved = "3 PROVED : Who had key 3? / The one from the workshop"
        assertEquals(listOf(copy, number, proved), season.fileAfter(FourDays.THIRD, row = more).told())
    }

    /** Nothing is owed here, so what he proved is the second thing he hears, and the newest comes first. */
    @Test
    fun whatHeProvedLastComesBeforeWhatHeProvedFirst() {
        val packs = FourDays.packs.map { it.with(it.interactions, it.direction - Threads.TABLE.name) }
        val season = FourDays(days = packs).play(through = FourDays.THIRD)
        val evening = season.evenings.last()
        val row = evening.row("One more, and I will not say")
        val inputs = evening.steps.indexOfFirst { it.world.seq >= row }
        val book = season.book(evening.frame(inputs, row), History(days.title) { packs[it.episode.dec()] })
        val told = book.caseFile().previously(MONTH, most = TWO)
        val wanted = listOf(FourDays.SECOND to About.DECIDED, FourDays.THIRD to About.PROVED)
        assertEquals(wanted, told.map { it.day to it.about })
    }

    @Test
    fun whoIsThereTonightComesWithTheFirstThingTheyWrote() {
        val season = days.play()
        val tarn = season.evenings.first().row("Not me.")
        val file = season.fileAfter(FourDays.FIRST, row = tarn)
        assertEquals(listOf("1 MET Olm: The blue folder is gone. Did one of you take it home? / "), file.told())
        // One evening ends before he has decided anything. Next morning only Tarn has written so far.
        val end =
            FourDays.packs
                .first()
                .ops
                .last()
        val short = first { ops -> ops.take(FourDays.op(FourDays.FIRST, "Nor me.").op) + end }
        val two = FourDays(days = listOf(short, FourDays.packs[FourDays.FIRST])).play()
        val list = two.evenings.last().row("Here is the list")
        val met = "1 MET Tarn: Not me. The cupboard was locked when I left. / "
        assertEquals(listOf(met), two.fileAfter(FourDays.SECOND, short, list).told())
    }

    @Test
    fun whatHeWroteHimselfIsNotHowHeMetSomebody() {
        val (mine, theirs, olm) =
            listOf(FOLDER, "Not me.", "You were here first").map { FourDays.op(FourDays.FIRST, it).op }
        val pack =
            first { ops ->
                ops
                    .with(ops.take(mine).indexOfLast { it is Op.Enter }) { ops.take(olm).last { it is Op.Enter } }
                    .with(mine) { (it as Op.Say).copy(from = me) }
                    .with(theirs) { (it as Op.Say).copy(from = (ops[olm] as Op.Say).from) }
            }
        val season = FourDays(days = listOf(pack)).play()
        val row = season.evenings.single().row("Not me.")
        val met = "1 MET Olm: Not me. The cupboard was locked when I left. / "
        assertEquals(listOf(met), season.fileAfter(FourDays.FIRST, pack, row).told())
    }

    @Test
    fun aSceneBringsThePictureHeAnsweredOrWasSent() {
        for ((line, body) in listOf(WHY to photo, FOLDER to photo, WHY to Body.Media("voice", assets = photo.assets))) {
            val at = FourDays.op(FourDays.FIRST, line).op
            val pack = first { ops -> ops.with(at) { (it as Op.Say).copy(body = body) } }
            val season = FourDays(days = listOf(pack)).play()
            val row = if (line == WHY) null else season.evenings.single().row { it.body == body }
            val scene = season.fileAfter(FourDays.FIRST, pack, row).previously(DAY).single()
            assertEquals(if (line == WHY) About.DECIDED else About.MET, scene.about)
            assertEquals(photo.assets.single().takeIf { body == photo }, scene.media)
        }
        assertNull(
            days
                .play()
                .fileAfter(FourDays.FIRST)
                .previously(DAY)
                .single()
                .media,
        )
    }

    @Test
    fun aPictureFromAnotherChatIsNotWhatHeAnswered() {
        val heard = FourDays.op(FourDays.SECOND, "And I heard who said my name").op
        val bare = listOf("Do you know yet who it was", "Reply").map { FourDays.op(FourDays.SECOND, it).op }
        val second =
            FourDays.packs[FourDays.FIRST].changed { ops ->
                val chats = bare.associateWith { pc -> ops.take(pc).last { it is Op.Enter } }
                ops.with(heard.inc()) { (ops[heard] as Op.Say).copy(body = photo) }.mapIndexed { pc, op ->
                    chats[pc]
                        ?: op
                }
            }
        val season = FourDays(days = listOf(FourDays.packs.first(), second)).play()
        val scene = season.fileAfter(FourDays.SECOND, second).previously(DAY).single()
        assertEquals("2 SEALED Put a name in the drawer. null", scene.run { "$day $about $words $media" })
    }

    @Test
    fun nothingHeldUntilTheListenerSaidSo() {
        val season = days.play()
        val history = History(days.title) { FourDays.packs[it.episode.dec()] }
        for (frame in season.evenings[FourDays.SECOND].frames()) {
            val file = season.book(frame, history).caseFile()
            val facts = file.proved.map { it.answer }
            assertTrue(file.scenes.filter { it.about == About.PROVED }.all { it.answer in facts })
        }
    }

    /** The first day with other operations, as many as before or fewer. */
    private fun first(change: (List<Op>) -> List<Op>): EpisodePack = FourDays.packs.first().changed(change)

    private fun EpisodePack.changed(change: (List<Op>) -> List<Op>): EpisodePack =
        EpisodePack(header, change(ops), interactions, pages, pins, places, assets, direction, infoPages, tables)

    private fun List<Op>.with(
        at: Int,
        change: (Op) -> Op,
    ): List<Op> = mapIndexed { pc, op -> if (pc == at) change(op) else op }

    private fun Evening.row(words: String): Int = row { words in it.visibleFragment() }

    private fun Evening.row(which: (Item.Bubble) -> Boolean): Int =
        world.threads.values
            .flatMap { it.items }
            .filterIsInstance<Item.Bubble>()
            .single(which)
            .seq

    @Test
    fun whateverHeIsToldStandsInHisOwnGame() {
        val seasons = Seasons(TITLE)
        val history = History(seasons.title) { seasons.pack(it.episode) }
        var scenes = NONE
        for (seed in SEED until PLAYERS) {
            val season = seasons.walk(seed)
            val evening = season.evenings[(seed % season.evenings.size).toInt()]
            val inputs = (seed / season.evenings.size % evening.steps.size).toInt()
            val before = if (inputs == NONE) NONE else evening.steps[inputs.dec()].world.seq
            val frame =
                evening.frame(
                    inputs,
                    before + (seed % (evening.steps[inputs].world.seq - before).inc()).toInt(),
                )
            val read =
                season.evenings.takeWhile { it !== evening }.flatMap { it.read(it.world.seq) } +
                    evening.read(frame.view.revealed)
            for (scene in season.book(frame, history).caseFile().previously(MONTH)) {
                val words = listOfNotNull(scene.words, scene.from, scene.answer?.said)
                assertEquals(emptyList(), words.filter { word -> read.none { word in it } }, "$seed")
                assertEquals(scene.about in setOf(About.DECIDED, About.PROVED), scene.answer != null)
                scenes++
            }
        }
        System.out.appendLine("$scenes scenes in $PLAYERS seasons")
        assertTrue(scenes > PLAYERS)
    }

    private companion object {
        const val TITLE = "p72"
        const val WHY = "I will tell you why it matters. Not today."
        const val FOLDER = "The blue folder is gone"
        const val NONE = 0
        const val TWO = 2
        const val SEED = 0L
        const val PLAYERS = 2_000L
        const val HOUR = 3_600_000L
        const val DAY = 24 * HOUR
        const val WEEK = 7 * DAY
        const val MONTH = 30 * DAY
    }
}
