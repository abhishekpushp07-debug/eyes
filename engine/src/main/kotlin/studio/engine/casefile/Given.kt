package studio.engine.casefile

import studio.engine.director.RevealedWorld
import studio.engine.edit.said
import studio.engine.query.CaseFile
import studio.engine.query.sentences
import studio.engine.query.visibleFragment
import studio.engine.query.withoutKeyword
import studio.engine.vm.Input
import studio.engine.vm.declared
import studio.engine.vm.given
import studio.engine.vm.grounds
import studio.engine.vm.messageRow
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.CaseTable
import studio.script.model.story.SuspectTable

/**
 * An answer that he settled, from the row [from] on which his words stand. Until he has read all that came of it, it is
 * not [told], and nothing may say so earlier than the story does. A sealed one has its [seal].
 */
@Suppress("LongParameterList")
internal data class Given(
    val answer: CaseFile.Answer,
    val from: Int,
    val told: Boolean,
    val proves: Boolean,
    val exhibits: List<PinId>,
    val seal: CaseTable.Seal?,
) {
    /** What held, once the listener has said so. A sealed one never says it. */
    val holds: Boolean get() = proves && told && seal == null
}

/** Reads the answers of one evening back from its last world. */
internal class Answers(
    private val title: TitlePack,
    private val pack: EpisodePack,
    private val view: RevealedWorld,
    rows: List<Row>,
) {
    private val world = view.raw
    private val ownRows = rows.groupBy { view.answerOf(it.item.seq) }
    private val seals =
        CaseTable.TABLE
            .of(pack)
            ?.seals
            .orEmpty()
            .associateBy { it.interaction }
    private val nights =
        SuspectTable.TABLE
            .of(pack)
            ?.nights
            .orEmpty()

    fun read(): List<Given> =
        world.pending.attempts
            .keys
            .mapNotNull(::given)
            .sortedBy { it.from }

    /**
     * The optional questions that the story has gone past, each with the last row before it. As long as a question is the
     * last thing on the screen, nobody has left it lying.
     */
    fun lying(): List<Pair<CaseFile.Question, Int>> =
        world.pending.optional.mapNotNull { index ->
            val op = pack.ops.indexOfFirst { (it as? Op.Ask)?.interaction == index }
            val row = view.playedAt(op) ?: return@mapNotNull null
            CaseFile.Question("${pack.header.episode}.$index", asked(index, row), null) to row.dec()
        }

    /** Of the questions of the night he comes by one. Behind its last option stands nobody. */
    fun named(): Named? =
        nights.firstNotNullOfOrNull { night ->
            settled(night.interaction)?.let { option ->
                val name = pack.interactions[night.interaction].options[option].label
                night.people.getOrNull(option)?.let { Named(it, name) }
            }
        }

    /** The option that he took himself. What the clock said for him he has not said. */
    private fun settled(index: Int): Int? =
        world.pending.attempt(index).run { settled.takeUnless { answers.lastOrNull()?.late == true } }

    private fun given(index: Int): Given? {
        val def = pack.interactions[index]
        val number = settled(index) ?: return null
        val proves = def.present == Presentation.PROOF || def.tool in PROVING
        val counts = if (proves) def.isRight(number) else def.decides()
        val seal = seals[index]
        if (!counts && seal == null) return null
        val answer = Input.Choose(index, number)
        val own = ownRows[answer].orEmpty()
        val told = view.isTold(answer)
        if (own.isEmpty() && !told) return null
        val first = own.firstOrNull()?.item
        val things = handedIn(index)
        val shown = own.any { (it.item as? Item.PlayerAction)?.label == def.options[number].label }
        val said =
            CaseFile.Answer(
                pack.header.episode,
                index,
                asked(index, first?.seq),
                said(index, number, things, shown),
                first?.at,
            )
        return Given(
            answer = said,
            from = first?.seq ?: START,
            told = told,
            proves = proves,
            exhibits = things.mapNotNull { (it as? Target.Pin)?.id },
            seal = seal,
        )
    }

    /** Whoever proves something says it with the sentence he chose, with the words that then stood there, or only with papers. */
    private fun said(
        index: Int,
        number: Int,
        things: List<Target>,
        shown: Boolean,
    ): String {
        val def = pack.interactions[index]
        val option = def.options[number]
        val label = option.say ?: option.label.takeIf { def.present != Presentation.PROOF && def.tool !in PROVING }
        return label ?: sentence(index) ?: option.label.takeIf { shown }
            ?: things.mapNotNull(::nameOf).joinToString().ifBlank { option.label }
    }

    /** A reply answers the last thing that somebody said to him. Every other question brings its own words. */
    private fun asked(
        index: Int,
        before: Int?,
    ): String {
        val def = pack.interactions[index]
        if (def.present != Presentation.REPLY) {
            return if (def.tool == null) def.prompt else world.withoutKeyword(def.prompt)
        }
        val last =
            view.items(world.pending.attempt(index).context).lastOrNull {
                it is Item.Bubble && it.from != world.player && (before == null || it.seq < before)
            }
        return (last as? Item.Bubble)?.visibleFragment()?.takeIf(String::isNotBlank) ?: def.prompt
    }

    /** The sentence that he chose for his case, or the one he took apart. */
    private fun sentence(index: Int): String? {
        val def = pack.interactions[index]
        val given = answered(index)
        val said = given as? Target.Against ?: given?.let { world.grounds(pack, index, it) } as? Target.Against
        return pack.sentences(index).firstOrNull { it.id == said?.claim }?.words
    }

    private fun answered(index: Int): Target? {
        val option = world.pending.attempt(index).settled ?: return null
        return world.given(pack, index) ?: pack.interactions[index]
            .options[option]
            .targets
            .singleOrNull()
    }

    /** What he handed in, and never what the question would have taken. */
    private fun handedIn(index: Int): List<Target> {
        if (pack.interactions[index].present == Presentation.PROOF) {
            return listOfNotNull(
                world.pending
                    .attempt(index)
                    .pins
                    .lastOrNull(),
            ).map(Target::Pin)
        }
        return answered(index)?.pieces().orEmpty()
    }

    private fun Target.pieces(): List<Target> =
        when {
            this is SetOf && items.size > enough -> emptyList()
            messageRow() != null -> listOf(this)
            this is Target.Against -> target.pieces()
            this is SetOf -> items.flatMap { it.pieces() }
            else -> listOf(this)
        }

    private fun nameOf(paper: Target): String? =
        when (paper) {
            is Target.Pin -> pack.pins.firstOrNull { it.id == paper.id }?.title
            is Target.File -> file(paper.id)
            is Target.Line -> file(paper.file)
            else -> paper.messageRow()?.let { (thread, seq) -> words(thread, seq) }
        }

    private fun file(id: AssetId): String? =
        title.files
            ?.files
            ?.firstOrNull { it.id == id }
            ?.details
            ?.name

    private fun words(
        thread: ThreadId,
        seq: Int,
    ): String? {
        val row = world.threads[thread]?.items?.firstOrNull { it.seq == seq }
        return (row as? Item.Bubble)?.visibleFragment() ?: row?.said()
    }

    private companion object {
        /** A paper that he lays down in a hearing. */
        val ROOM = setOf("exhibit", "chain")
        val PROVING = setOf("case", "cross") + ROOM

        /** Here he takes a side and finds nothing: to object or to let her go on, and what he asks of the court. */
        val SIDES = setOf("objection", "plea")
        const val START = 0
        const val ALONE = 1

        /** In the room he may also say that he has nothing. That is right there, and it proves nothing. */
        fun InteractionDef.isRight(option: Int): Boolean =
            options[option].run { result == ChoiceResult.RIGHT && (tool !in ROOM || targets.isNotEmpty()) }

        /** To pick something up is no decision, and neither is the only thing that he could do. */
        fun InteractionDef.decides(): Boolean =
            (tool == null || tool in SIDES) && options.size > ALONE &&
                (present != Presentation.ACTION || resolve != Resolution.OPTIONAL)
    }
}
