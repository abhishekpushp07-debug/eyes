package studio.sim

import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.Fold
import studio.kernel.PinId
import studio.kernel.Rng
import studio.kernel.SourceRef
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** Written by the one who tried to break the desk: each rule here could be taken out and every other test stayed green. */
internal class DeskRunBreakTest {
    private val studio = SimStudio(Fixtures.repoRoot())
    private val title = LocalSimulation.mini.title
    private val base = LocalSimulation.mini.episodes.first()
    private val enter = base.ops.first { it is Op.Enter && it.context is OpContext.InThread } as Op.Enter
    private val thread = (enter.context as OpContext.InThread).id
    private val people = title.cast.contacts.groupBy({ it.kind == ContactKind.ME }, { it.id })

    @Test
    fun aFlagThatCutsTheRoadSaysSoAndTheNextOneTriesItWhole() {
        val desk = assertNotNull(studio.desk("big", FIRST).getOrNull()).run
        val flag = FlagId("Q01B")
        assertEquals(
            DeskRoad.THERE,
            desk.to(
                desk.frame.lines.now
                    .copy(line = LATE),
            ),
        )
        val before = desk.frame
        assertEquals(false, desk.force(flag, true))
        val cut = desk.frame.journal
        assertEquals(before.journal.take(cut.size), cut)
        assertTrue(cut.size < before.journal.size)
        assertEquals(true, desk.force(flag, false))
        assertEquals(before.journal to before.lines.now, desk.frame.journal to desk.frame.lines.now)
        // Whoever plays on from the end of the short road has left the long one.
        desk.force(flag, true)
        desk.play(FIRST)
        val other = desk.frame.journal
        desk.force(flag, false)
        assertTrue(desk.frame.journal.size <= other.size, "${desk.frame.journal}")
    }

    @Test
    fun aRoadGoesOnFromWhereThePlayerStands() {
        val end =
            LocalPacks.mini
                .first()
                .sources.refs
                .last()
        val fresh = desk(FIRST).also { it.to(end) }.frame.journal
        val desk = desk(FIRST)
        repeat(FEW) {
            val last = desk.frame.moves.last()
            desk.play(desk.frame.moves.lastIndex)
            assertEquals(last.input, desk.frame.journal.last(), "The move that was chosen is the one that is played")
        }
        val stood = desk.frame.journal
        assertNotEquals(stood, fresh.take(FEW))
        assertEquals(DeskRoad.THERE, desk.to(end))
        assertEquals(stood, desk.frame.journal.take(FEW))
    }

    @Test
    fun aLineOfThisRunIsReachedByGoingBackToWhereItFirstStood() {
        for (episode in listOf(FIRST, SECOND)) {
            val desk = desk(episode)
            val stood = mutableMapOf<SourceRef, Int>()
            walk(desk, Rng(FIRST.toLong())) { frame ->
                (frame.lines.played + frame.lines.now).forEach { stood.putIfAbsent(it, frame.journal.size) }
            }
            val run = desk.frame.journal
            assertTrue(run.size > FEW)
            for ((line, moves) in stood) {
                val again = desk(episode).also { walk(it, Rng(FIRST.toLong())) }
                assertEquals(DeskRoad.THERE, again.to(line))
                assertEquals(run.take(moves), again.frame.journal, "Line ${line.line}")
            }
        }
    }

    @Test
    fun aForcedFlagKeepsTheMovesUpToTheFirstThatNoLongerGoes() {
        val flag = FlagId("KEPT")
        var shorter = NONE
        repeat(WALKS) { walk ->
            val desk = desk(SECOND)
            walk(desk, Rng(walk.toLong()))
            val before = desk.frame.journal
            desk.force(flag, flag !in desk.frame.step.world.flags)
            val after = desk.frame.journal
            assertEquals(before.take(after.size), after)
            if (after.size < before.size) shorter++
        }
        assertTrue(shorter > NONE)
    }

    /** The flag is forgotten once it is read. What it brought is still on the phone, or is not. */
    @Test
    fun aRoadRemembersWhatWasHeardAndWhatWasOffered() {
        val words = "The van is grey."
        val said =
            answer(
                Op.Say(people.getValue(false).first(), Body.Text(words)),
                Target.Message(thread, Fold.normalize(words)),
            )
        assertEquals(listOf(MoveKind.SEND, MoveKind.CHOOSE, MoveKind.TARGET), said.sorted())
        val offered = answer(Op.Grant(KEY, GrantMode.MANUAL), Target.Pin(KEY))
        assertEquals(listOf(MoveKind.SEND, MoveKind.CHOOSE, MoveKind.TARGET, MoveKind.CLAIM), offered.sorted())
    }

    /** Two answers, of which the second brings [thing]. Then a line to send, then a question that only [target] answers. */
    private fun answer(
        thing: Op,
        target: Target,
    ): List<MoveKind> {
        val flag = FlagId("F")
        val asks = listOf(OptionDef("No"), OptionDef("Yes", flags = listOf(flag)))
        // Both answers point at something. With one that points at nothing the engine opens the list for all of them.
        val shows =
            listOf(OptionDef("This", targets = listOf(target)), OptionDef("That", targets = listOf(Target.Text("no"))))
        val questions =
            listOf(
                InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Bring it?", null, asks),
                InteractionDef(Presentation.TOOL, "cross", Resolution.COMMIT, "Show", null, shows),
            )
        val guard = Op.JumpUnless(FlagExpr(listOf(FlagExpr.Term(flag, false))), AFTER)
        val send = Op.Say(people.getValue(true).first(), Body.Text("Look."))
        val ops = listOf(enter, Op.Ask(NONE), guard, thing, send, Op.Ask(FIRST), Op.Lock("End", true))
        val pack = EpisodePack(base.header, ops, questions, pins = listOf(PinDef(KEY, "Key", "A key")))
        val start = Vm.run(pack, World.start(title, pack))
        val goal = RoadGoal(setOf(ops.indexOf(Op.Ask(FIRST))), OptionKey(FIRST, NONE))
        return assertNotNull(RoadSearch(pack, null, goal).from(start).road).map { it.kind }
    }

    /** Plays to the end by chance. A question that can be missed again and again must not hold the test for ever. */
    private fun walk(
        desk: DeskRun,
        seed: Rng,
        seen: (DeskFrame) -> Unit = {},
    ) {
        var rng = seed
        repeat(LIMIT) {
            val frame = desk.frame
            seen(frame)
            if (frame.moves.isEmpty()) return
            val (move, next) = rng.nextInt(frame.moves.size)
            rng = next
            desk.play(move)
        }
        fail("The walk did not end after $LIMIT moves")
    }

    private fun desk(number: Int) = assertNotNull(studio.desk("mini", number).getOrNull()).run

    private companion object {
        const val LATE = 1237
        const val NONE = 0
        const val FIRST = 1
        const val SECOND = 2
        const val FEW = 3
        const val WALKS = 40
        const val LIMIT = 500
        const val AFTER = 4
        val KEY = PinId("K01")
    }
}
