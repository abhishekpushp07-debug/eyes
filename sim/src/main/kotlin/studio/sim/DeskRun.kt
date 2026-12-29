package studio.sim

import kotlinx.collections.immutable.toPersistentSet
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.FlagId
import studio.kernel.Rng
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.PhoneProfile
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.pack.TitlePack

/** One thing the player can do now, in the words of the script. */
public class DeskMove internal constructor(
    public val input: Input,
    public val label: String,
)

/** [now] is the line that waits for the player. [played] are the lines the last move brought, [road] all lines so far. */
public class DeskLines internal constructor(
    public val now: SourceRef,
    public val played: List<SourceRef>,
    public val road: Set<SourceRef>,
)

/** [forced] names every flag that was changed by hand. While it is not empty this is not a road of the season. */
public class DeskFrame internal constructor(
    public val step: Step,
    public val lines: DeskLines,
    public val moves: List<DeskMove>,
    public val journal: List<Input>,
    public val forced: Map<FlagId, Boolean>,
)

/**
 * An episode played at the desk. The run is its journal: each state is the engine's own answer to the moves so far.
 * [script] holds the lines of the episode's file as the writer typed them.
 */
public class DeskRun internal constructor(
    private val title: TitlePack,
    private val episode: LoweredEpisode,
    private val carry: Carry,
    public val script: List<String>,
) {
    private val pack = episode.pack
    private val refs = episode.sources.refs
    private val forced = mutableMapOf<FlagId, Boolean>()
    private val moves = mutableListOf<Move<Input>>()
    private val steps = mutableListOf(opening())
    private val words = DeskWords(title, episode, script)
    private val choices: List<Move<Input>> get() =
        VmMoves.valid(pack, steps.last(), Rng(SAMPLE), title.manifest.vocab)

    public val phone: PhoneProfile get() = title.manifest.phone
    public val talk: DeskTalk get() = words.talk(steps)

    /** Every flag that this episode reads or sets, or that an earlier one left. */
    public val flags: List<FlagId> =
        (
            pack.ops.filterIsInstance<Op.JumpUnless>().flatMap { it.expr.flags } +
                pack.interactions.flatMap { it.options }.flatMap { it.flags } + carry.flags
        ).distinct().sortedBy { it.value }

    public val frame: DeskFrame get() {
        val step = steps.last()
        val road = steps.indices.map(::brought)
        val lines = DeskLines(refs[step.world.cursor.pc], road.last(), road.flatten().toSet())
        return DeskFrame(
            step,
            lines,
            choices.map { DeskMove(it.input, label(it)) },
            moves.map { it.input },
            forced.toMap(),
        )
    }

    /** Takes the last move back. At the opening there is nothing to take back. */
    public fun back(): Unit = rewind(moves.size.dec())

    public fun play(move: Int) {
        check(accept(choices[move])) { "The engine refused move $move" }
    }

    /**
     * Goes to a line by the shortest road: back, when this run has played it already, else on from here, else from
     * the opening. A line that never plays, such as a note, stands for the next one. False when no road leads there.
     */
    public fun to(ref: SourceRef): Boolean {
        val goal = goal(ref) ?: return false
        val played = steps.indices.firstOrNull { goal.met(steps[it], moves.getOrNull(it.dec())?.key) }
        if (played != null) {
            rewind(played)
            return true
        }
        val search = RoadSearch(pack, title.manifest.vocab, goal)
        val road =
            search.from(steps.last()) ?: search.from(steps.first())?.also { rewind(OPENING) } ?: return false
        check(road.all(::accept)) { "A road that was found does not play" }
        return true
    }

    /** Starts the episode as if an earlier one had left the flag so, and plays the same moves as far as they still go. */
    public fun force(
        flag: FlagId,
        on: Boolean,
    ) {
        if (on == flag in carry.flags) forced.remove(flag) else forced[flag] = on
        val again = moves.toList()
        moves.clear()
        steps.clear()
        steps.add(opening())
        for (move in again) if (!accept(move)) break
    }

    /** The lines that move brought: the answer itself, then what came of it. */
    private fun brought(step: Int): List<SourceRef> {
        val answer = moves.getOrNull(step.dec())?.key?.let(::line)
        return (listOfNotNull(answer) + steps[step].visited.map(refs::get)).distinct()
    }

    private fun opening(): Step {
        val flags = carry.flags - forced.keys + forced.filterValues { it }.keys
        return Vm.run(pack, World.start(title, pack, carry.copy(flags = flags.toPersistentSet())))
    }

    private fun accept(move: Move<Input>): Boolean {
        val world = steps.last().world
        val next = Vm.apply(pack, world, move.input).getOrNull()?.takeIf { it.world !== world } ?: return false
        moves.add(move)
        return steps.add(next)
    }

    private fun rewind(length: Int) {
        while (moves.size > length.coerceAtLeast(OPENING)) {
            moves.removeLast()
            steps.removeLast()
        }
    }

    private fun goal(ref: SourceRef): RoadGoal? {
        val answers =
            episode.sources.options.withIndex().flatMap { (question, lines) ->
                lines.indices.filter { lines[it].at(ref) }.map { OptionKey(question, it) }
            }
        answers.firstOrNull()?.let { answer ->
            return RoadGoal(setOf(pack.ops.indexOf(Op.Ask(answer.interaction))), answer)
        }
        val line = refs.filter { it.file == ref.file && it.line >= ref.line }.minOfOrNull { it.line } ?: return null
        return RoadGoal(refs.indices.filterTo(mutableSetOf()) { refs[it].at(ref.copy(line = line)) })
    }

    private fun SourceRef.at(other: SourceRef) = file == other.file && line == other.line

    private fun line(answer: OptionKey): SourceRef? =
        episode.sources.options
            .getOrNull(answer.interaction)
            ?.getOrNull(answer.option)

    private fun label(move: Move<Input>): String {
        val waiting =
            pack.ops[
                steps
                    .last()
                    .world.cursor.pc,
            ] as? Op.Say
        val input = move.input
        val answer = move.key?.let { pack.interactions[it.interaction].options[it.option].label }
        return when {
            answer != null -> answer
            input is Input.Send -> (waiting?.body as? Body.Text)?.text ?: input.toString()
            input is Input.PinIt -> pack.pins.first { it.id == input.pin }.title
            else -> input.toString()
        }
    }

    private companion object {
        const val OPENING = 0
        const val SAMPLE = 1L
    }
}
