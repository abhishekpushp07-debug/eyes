package studio.sim

import kotlinx.coroutines.CoroutineDispatcher
import org.junit.ClassRule
import org.junit.rules.TemporaryFolder
import studio.engine.director.Pace
import studio.engine.query.argumentMessage
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.sitting.SittingReader
import studio.engine.sitting.tender
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.vm.declared
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.Rng
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.pack.TitlePack
import studio.script.model.story.Sitting
import studio.script.model.story.Sittings
import studio.script.model.story.question
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * At every place where the story waits the robot can lay down what a hand can lay down in the real room, no paper more and none
 * less. A robot that can do more says yes to a story nobody can play, one that can do less hides a dead end.
 */
internal class RobotInTheRoomTest {
    /** A paper against a sentence, as an answer to one question. */
    private data class Laid(
        val ask: Int,
        val claim: ClaimId,
        val things: Set<Target>,
    )

    /** What can be done at one moment: the papers that are an answer there, and the questions that can be answered in words. */
    private data class Moment(
        val papers: Set<Laid>,
        val words: Set<Int>,
    )

    /** A small hearing with every way in which a table can lie open and take nothing. */
    @Test
    fun whatNobodyCanLayTheRobotDoesNotLay() {
        val pack = tables.episodes.single().whereFinnSpeaks()
        val seen = buildList { roads(tables, pack).all(::add) }.flatMap { compare(tables.title, pack, it) }
        val laid = seen.flatMap { it.papers }.map { it.ask }.toSet()
        assertEquals(setOf(pack.exhibits().first()), laid, "Only the first table ever takes a paper")
    }

    /** The first sentence stands on one road only, and the search must not stop at the other. The other two tables have none. */
    @Test
    fun theDeskSaysNoWhereNobodyCanLayThePaper() {
        val pack = tables.episodes.single().whereFinnSpeaks()
        val start = Vm.run(pack, World.start(tables.title, pack))
        val roads =
            pack.exhibits().map { ask ->
                val place = setOf(pack.ops.indexOf(Op.Ask(ask)))
                RoadSearch(pack, null, RoadGoal(place, OptionKey(ask, FIRST))).from(start).end
            }
        assertEquals(listOf(DeskRoad.THERE, DeskRoad.NONE, DeskRoad.NONE), roads)
    }

    @Test
    fun thePracticeTitleIsPlayedByHand() {
        for (pack in practice.episodes) {
            val seen = roads(practice, pack).few().flatMap { compare(practice.title, pack, it) }
            val tables =
                pack
                    .sitting()
                    .moves
                    .filter { it.kind in PAPERS }
                    .map(pack::question)
            assertEquals(tables.toSet(), seen.flatMap { it.papers }.map { it.ask }.toSet<Int?>(), pack.header.name)
        }
    }

    private fun roads(
        inputs: CompiledInputs,
        pack: EpisodePack,
    ) = HearingRoads(inputs.title, pack, pack.sitting())

    private fun compare(
        title: TitlePack,
        pack: EpisodePack,
        road: Road,
    ): List<Moment> {
        val robot = robot(title, pack, road)
        val hand = hand(title, pack, road)
        for ((index, moments) in robot.zip(hand).withIndex()) {
            val (his, real) = moments
            val before = road.inputs.take(index)
            assertEquals(real.papers, his.papers, "${pack.header.name} after $before")
            assertTrue(real.words.containsAll(his.words), "${pack.header.name}: words for ${his.words} after $before")
        }
        assertEquals(road.inputs.size, robot.zip(hand).size)
        return hand
    }

    /** What the robot thinks he can do before each answer of the road. */
    private fun robot(
        title: TitlePack,
        pack: EpisodePack,
        road: Road,
    ): List<Moment> {
        val start = World.start(title, pack)
        var step = Vm.run(pack, start)
        var hand = Vm.hand(title, pack, start).after(step)
        val asked = pack.sitting().moves.map(pack::question)
        return road.inputs.map { input ->
            val offers =
                VmMoves
                    .valid(
                        pack,
                        step,
                        Rng(SEED),
                        title.manifest.vocab,
                        hand = hand,
                    ).filter { it.key != null }
            step = assertNotNull(Vm.apply(pack, step.world, input).getOrNull())
            hand = hand.after(step)
            val papers = offers.mapNotNull { pack.laid(it.input) }
            val words = offers.filter { it.kind != MoveKind.DISMISS && pack.laid(it.input) == null }
            Moment(papers.toSet(), words.mapNotNull { it.key?.interaction }.filter { it in asked }.toSet())
        }
    }

    private fun EpisodePack.laid(input: Input): Laid? {
        val submit = input as? Input.Submit ?: return null
        val number = submit.target as? Target.Pick
        val thing = if (number == null) submit.target else interactions[submit.interaction].declared(number)
        val against = thing as? Target.Against ?: return null
        val things = (against.target as? SetOf)?.items ?: setOf(against.target)
        return Laid(submit.interaction, against.claim, things)
    }

    /** What the room takes from him before each answer of the road, on the real session. */
    private fun hand(
        title: TitlePack,
        pack: EpisodePack,
        road: Road,
    ): List<Moment> {
        val moments = mutableListOf<Moment>()
        VirtualDirector<TitleSession, SessionState>(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time ->
            val session = time.director
            val reader = SittingReader(session)
            session.intent(Intent.SetPace(Pace.FAST))
            LiveSession(session, title, pack, time::advance) { moments += session.takes(reader, pack) }
                .run(road.policy(), Rng(SEED), known = true)
        }
        return moments.take(road.inputs.size)
    }

    private fun TitleSession.takes(
        reader: SittingReader,
        pack: EpisodePack,
    ): Moment {
        val frame = state.value
        val words = setOfNotNull(frame.interaction?.index)
        val view = reader.view(frame)
        val move = view?.move ?: return Moment(emptySet(), words)
        val papers = mutableSetOf<Laid>()
        for (things in pack.rows(move.ask, move.voices)) {
            val items = things.map { whole(frame, it) }
            for (line in listOf(null) + view.record.lines.indices) {
                reader.tender(frame, items, line) { sent ->
                    papers += Laid(sent.interaction, (sent.target as Target.Against).claim, things)
                }
            }
        }
        return Moment(papers, words)
    }

    /** He fetches the whole message, and not the words the writer named. */
    private fun TitleSession.whole(
        frame: SessionState,
        thing: Target,
    ): Target {
        val message = thing as? Target.Message ?: return thing
        val rows = frame.view.items(OpContext.InThread(message.thread)).map { it.seq }
        val lines = rows.mapNotNull { argumentMessage(frame, message.thread, it) }
        return lines.firstOrNull { message.fragment in it.fragment } ?: thing
    }

    /** Every single paper or every pair, of all there is in the episode. */
    private fun EpisodePack.rows(
        ask: Int,
        size: Int,
    ): List<Set<Target>> {
        val named =
            interactions[ask].options.flatMap { it.targets }.filterIsInstance<Target.Against>().flatMap { against ->
                against.target.parts().ifEmpty { listOf(against.target) }
            }
        val things = (pins.map { Target.Pin(it.id) } + named).distinct()
        val rows = things.fold(listOf(emptySet<Target>())) { all, thing -> all + all.map { it + thing } }
        return rows.filter { it.size == size }
    }

    /** From the second table until they meet again. The desk refuses such a room, and the robot has to know it by itself. */
    private fun EpisodePack.whereFinnSpeaks(): EpisodePack {
        val written = assertNotNull(Sittings.TABLE.of(this))
        val room =
            written.mapValues { (_, one) ->
                val table = one.moves.filter { it.kind == Sitting.MoveKind.EXHIBIT }[SECOND]
                val (before, after) = one.floors.partition { it.from.pc < table.at.pc }
                one.copy(floors = before + Sitting.Floor(table.at, ContactId("finn")) + after)
            }
        val told = direction + (Sittings.TABLE.name to Sittings.TABLE.encode(room))
        return EpisodePack(header, ops, interactions, pages, pins, places, assets, told, infoPages, tables)
    }

    private fun EpisodePack.exhibits(): List<Int> =
        sitting().moves.filter { it.kind == Sitting.MoveKind.EXHIBIT }.mapNotNull(::question)

    private fun EpisodePack.sitting(): Sitting =
        Sittings.TABLE
            .of(this)
            .orEmpty()
            .values
            .single()

    private companion object {
        const val SEED = 0L
        const val FIRST = 0
        const val SECOND = 1
        val PAPERS = setOf(Sitting.MoveKind.EXHIBIT, Sitting.MoveKind.CHAIN)

        @ClassRule
        @JvmField
        val written = WrittenTitle()
        val tables by lazy { written.compile(TABLES_STORY, TABLES_CAST, TABLES_BINDING, TABLES_ROOMS) }

        @ClassRule
        @JvmField
        val temp = TemporaryFolder()
        val practice by lazy { temp.compilePractice() }
    }
}
