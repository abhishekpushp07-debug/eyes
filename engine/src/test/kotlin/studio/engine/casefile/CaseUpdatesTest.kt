package studio.engine.casefile

import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.runBlocking
import studio.engine.session.History
import studio.engine.world.EpisodeKey
import studio.engine.world.SeasonState
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.Op
import studio.script.model.ir.PinDef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** He has played all of it, and then an update changes the script behind him. */
internal class CaseUpdatesTest {
    private val days = FourDays(mapOf(FourDays.ANY to SECOND_OPTION))
    private val season = days.play()

    private val his =
        season.file.season.results
            .last()
            .carry.flags

    private fun history(load: (Int) -> EpisodePack?) = History(days.title) { load(it.episode) }

    private fun finished(
        history: History = history { FourDays.packs[it.dec()] },
        saved: SeasonState = season.file.season,
    ): Book = runBlocking { history.book(season.evenings.last().frame(), saved) }

    /**
     * The writer gives a flag another name in the whole season, or takes it out, when he has played all of it. The
     * evenings as he had them are still there, and every row, day and exhibit stays (decision 81).
     */
    @Test
    fun anUpdateOfTheFlagsLeavesEveryRowDayAndExhibit() {
        val all = finished()
        assertTrue(his.size > FourDays.SECOND, "$his")
        for ((flag, update) in his.flatMap { flag -> updates(flag).map { flag to it } }) {
            val kept = History(days.title, { key, _ -> FourDays.packs[key.episode.dec()] }) { update[it.episode.dec()] }
            assertEquals(all.told(), finished(kept).told(), "$flag")
        }
    }

    /**
     * Without the evenings as he had them, one that asks for the flag may be left out, but it tells no other story. One
     * evening that is still there as he had it does not speak for the others, and an old save does not say what he played.
     */
    @Test
    fun anUpdateOfTheFlagsNeverTellsAnotherStory() {
        val old =
            season.file.season.results
                .map { it.copy(edition = "") }
        val saves = listOf(season.file.season, SeasonState(old.toPersistentList()))
        val asked = season.evenings.flatMapTo(mutableSetOf()) { it.pack.asked() }
        for ((flag, update) in asked.flatMap { flag -> updates(flag).map { flag to it } }) {
            for (kept in NONE..FourDays.LAST) {
                val played = { key: EpisodeKey -> FourDays.packs[key.episode.dec()].takeIf { key.episode == kept } }
                for (saved in saves) {
                    val history = History(days.title, { key, _ -> played(key) }) { update[it.episode.dec()] }
                    finished(history, saved).checkRows("$flag, with day $kept as it was", flag)
                }
            }
        }
    }

    private fun Book.checkRows(
        update: String,
        flag: FlagId,
    ) {
        for (chapter in finished().chapters) {
            val now = chapters.firstOrNull { it.number == chapter.number }
            val asks = flag in his && flag in FourDays.packs[chapter.number.dec()].asked()
            if (now != null || !asks) assertEquals(chapter.rows, now?.rows, "$update, on day ${chapter.number}")
        }
    }

    /**
     * He named Wick on the first day, and the second and the third ask for that. They are left out, and with them what he
     * sealed there. The other days keep their rows and numbers, and his papers theirs.
     */
    @Test
    fun anEveningThatNobodyCanTellAnyMoreLeavesAHoleAndMovesNothing() {
        val all = finished()
        val history = history { updates(FlagId("WICK")).first()[it.dec()] }
        val rest = finished(history)
        assertEquals(all.rows() - FourDays.SECOND - FourDays.THIRD, rest.rows())
        assertEquals(all.numbers(), rest.numbers())
        val days = rest.caseFile().days
        assertEquals(listOf(FourDays.FIRST, FourDays.LAST), days.map { it.number })
        assertEquals(all.caseFile().days.first(), days.first())
        // A file that opened with a line of the second day is still in his hands.
        val key =
            season.evenings
                .last()
                .world.episode
        val line = FourDays.op(FourDays.SECOND, "Here is the list, as I said.").op
        val opens = FileVisibility.AtAnchor(FileOrigin(key.season, FourDays.SECOND), line)
        assertEquals(setOf(opens), runBlocking { history.passed(key, season.file.season, setOf(opens)) })
    }

    /** An update changes something in every evening, and one of them is gone or does not fit. No flag has another name. */
    @Test
    fun oneHoleDragsNoOtherEveningWithIt() {
        val all = finished().rows()
        val update = FourDays.packs.map { it.edition("NEW") }
        for (gone in FourDays.FIRST..FourDays.THIRD) {
            val turned = update[gone.dec()].run { with(interactions.map { it.with(it.options.reversed()) }) }
            for (pack in listOf(null, turned)) {
                val rest = finished(history { if (it == gone) pack else update[it.dec()] })
                assertEquals(all - gone, rest.rows(), "without day $gone")
            }
        }
    }

    private fun Book.rows() = chapters.associate { it.number to it.rows }

    /** In the update he can find a paper on the first day already. He found it on the third, and he holds it once. */
    @Test
    fun aPaperThatNowComesEarlierIsHeldOnce() {
        val all = finished().caseFile()
        val later = FourDays.packs[FourDays.THIRD.dec()]
        val id =
            later.ops
                .filterIsInstance<Op.Grant>()
                .first()
                .pin
        val update = FourDays.packs.first().handing(later.pins.single { it.id == id })
        val now = finished(history { if (it == FourDays.FIRST) update else FourDays.packs[it.dec()] }).caseFile()
        assertEquals(all.exhibits.map { it.pin to it.number }, now.exhibits.map { it.pin to it.number })
        assertEquals(all.exhibits.map { it.episode }, now.exhibits.map { it.episode })
        assertEquals(all.days.map { it.moments }, now.days.map { it.moments })
        // Without the third day it is still his, wherever the script hands it to him.
        val rest = listOf(update, FourDays.packs[FourDays.SECOND.dec()], null, FourDays.packs.last())
        val held = finished(history { rest[it.dec()] }).caseFile().exhibits
        assertEquals(all.exhibits.single { it.pin == id }.number, held.single { it.pin == id }.number)
    }

    /** In the update a paper of the first day comes on the second. It keeps its number and its place among the others. */
    @Test
    fun aPaperThatNowComesLaterStaysInItsPlace() {
        val all = finished().caseFile()
        val ticket = PinId("P04")
        val first = FourDays.packs.first()
        // A step to the next one takes no row, so everything behind it stays where it was.
        val without =
            first.with(
                first.ops.mapIndexed { pc, op ->
                    if (op ==
                        Op.Grant(ticket)
                    ) {
                        Op.Jump(pc.inc())
                    } else {
                        op
                    }
                },
            )
        val second = FourDays.packs[FourDays.SECOND.dec()].handing(first.pins.single { it.id == ticket })
        val update = listOf(without, second) + FourDays.packs.drop(FourDays.SECOND)
        val now = finished(history { update[it.dec()] }).caseFile()
        assertEquals(FourDays.SECOND, now.exhibits.single { it.pin == ticket }.episode)
        assertEquals(all.exhibits.map { it.pin to it.number }, now.exhibits.map { it.pin to it.number })
    }

    /** An update hands out one paper more on an evening that is over. He never had it, so nothing says that he found it. */
    @Test
    fun aPaperThatHeNeverReceivedIsNotHis() {
        val all = finished().caseFile()
        val paper = PinDef(PinId("P99"), "A second tag", "It came with the update.")
        for (day in FourDays.FIRST..FourDays.LAST) {
            val now = finished(history { FourDays.packs[it.dec()].run { if (it == day) handing(paper) else this } })
            assertEquals(all.exhibits, now.caseFile().exhibits, "on day $day")
            assertEquals(all.days, now.caseFile().days, "on day $day")
        }
    }

    private fun EpisodePack.handing(paper: PinDef): EpisodePack {
        val road = ops.toMutableList().apply { add(indexOfLast { it is Op.Lock }, Op.Grant(paper.id)) }
        return with(road, pins + paper)
    }

    private fun EpisodePack.with(
        ops: List<Op>,
        pins: List<PinDef> = this.pins,
    ) = EpisodePack(header, ops, interactions, pages, pins, places, assets, direction, infoPages, tables)

    /** What stands in his case file, day by day, and nothing of what the script calls it. */
    private fun Book.told(): List<Any?> =
        chapters.map { listOf(it.number, it.rows, it.papers, it.answers, day(it.date)) } + listOf(numbers())

    private fun Book.numbers(): Map<PinId, Int?> =
        season.evenings
            .last()
            .world.inventory.pins.keys
            .associateWith(::number)

    /** The season asks for [flag] by another name, which is left instead of it, by nobody, and beside it. */
    private fun updates(flag: FlagId): List<List<EpisodePack>> {
        val other = FlagId("${flag.value}_NEW")

        fun Op.updated(): Op {
            if (this !is Op.JumpUnless) return this
            return copy(expr = FlagExpr(expr.terms.map { if (it.flag == flag) it.copy(flag = other) else it }))
        }
        return listOf(listOf(other), emptyList(), listOf(flag, other)).map { left ->
            FourDays.packs.map { pack ->
                val asked =
                    pack.interactions.map { def ->
                        def.with(def.options.map { if (flag in it.flags) it.leaving(it.flags - flag + left) else it })
                    }
                pack.with(asked).edition("$left", pack.ops.map { it.updated() })
            }
        }
    }

    private fun EpisodePack.edition(
        name: String,
        road: List<Op> = ops,
    ): EpisodePack {
        val now = header.copy(structureHash = name)
        return EpisodePack(now, road, interactions, pages, pins, places, assets, direction, infoPages, tables)
    }

    private fun EpisodePack.asked(): Set<FlagId> =
        ops.filterIsInstance<Op.JumpUnless>().flatMapTo(mutableSetOf()) { it.expr.flags }

    private companion object {
        const val NONE = 0
        const val SECOND_OPTION = 1
    }
}
