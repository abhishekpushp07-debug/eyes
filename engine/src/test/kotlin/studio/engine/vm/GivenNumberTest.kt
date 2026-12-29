package studio.engine.vm

import studio.engine.save.CurrentEpisode
import studio.engine.session.ReplayCodes
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Rng
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.SeasonDef
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.ClauseTerms
import studio.script.model.ir.Details
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Phrase
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The number of a declared answer, and a bubble inside a set, mean the same when an episode is read back. */
@Suppress("MagicNumber")
internal class GivenNumberTest {
    private val room = ThreadId("room")
    private val me = Contact(ContactId("me"), "Me", kind = ContactKind.ME)
    private val ash = Contact(ContactId("ash"), "Ash")
    private val chat = ThreadDef(room, "Room", ThreadKind.CHAT, "Ash", AppId("messages"), listOf(me.id, ash.id))
    private val seasons = listOf(SeasonDef(SeasonId("s1"), "", emptyList()))
    private val manifest = TitleManifest(TitleId("sample"), "Sample", 1, 1, seasons = seasons)
    private val title =
        TitlePack(
            manifest,
            Cast(listOf(me, ash), listOf(chat)),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
        )

    private fun said(words: String) = Target.Message(room, words)

    private fun pack(
        targets: List<Target>,
        vararg lines: String,
    ): EpisodePack {
        val question =
            InteractionDef(
                Presentation.TOOL,
                "cross",
                Resolution.COMMIT,
                "Show",
                null,
                listOf(OptionDef("It", targets = targets)),
            )
        val ops =
            listOf(Op.Enter(OpContext.InThread(room))) + lines.map { Op.Say(ash.id, Body.Text(it)) } +
                listOf(Op.Ask(0), Op.Lock("", true))
        val header = PackHeader(manifest.id, SeasonId("s1"), 1, "", StoryDate(2028, 2, 28), "")
        return EpisodePack(header, ops, listOf(question)).withHashes()
    }

    private fun accepts(
        pack: EpisodePack,
        input: Input,
    ): Boolean {
        val waiting = Vm.run(pack, World.start(title, pack)).world
        return assertNotNull(Vm.apply(pack, waiting, input).getOrNull()).world.result != null
    }

    private fun answered(
        pack: EpisodePack,
        input: Input,
    ): Target? {
        val waiting = Vm.run(pack, World.start(title, pack)).world
        return assertNotNull(Vm.apply(pack, waiting, input).getOrNull())
            .world.pending
            .attempt(0)
            .answer
    }

    private fun clock(minute: Int) = StoryClock(minute)

    /** The player marked 11:10 to 11:20. Only the second range holds it, and the journal says so by its number. */
    @Test
    fun aNumberedAnswerKeepsItsNumberWhenRangesOverlap() {
        val pack = pack(listOf(Target.Time(clock(600), clock(660)), Target.Time(clock(630), clock(690))), "x")
        assertEquals(
            Target.Pick(1, option = 0),
            answered(pack, Input.Submit(0, Target.Time(clock(670), clock(680)))),
            "live",
        )
        assertEquals(Target.Pick(1, option = 0), answered(pack, Input.Submit(0, Target.Pick(1))), "read back")
    }

    @Test
    fun aNumberedOpenListKeepsItsNumber() {
        val open = Target.Sequence(listOf(said("lamp"), said("door")), openTail = true)
        val pack = pack(listOf(open, said("wall")), "the lamp", "the door", "the wall")
        val given = Target.Sequence(listOf(said("the lamp"), said("the door"), said("the wall")), openTail = false)
        assertEquals(Target.Pick(0, option = 0), answered(pack, Input.Submit(0, given)), "live")
        assertEquals(Target.Pick(0, option = 0), answered(pack, Input.Submit(0, Target.Pick(0))), "read back")
    }

    @Test
    fun aFinishedEpisodeWithAnOpenListIsReadBackTwice() {
        val open = Target.Sequence(listOf(said("lamp"), said("door")), openTail = true)
        val pack = pack(listOf(open, said("wall")), "the lamp", "the door", "the wall")
        val given = Target.Sequence(listOf(said("the lamp"), said("the door"), said("the wall")), openTail = false)
        val input = Input.Submit(0, given)
        val world = Vm.run(pack, World.start(title, pack)).world
        val step = assertNotNull(Vm.apply(pack, world, input).getOrNull())
        val first = Journal().append(input, world, step)
        val result = assertNotNull(step.world.result)
        val codes = ReplayCodes(title, pack, result).record(CurrentEpisode(world.episode, "", "", journal = first))
        val again = ReplayCodes(title, pack, result.copy(replay = codes)).journal()
        assertEquals(first, again, "first reading")
        val second = ReplayCodes(title, pack, result).record(CurrentEpisode(world.episode, "", "", journal = again))
        assertEquals(codes, second, "the second record of the same episode")
    }

    /** The papers he composed are part of the world, so a replay that loses one is not the same world. */
    @Test
    fun twoPapersAreTwoWorlds() {
        val pack = pack(listOf(ClauseTarget(listOf("saw"), ClauseTerms(listOf(listOf("saw"))))), "x")
        val waiting = Vm.run(pack, World.start(title, pack)).world

        fun after(vararg clauses: String): String {
            val step = Vm.apply(pack, waiting, Input.Submit(0, ClauseTarget(clauses.toList())))
            return WorldHash.of(assertNotNull(step.getOrNull()).world)
        }
        assertNotEquals(after("saw"), after("saw", "rain"))
        assertEquals(after("saw"), after("saw"))
    }

    @Test
    fun aSpanThatRunsBackwardsIsNoSpan() {
        assertFailsWith<IllegalArgumentException> {
            SpanTarget(StoryInstant(Long.MAX_VALUE), StoryInstant(Long.MIN_VALUE))
        }
    }

    /** The player marked the second bubble, word for word. The right one is the first. */
    @Test
    fun aBubbleInASetIsNotTakenFromAnother() {
        val pack = pack(listOf(SetOf(setOf(said("was off"), said("door")))), "the lamp was off", "the lamp", "the door")
        assertFalse(accepts(pack, Input.Submit(0, SetOf(setOf(said("the lamp"), said("the door"))))))
    }

    @Test
    fun asManyRowsAsPossibleAreServedAndNoChoiceTwice() {
        var random = Rng(SEED)

        fun number(bound: Int): Int = random.nextInt(bound).let { (value, next) -> value.also { random = next } }

        fun most(
            rows: List<List<Int>>,
            used: Set<Int> = emptySet(),
        ): Int {
            val row = rows.firstOrNull() ?: return 0
            val rest = rows.drop(1)
            return maxOf(most(rest, used), row.filter { it !in used }.maxOfOrNull { most(rest, used + it).inc() } ?: 0)
        }
        repeat(20_000) {
            val rows = List(number(6)) { (0..5).filter { number(3) == 0 }.sortedBy { number(6) } }
            val found = pairUp(rows)
            assertEquals(most(rows), found.size, "$rows")
            assertEquals(found.size, found.values.toSet().size, "$rows $found")
            assertTrue(found.all { (row, choice) -> choice in rows[row] }, "$rows $found")
        }
    }

    private companion object {
        const val SEED = 7L
    }
}
