package studio.script.compiler.check

import studio.kernel.Fold
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.FileGate
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.bind.paper
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.player
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.story.PhotoTable

/** Finds the lines that bring what an answer points at. */
internal class Things(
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
                right.flatMap { chosen(at, question, it) }.onEach { if (it.isEmpty()) return null }
            }
        return ways.ifEmpty { null }
    }

    /** An answer that is only chosen from a list needs what its own words say. */
    private fun chosen(
        at: Spot,
        question: InteractionDef,
        option: OptionDef,
    ): List<List<Thing>> =
        needs(at, question, option.targets).ifEmpty { listOf(listOfNotNull(opening.words(option.label, at.ref))) }

    /** What each way to hand in one of these [targets] needs. */
    fun needs(
        at: Spot,
        question: InteractionDef,
        targets: List<Target>,
    ): List<List<Thing>> =
        targets.filterNot { it is Target.Pick }.flatMap { it.ways() }.map { way ->
            way.flatMap { it.leaves() }.filterNot { question.brings(it) }.mapNotNull { question.wanted(at, it) }
        }

    /** A comparison shows its own two pictures. */
    private fun InteractionDef.brings(target: Target) = tool == COMPARE && target is Target.Hotspot

    /**
     * An action hears of a file only when he reads the panel of its picture, and of a chat when he presses its row. Both have to
     * lie somewhere by then.
     */
    private fun InteractionDef.wanted(
        at: Spot,
        target: Target,
    ): Thing? {
        val touched = target.takeIf { present == Presentation.ACTION }
        return when (touched) {
            is Target.File -> picture(at, touched.id.value)
            is Target.Thread -> conversation(touched.id)
            else -> thing(at, target)
        }
    }

    /** Null when he knew it before the story began, or has it from an earlier season (SeasonFacts.kt of the engine). */
    private fun conversation(id: ThreadId): Thing? {
        fun List<LoweredEpisode>.rows(tree: SeasonTree) =
            flatMapIndexed { index, episode ->
                episode.spots(index) { pc, op ->
                    op.leavesARow && episode.thread(pc, tree) == id && (op as? Op.Sys)?.event?.kind !in ALERTS
                }
            }
        val old =
            input.tree.cast.threads
                .any { it.id == id && it.preexisting }
        if (old || input.earlier?.all { it.episodes.rows(it.tree).isEmpty() } != true) return null
        return Thing("the chat $id", input.episodes.rows(input.tree).toSet())
    }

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
            is Target.Hotspot -> picture(at, target.asset.value)
            is Target.File -> file(target.id.value)
            is Target.Line -> file(target.file.value)
            is LogRowTarget -> file(target.file.value)
            is Target.Text -> opening.words(target.folded, at.ref)
            else -> target.paper()?.let { picture(at, it.value) }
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

    private fun LoweredEpisode.thread(
        pc: Int,
        tree: SeasonTree = input.tree,
    ) = (tree.resolved.contexts[sources.refs[pc]] as? Context.InThread)?.id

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

    /**
     * Null when no line shows it: then it belongs to the tool itself, or it lay in his gallery before the evening began. What was
     * thrown away lies in the bin for some days, and then nowhere, unless a message still shows it.
     */
    private fun picture(
        at: Spot,
        asset: String,
    ): Thing? {
        val pack = input.episodes[at.episode].pack
        val now =
            pack.ops
                .take(at.pc)
                .mapNotNull { it.clock }
                .lastOrNull() ?: pack.firstAuthoredTime
        val table = PhotoTable.TABLE.of(pack)
        val (gone, photos) =
            table?.photos.orEmpty().filter { it.asset.value == asset }.partition {
                table?.shelf(it, now) == PhotoTable.Shelf.Gone
            }
        if (photos.any { it.at == null && it.phone == PhotoTable.ONLY_PHONE }) return null
        val sent =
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
        val from = sent + photos.mapNotNull { it.after }.map { Spot(at.episode, it) }
        val name = "the picture $asset"
        return when {
            from.isNotEmpty() -> Thing(name, from.toSet())
            gone.isNotEmpty() -> Thing(name, emptySet(), FORGOTTEN)
            else -> opening.film(asset) ?: file(asset)
        }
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
        const val FORGOTTEN = "back to nobody, because the phone has thrown it out of its bin by then"

        /** Alerts of the phone itself. They are no life in a chat, see Attention.kt of the engine. */
        val ALERTS = setOf("reminder", "app.notice", "banners")
    }
}
