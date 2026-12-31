package studio.sim

import kotlinx.collections.immutable.toPersistentSet
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.Rng
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.PhoneProfile
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.nearestKey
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
    /** What he had in his hands when the evening before ended. */
    private val before: Vm.Hand? = null,
) {
    private val pack = episode.pack
    private val refs = episode.sources.refs
    private val forced = mutableMapOf<FlagId, Boolean>()
    private val moves = mutableListOf<Move<Input>>()
    private val lost = mutableSetOf<Input>()

    /** The road before the last flag, and how much of it that flag has left. */
    private var whole = emptyList<Move<Input>>()
    private var cut = emptyList<Move<Input>>()
    private val stands = mutableListOf(opening())
    private val steps: List<Step> get() = stands.map { it.step }
    private val words = DeskWords(title, episode, script)
    private val now: World get() = stands.last().step.world
    private val choices: List<Move<Input>> get() = stands.last().choices()

    internal val header get() = pack.header
    public val phone: PhoneProfile get() = title.manifest.phone
    public val talk: DeskTalk get() = words.talk(steps)

    /** Every place where something stands by now, as the player would find it there, the open one first. */
    public val talks: List<DeskTalk> get() = words.talks(steps)

    /** The questions that are answered by touching something, and those of them that are open now. */
    public val questions: List<DeskQuestion> = episode.pointed()
    public val asked: List<DeskQuestion> get() {
        val pending = now.pending
        return questions.filter { it.number == pending.interaction || it.number in pending.optional }
    }

    /** The answers that fit here and that he cannot give yet: he does not have what they point at. */
    public val shut: List<SourceRef> get() = stands.last().shut().mapNotNull(::line)

    /** Moves that the robot found on its way to a line and the engine refused. Each one is a fault to report. */
    public val refused: Set<Input> get() = lost.toSet()

    /** Every flag that this episode reads or sets, or that an earlier one left. */
    public val flags: List<FlagId> =
        (
            pack.ops.filterIsInstance<Op.JumpUnless>().flatMap { it.expr.flags } +
                pack.interactions.flatMap { it.options }.flatMap { it.flags } + carry.flags
        ).distinct().sortedBy { it.value }

    public val frame: DeskFrame get() {
        val step = stands.last().step
        val road = stands.indices.map(::brought)
        val lines = DeskLines(refs[step.world.cursor.pc], road.last(), road.flatten().toSet())
        return DeskFrame(
            step,
            lines,
            choices.map { DeskMove(it.input, label(it)) },
            moves.map { it.input },
            forced.toMap(),
        )
    }

    /** The name of a paper as the phone shows it. */
    public fun title(pin: PinId): String = pack.pins.find { it.id == pin }?.title ?: pin.value

    /** Takes the last move back. At the opening there is nothing to take back. */
    public fun back(): Unit = rewind(moves.size.dec())

    public fun play(move: Int) {
        check(accept(choices[move])) { "The engine refused move $move" }
    }

    /**
     * Goes to a line by the shortest road: back, when this run has played it already, else on from here, else from
     * the opening. A line that never plays, such as a note, stands for the next one. Without a road the run stays here.
     */
    public fun to(ref: SourceRef): DeskRoad {
        val goal = goal(ref) ?: return DeskRoad.NONE
        val played = stands.indices.firstOrNull { goal.met(stands[it].step, moves.getOrNull(it.dec())?.key) }
        if (played != null) {
            rewind(played)
            return DeskRoad.THERE
        }
        val search = search(goal)
        val near = search.from(stands.last().step, stands.last().hand)
        val found =
            if (near.road != null || moves.isEmpty()) near else search.from(stands.first().step, stands.first().hand)
        lost += near.refused + found.refused
        val road = found.road ?: return found.end
        if (found !== near) rewind(OPENING)
        check(road.all(::accept)) { "A road that was found does not play" }
        return DeskRoad.THERE
    }

    /**
     * Where the way to [ref] is shut, when only that keeps him from it: the first answer that points at something he does not
     * have by then. Null when no road leads there whatever he has.
     */
    public fun lacking(ref: SourceRef): SourceRef? {
        var stand = stands.first()
        val road = goal(ref)?.let { search(it).from(stand.step).road }.orEmpty()
        for (move in road) {
            if (move.key in stand.shut()) return move.key?.let(::line)
            stand = stand.next(Vm.apply(pack, stand.step.world, move.input).getOrNull() ?: return null)
        }
        return null
    }

    /**
     * Starts the episode as if an earlier one had left the flag so, and plays the same moves as far as they still go.
     * Only one of [flags] can be forced: any other name is a slip that would change nothing. False when a move no longer
     * fits: the run stands where the road ends. From there the next flag tries the whole road again.
     */
    public fun force(
        flag: FlagId,
        on: Boolean,
    ): Boolean {
        require(flag in flags) {
            val nearest = nearestKey(flag.value, flags.map { it.value })?.let { ". The nearest is $it" }
            "No flag ${flag.value} plays a part in this episode${nearest.orEmpty()}"
        }
        if (on == flag in carry.flags) forced.remove(flag) else forced[flag] = on
        val again = whole.takeIf { moves == cut } ?: moves.toList()
        moves.clear()
        stands.clear()
        stands.add(opening())
        whole = again
        cut = again.takeWhile { it.key !in stands.last().shut() && accept(it) }
        return cut == whole
    }

    /**
     * Plays what [before] played, the same episode before the writer changed it, as far as that still goes. The answer to a
     * question may be a touch on something else by now. Where the moves break off, the shortest road leads on to the same line.
     */
    internal fun follow(before: DeskRun) {
        forced.putAll(before.forced.filterKeys(flags::contains))
        rewind(OPENING)
        stands[OPENING] = opening()
        for (old in before.moves) {
            val same = choices.filter { it.key == old.key }
            val move = same.find { it.input == old.input } ?: same.firstOrNull { old.key != null }
            if (move == null || !accept(move)) break
        }
        val line = before.frame.lines.now
        if (frame.lines.now != line) to(line)
    }

    /** The lines that move brought: the answer itself, then what came of it. */
    private fun brought(step: Int): List<SourceRef> {
        val answer = moves.getOrNull(step.dec())?.key?.let(::line)
        return (listOfNotNull(answer) + stands[step].step.visited.map(refs::get)).distinct()
    }

    private fun opening(): Stand {
        val flags = carry.flags - forced.keys + forced.filterValues { it }.keys
        val start = World.start(title, pack, carry.copy(flags = flags.toPersistentSet()))
        val step = Vm.run(pack, start)
        return Stand(step, Vm.hand(title, pack, start, before).after(step))
    }

    private fun Stand.choices(hand: Vm.Hand? = this.hand) =
        VmMoves.valid(pack, step, Rng(SAMPLE), title.manifest.vocab, hand = hand)

    private fun Stand.shut(): Set<OptionKey> =
        choices(hand = null).mapNotNull { it.key }.toSet() - choices().mapNotNull { it.key }.toSet()

    private fun search(goal: RoadGoal) =
        RoadSearch(
            pack,
            title.manifest.vocab,
            goal,
            files =
                title.files
                    ?.files
                    .orEmpty(),
        )

    private fun accept(move: Move<Input>): Boolean {
        val next = Vm.apply(pack, now, move.input).getOrNull()?.takeIf { it.world !== now } ?: return false
        moves.add(move)
        return stands.add(stands.last().next(next))
    }

    private fun rewind(length: Int) {
        while (moves.size > length.coerceAtLeast(OPENING)) {
            moves.removeLast()
            stands.removeLast()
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

    private fun label(move: Move<Input>): String =
        move.key?.let { pack.interactions[it.interaction].options[it.option].label } ?: label(move.input)

    /** What a player can do besides the answers of the script. */
    private fun label(input: Input): String =
        when (input) {
            is Input.Send -> waiting() ?: "$input"
            is Input.PinIt -> title(input.pin)
            is Input.Present -> title(input.pin)
            is Input.Fill -> input.values.joinToString(BETWEEN) { pack.pages[input.page].bank[it] }
            is Input.Submit -> ELSE
            is Input.Dismiss -> LATER
            else -> "$input"
        }

    private fun waiting(): String? = ((pack.ops[now.cursor.pc] as? Op.Say)?.body as? Body.Text)?.text

    private companion object {
        const val OPENING = 0
        const val SAMPLE = 1L
        const val BETWEEN = " · "
        const val ELSE = "Something else"
        const val LATER = "Not now"
    }
}
