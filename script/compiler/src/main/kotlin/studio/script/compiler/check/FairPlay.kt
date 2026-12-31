package studio.script.compiler.check

import studio.kernel.Fold
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.FileGate
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.bind.paper
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.player
import studio.script.compiler.resolve.Context
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.GrantMode
import studio.script.model.ir.Grounds
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts

/**
 * On every road that reaches a question, one right answer to it was on the phone before: its message, its paper, its
 * picture, its film or its file. The list of answers always opens, so in a draft it is a warning. A release waits for it,
 * unless `# MEANT: why` stands above the question. Words the player types or chooses, a time and a place inside an app are
 * answers of another kind. Those are judged only when an opening film gives them away.
 */
internal object FairPlay : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        val things = Things(input)
        val roads = RoadsWithout(input.episodes, input.source.player)
        val meant = input.tree.episodes.flatMapTo(mutableSetOf()) { it.meant() }
        return input.episodes.flatMapIndexed { index, episode ->
            val judged = OwnJudges.of(episode)
            episode.pack.ops.mapIndexedNotNull { pc, op ->
                val ref = episode.sources.refs[pc]
                val ask = (op as? Op.Ask)?.takeIf { it.interaction !in judged && ref !in meant }
                val ways = ask?.let { things.ways(Spot(index, pc), episode.pack.interactions[it.interaction]) }
                ways?.let { roads.find(Spot(index, pc), it) }?.let { problem(ref, it, ways.flatten()) }
            }
        }
    }

    private fun problem(
        ref: SourceRef,
        found: Unanswered,
        things: List<Thing>,
    ): Problem {
        if (found.tooMany != null) {
            val names = things.map { it.name }.distinct().joinToString(", ")
            val many = "Not checked: this question hangs on ${found.tooMany} flags, more than the studio can follow"
            val message = "$many. Does the player always have $names by then? $MEANT"
            return Problem(ProblemCode.STORY_ANSWER_UNCHECKED, Severity.WARNING, message, ref)
        }
        val on = found.roads.joinToString(" or ") { it.ifEmpty { "every road" } }
        val missing = things.map { "${it.name} comes ${it.comes}" }.distinct().joinToString(", and ")
        val message = "On $on this question can come before its answer: $missing. $MEANT"
        return Problem(ProblemCode.STORY_ANSWER_ABSENT, Severity.WARNING, message, ref)
    }
}

/** A release waits for a question that nobody can answer on some road, or whose roads nobody could count. */
internal fun List<Problem>.heldFor(known: KnownFindings): List<Problem> =
    map { if (it.code in SETTLED_BY_THE_WRITER) known.held(it) else it }

/** Every rule that says one of these hears `# MEANT: why` above the question. */
private val SETTLED_BY_THE_WRITER = setOf(ProblemCode.STORY_ANSWER_ABSENT, ProblemCode.STORY_ANSWER_UNCHECKED)

/** An instruction of an episode of the season, or one answer of the question that stands there. */
internal data class Spot(
    val episode: Int,
    val pc: Int,
    val option: Int? = null,
)

/** Something that can be pointed at, and every line and answer that puts it on the phone. */
internal class Thing(
    val name: String,
    val from: Set<Spot>,
    /** Said when it is not there yet. */
    val comes: String = "later or not at all",
)

/** Finds the lines that bring what an answer points at. */
private class Things(
    private val input: SeasonInput,
) {
    private val files by lazy {
        input.source
            .fileDeclarations()
            .getOrNull()
            ?.byId
            .orEmpty()
    }

    private val opening = OpeningFilms(input)

    /** One list for each way to be right, with all that this way needs. Null when one way needs nothing known here. */
    fun ways(
        at: Spot,
        question: InteractionDef,
    ): List<List<Thing>>? {
        val right = question.options.filter { it.result == ChoiceResult.RIGHT }
        val ways =
            if (question.present == Presentation.PROOF) {
                right.flatMap { option -> option.pins.map { listOf(pin(it)) } }
            } else {
                right.flatMap { needs(question, it, at) }.onEach { if (it.isEmpty()) return null }
            }
        return ways.ifEmpty { null }
    }

    /** An answer that is only chosen from a list needs what its own words say. */
    private fun needs(
        question: InteractionDef,
        option: OptionDef,
        at: Spot,
    ): List<List<Thing>> =
        option.targets
            .filterNot { it is Target.Pick }
            .flatMap { it.ways() }
            .map { way -> way.flatMap { it.leaves() }.filterNot { question.brings(it) }.mapNotNull { thing(at, it) } }
            .ifEmpty { listOf(listOfNotNull(opening.words(option.label, at.ref))) }

    /** A comparison shows its own two pictures. */
    private fun InteractionDef.brings(target: Target) = tool == COMPARE && target is Target.Hotspot

    private fun Target.leaves(): List<Target> = parts().ifEmpty { return listOf(this) }.flatMap { it.leaves() }

    private val Spot.ref get() = input.episodes[episode].sources.refs[pc]

    /** What the question [at] this place points at. */
    private fun thing(
        at: Spot,
        target: Target,
    ): Thing? =
        when (target) {
            is Target.Message -> message(at.episode, target)
            is Target.Pin -> pin(target.id)
            is Target.Hotspot -> picture(target.asset.value)
            is Target.File -> file(target.id.value)
            is Target.Line -> file(target.file.value)
            is LogRowTarget -> file(target.file.value)
            is Target.Text -> opening.words(target.folded, at.ref)
            else -> target.paper()?.let { picture(it.value) }
        }

    /** A conversation shows the messages of its own episode. */
    private fun message(
        episode: Int,
        target: Target.Message,
    ): Thing {
        val words = Fold.normalize(target.fragment)
        val lowered = input.episodes[episode]
        val from =
            lowered.spots(episode) { pc, op ->
                op is Op.Say && lowered.thread(pc) == target.thread && words in Fold.normalize(op.body.words())
            }
        return Thing("the message" + lowered.lines(from), from)
    }

    private fun LoweredEpisode.thread(pc: Int) =
        (input.tree.resolved.contexts[sources.refs[pc]] as? Context.InThread)?.id

    private fun pin(id: PinId): Thing {
        val from =
            input.episodes.flatMapIndexed { index, episode ->
                episode.spots(index) { _, op -> (op as? Op.Grant)?.pin == id }.flatMap { episode.taken(it) }
            }
        val plain = Thing("pin $id", from.toSet())
        if (from.isEmpty() || from.any { it.option == null }) return plain
        val lines = from.map { input.episodes[it.episode].line(it) }.distinct().joinToString()
        return Thing(plain.name, plain.from, "only with the right answer to line $lines")
    }

    /** A paper offered right behind something the player may do comes only when he does it. */
    private fun LoweredEpisode.taken(grant: Spot): List<Spot> {
        val action = (pack.ops.getOrNull(grant.pc.dec()) as? Op.Ask)?.let { pack.interactions[it.interaction] }
        val manual = (pack.ops[grant.pc] as Op.Grant).mode == GrantMode.MANUAL
        val chosen = action?.present == Presentation.ACTION && action.resolve == Resolution.OPTIONAL
        if (!manual || !chosen) return listOf(grant)
        return action.options.indices
            .filter { action.options[it].result == ChoiceResult.RIGHT }
            .map { Spot(grant.episode, grant.pc.dec(), it) }
    }

    /** Null when no line shows it: then it belongs to the tool itself. */
    private fun picture(asset: String): Thing? {
        val from =
            input.episodes.flatMapIndexed { index, episode ->
                val shown =
                    input.tree.episodes
                        .first { it.number == episode.pack.header.episode }
                        .bindings.overrides
                episode.spots(index) { pc, _ ->
                    val ref = episode.sources.refs[pc]
                    asset in shown.art[ref]?.assets.orEmpty() || shown.pins[ref]?.card == asset
                }
            }
        return if (from.isEmpty()) opening.film(asset) ?: file(asset) else Thing("the picture $asset", from.toSet())
    }

    /** Null for a file that is always there, or that another season has opened. */
    private fun file(id: String): Thing? {
        val entry = files.entries.find { it.key.value == id }?.value ?: return null
        return when (val gate = entry.gate) {
            is FileGate.Pin -> {
                input.tree.pins.pins[gate.id]
                    ?.let { pin(gate.id) }
                    ?.let { Thing("the file $id", it.from, it.comes) }
            }

            is FileGate.Point -> {
                line(gate)?.let { Thing("the file $id" + input.episodes[it.first().episode].lines(it), it) }
            }

            FileGate.Always -> {
                null
            }
        }
    }

    /** The line of this season that opens a file. */
    private fun line(gate: FileGate.Point): Set<Spot>? {
        val index = input.episodes.indexOfFirst { it.pack.header.episode == gate.episode }
        val episode = input.episodes.getOrNull(index) ?: return null
        val script = input.tree.episodes.first { it.number == gate.episode }
        val refs = episode.sources.refs
        val line = Anchors(input.tree, script).at(gate.anchor, refs.first()).getOrNull()?.ref
        return episode.spots(index) { pc, _ -> refs[pc] == line }.ifEmpty { null }
    }

    private fun LoweredEpisode.spots(
        index: Int,
        brings: (Int, Op) -> Boolean,
    ): Set<Spot> =
        pack.ops.indices
            .filter { brings(it, pack.ops[it]) }
            .mapTo(mutableSetOf()) { Spot(index, it) }

    private fun LoweredEpisode.lines(from: Set<Spot>): String {
        val lines = from.map { line(it) }.distinct().joinToString()
        return if (lines.isEmpty()) "" else " of line $lines"
    }

    private fun LoweredEpisode.line(spot: Spot) = sources.refs[spot.pc].line

    /** What the engine searches in a message. */
    private fun Body.words(): String =
        when (this) {
            is Body.Text -> text
            is Body.Doc -> name
            is Body.Forward -> what
            is Body.Media -> listOfNotNull(kind, caption, transcript).joinToString(" ")
        }

    private companion object {
        const val COMPARE = "compare"
    }
}

/**
 * The ways to give this answer, each with all it wants. A set that wants only some of its things is met by any so many of
 * them. A case wants so many papers of each ground; one that lacks a ground wants the grounds before it, by other papers.
 */
internal fun Target.ways(): List<List<Target>> =
    when {
        this is Target.Against -> target.ways()
        this is Grounds -> legs.take(lacking ?: legs.size).held(lacking?.let(legs::get)?.items.orEmpty())
        this is SetOf && enough < items.size && items.size <= MANY -> items.toList().some(enough)
        else -> listOf(listOf(this))
    }

private fun List<SetOf>.held(without: Set<Target>): List<List<Target>> =
    fold(listOf(emptyList())) { all, ground ->
        val papers = (ground.items - without).toList()
        val some = if (papers.size <= MANY) papers.some(ground.enough) else listOf(papers)
        all.flatMap { held -> some.map { held + it } }
    }

private fun List<Target>.some(count: Int): List<List<Target>> =
    if (count == NONE) {
        listOf(emptyList())
    } else {
        flatMapIndexed { at, one -> drop(at.inc()).some(count.dec()).map { listOf(one) + it } }
    }

private const val NONE = 0

/** With more things than these a set has too many ways, and all of them are asked for. */
private const val MANY = 8
