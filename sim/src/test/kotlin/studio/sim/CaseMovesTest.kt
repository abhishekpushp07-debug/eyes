package studio.sim

import studio.engine.query.Cases
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.Rng
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The robot at the table of the small title: a case on two grounds, one on three, and a sealed one with two sentences. */
internal class CaseMovesTest {
    private val seasons = CaseSeasons()
    private val packs = seasons.title.episodes

    @Test
    fun fromOneBoardHeLaysOneOfEachKind() {
        val board = board(THIRD_DAY)
        val moves = CaseMoves.moves(packs[THIRD_DAY], board, null)
        assertJudgedLikeTheEngine(packs[THIRD_DAY], board)
        assertEquals(setOf(null, HOLDS, NO_KEY, NO_HOUR, NO_ONE), moves.map { it.key?.option }.toSet())
        assertEquals(listOf(HOLDS), moves.filter { it.right == true }.mapNotNull { it.key?.option }.distinct())
        val holding = moves.filter { it.right == true }.map { it.papers() }
        val single = holding.filter { it.size == TWO }.toSet()
        assertEquals(setOf(pins("P07", "P08"), pins("P07", "P09")), single, "$holding")
        val refused = moves.filter { it.key == null }.map { it.papers() }
        assertTrue(
            refused.any { table ->
                holding.any { (table - it).size == ONE && table.containsAll(it) }
            },
            "a stranger",
        )
        assertTrue(refused.any { it.size == Cases.MOST }, "as many as fit")
    }

    /** He may say it again, but not in the same way: that he hears from the screen. */
    @Test
    fun whatWasRefusedOnceIsNotLaidAgain() {
        val pack = packs[THIRD_DAY]
        val case = pack.interactions.indexOfFirst { it.tool == Cases.KIND }
        val again = pack.asking(case, Resolution.RETRY)
        val board = board(THIRD_DAY)
        val short = CaseMoves.moves(again, board, null).first { it.key?.option == NO_HOUR }
        val next = assertNotNull(Vm.apply(again, board.world, short.input).getOrNull())
        assertEquals(Block.NeedsChoice(case), next.block)
        val left = CaseMoves.moves(again, next, null).mapNotNull { it.key?.option }
        assertEquals(setOf(HOLDS, NO_KEY, NO_ONE), left.toSet())
        assertJudgedLikeTheEngine(again, next)
    }

    /** One that he may leave lying waits beside the story. He argues that one too. */
    @Test
    fun aCaseThatMayWaitIsArguedToo() {
        val pack = packs[THIRD_DAY]
        val case = pack.interactions.indexOfFirst { it.tool == Cases.KIND }
        val aside = pack.asking(case, Resolution.OPTIONAL)
        val board = board(THIRD_DAY, aside) { case in it.world.pending.optional }
        val moves = CaseMoves.moves(aside, board, null).filter { (it.input as Input.Submit).interaction == case }
        assertEquals(setOf(null, HOLDS, NO_KEY, NO_HOUR, NO_ONE), moves.map { it.key?.option }.toSet())
        assertJudgedLikeTheEngine(aside, board)
    }

    @Test
    fun twoThousandSeasonsEndAndEveryAnswerOfEveryCaseIsHeard() {
        val heard = mutableSetOf<Triple<Int, Int, Int>>()
        val watch = { episode: Int, step: Step -> assertJudgedLikeTheEngine(packs[episode.dec()], step) }
        val report =
            seasons.play(SEASONS, watch) { episode, trace ->
                for (record in trace.world.result
                    ?.attempts
                    .orEmpty()) {
                    record.settled?.let { heard += Triple(episode, record.index, it) }
                }
            }
        assertEquals(emptyList(), report.failures.map { Triple(it.seed, it.episode, it.stop) })
        assertEquals(
            List(packs.size) { mapOf(Stop.ENDED to SEASONS) },
            report.stops.map { all ->
                all.filterValues {
                    it >
                        NONE
                }
            },
        )
        val all =
            packs.flatMapIndexed { day, pack ->
                pack.interactions.flatMapIndexed { index, question ->
                    question.options.indices.map { Triple(day.inc(), index, it) }
                }
            }
        assertEquals(emptyList(), all - heard)
    }

    /** The other moves of the robot know nothing of papers, and a place in the list of answers is no paper. */
    @Test
    fun aRobotWithoutPapersIsStuckAtTheFirstCase() {
        val report = CaseSeasons(sources = emptyList()).play(FEW) { _, _ -> }
        assertEquals(setOf(ONE to Stop.SOFT_LOCK), report.failures.map { it.episode to it.stop }.toSet())
        assertEquals(FEW, report.failures.size)
    }

    @Test
    fun nobodyWritesInAGroupThatHeIsNoLongerIn() {
        val gone = mutableSetOf<Pair<ThreadId, ContactId>>()
        val roads = mutableSetOf<Set<Pair<ThreadId, ContactId>>>()
        val wrong = mutableSetOf<String>()
        seasons.play(FEW) { episode, trace ->
            if (episode == ONE) gone.clear()
            for ((thread, log) in trace.world.threads) {
                for (row in log.items) {
                    row.left()?.let { gone += thread to it }
                    if (row is Item.Bubble && thread to row.from in gone) wrong += "${row.from} writes on day $episode"
                }
            }
            roads += gone.toSet()
        }
        assertEquals(emptySet(), wrong)
        assertEquals(TWO, roads.count { it.isNotEmpty() })
    }

    private fun Item.left(): ContactId? {
        val event = (this as? Item.Pill)?.event ?: return null
        val who = event.fields["target"] ?: event.fields["who"]
        val name = who?.takeIf { event.kind in setOf("group.removed", "group.left") } ?: return null
        // The script names him, and a message carries his id.
        return checkNotNull(
            seasons.title.title.cast
                .resolve(name),
        ) { "Nobody is called $name" }.id
    }

    private fun assertJudgedLikeTheEngine(
        pack: EpisodePack,
        board: Step,
    ) {
        for (move in CaseMoves.moves(pack, board, null)) {
            val case = (move.input as Input.Submit).interaction
            val after = assertNotNull(Vm.apply(pack, board.world, move.input).getOrNull(), "${move.input}")
            val before = board.world.pending.attempt(case)
            val now = after.world.pending.attempt(case)
            assertEquals(move.key?.option, (now.tried - before.tried).singleOrNull(), "${move.input}")
            assertEquals(before.misses + (if (move.key == null) ONE else NONE), now.misses, "${move.input}")
        }
    }

    private fun EpisodePack.asking(
        case: Int,
        resolve: Resolution,
    ): EpisodePack {
        val asked = interactions[case]
        val other = InteractionDef(asked.present, asked.tool, resolve, asked.prompt, asked.anchor, asked.options)
        val all = interactions.map { if (it == asked) other else it }
        return EpisodePack(header, ops, all, pages, pins, direction = direction)
    }

    /** The first moment of a day at which [waits] is true, on the road of a player who is always right. */
    private fun board(
        day: Int,
        last: EpisodePack = packs[day],
        waits: (Step) -> Boolean = { step ->
            (step.block as? Block.NeedsChoice)?.let { last.interactions[it.interaction].tool } == Cases.KIND
        },
    ): Step {
        var carry = Carry()
        var found: Step? = null
        for (pack in packs.take(day) + last) {
            val run = VmRun(pack) { step -> if (pack === last && waits(step)) found = found ?: step }
            val start = World.start(seasons.title.title, pack, carry)
            carry = assertNotNull(run.play(start, FirstRight(), Rng(ONE.toLong())).world.result).carry
        }
        return assertNotNull(found)
    }

    private fun Move<Input>.papers(): Set<Target> = ((input as Input.Submit).target as SetOf).items

    private fun pins(vararg ids: String): Set<Target> = ids.map { Target.Pin(PinId(it)) }.toSet()

    private companion object {
        const val THIRD_DAY = 2 // Counted from the first
        const val HOLDS = 0
        const val NO_KEY = 1
        const val NO_HOUR = 2
        const val NO_ONE = 3
        const val SEASONS = 2_000
        const val FEW = 200
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
    }
}
