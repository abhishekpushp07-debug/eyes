package studio.engine.casefile

import studio.engine.query.CaseFile
import studio.engine.query.sentences
import studio.engine.query.visibleFragment
import studio.engine.query.withoutKeyword
import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.vm.declared
import studio.engine.vm.given
import studio.engine.vm.isDeclaration
import studio.engine.vm.messageRow
import studio.engine.vm.settledBy
import studio.engine.world.AttemptState
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OpContext
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.CaseTable

/** A row with the operation of the script that brought it. The rows that come with an answer have none. */
internal data class Row(
    val op: Int?,
    val context: Ctx,
    val item: Item,
    val paper: PinDef? = null,
)

/**
 * An answer that he settled. His words stand from row [from] on. What came of them is told with row [through], and until he
 * has read that far it is not [told]. A sealed one has the name of its [seal].
 */
@Suppress("LongParameterList")
internal data class Given(
    val answer: CaseFile.Answer,
    val proves: Boolean,
    val exhibits: List<PinId>,
    val seal: String?,
    val from: Int,
    val through: Int,
    val told: Boolean = true,
)

/** One evening. Every number is the row with which the thing stood on his screen. An evening without its pack is empty. */
@Suppress("LongParameterList")
internal data class Chapter(
    val episode: Int,
    val date: StoryDate? = null,
    val rows: List<Row> = emptyList(),
    val answers: List<Given> = emptyList(),
    val passed: Map<Int, Int> = emptyMap(),
    val flags: Map<FlagId, Int> = emptyMap(),
) {
    fun until(revealed: Int): Chapter =
        copy(
            rows = rows.filter { it.item.seq <= revealed },
            answers = answers.filter { it.from <= revealed }.map { it.copy(told = it.through <= revealed) },
            passed = passed.filterValues { it <= revealed },
            flags = flags.filterValues { it <= revealed },
        )
}

/** Reads one evening step by step, live or from its journal, and keeps what the case file needs. */
internal class CaseFold(
    title: TitlePack,
    private val pack: EpisodePack,
    private var before: World,
) {
    private val pins = pack.pins.associateBy { it.id }
    private val files =
        title.files
            ?.files
            .orEmpty()
            .associate { it.id to it.details.name }
    private val seals =
        CaseTable.TABLE
            .of(pack)
            ?.seals
            .orEmpty()
            .associate { it.interaction to it.id }
    private val rows = mutableListOf<Row>()
    private val answers = mutableListOf<Given>()
    private val passed = mutableMapOf<Int, Int>()
    private val flags = mutableMapOf<FlagId, Int>()

    fun chapter(): Chapter =
        Chapter(pack.header.episode, pack.header.date, rows.toList(), answers.toList(), passed.toMap(), flags.toMap())

    fun add(step: Step) {
        val fresh =
            step.emits.filterIsInstance<Emit.ItemAdded>().map {
                Row(it.pc, it.context, it.item, (it.item as? Item.PinDrop)?.let { drop -> pins[drop.pin] })
            }
        val own = fresh.takeWhile { it.op == null }
        val through = own.lastOrNull()?.item?.seq ?: before.seq
        for (flag in step.world.flags - before.flags) flags[flag] = through
        for ((index, attempt) in step.world.pending.attempts
            .toSortedMap()) {
            val old = before.pending.attempt(index).state
            if (attempt.state != old && attempt.state == AttemptState.RESOLVED) {
                step.world.answer(index, own, through)?.let(answers::add)
            }
        }
        pass(step.visited, fresh.groupBy { it.op }, through)
        rows.addAll(fresh)
        before = step.world
    }

    /** An operation without a row of its own was there as soon as the row before it. */
    private fun pass(
        visited: List<Int>,
        fresh: Map<Int?, List<Row>>,
        through: Int,
    ) {
        var last = through
        for (op in visited) {
            val own = fresh[op].orEmpty()
            passed.putIfAbsent(op, own.firstOrNull()?.item?.seq ?: last)
            last = own.lastOrNull()?.item?.seq ?: last
        }
    }

    private fun World.answer(
        index: Int,
        own: List<Row>,
        through: Int,
    ): Given? {
        val def = pack.interactions[index]
        val option = def.options[pending.attempt(index).settled ?: return null]
        val proves = def.present == Presentation.PROOF || def.tool in PROVING
        val counts = if (proves) option.result == ChoiceResult.RIGHT else def.decides()
        if (!counts && index !in seals) return null
        val things = handedIn(index)
        val first = own.firstOrNull()?.item
        val answer =
            CaseFile.Answer(
                episode = pack.header.episode,
                interaction = index,
                asked = def.asked(pending.attempt(index).context),
                said = option.say ?: spoken(index, things).takeIf { proves } ?: option.label,
                at = first?.at ?: before.clock,
            )
        val exhibits = things.mapNotNull { (it as? Target.Pin)?.id }
        return Given(answer, proves, exhibits, seals[index], first?.seq ?: before.seq, through)
    }

    /** Whoever proves something says it with a sentence of his own, or only with what he lays down. */
    private fun World.spoken(
        index: Int,
        things: List<Target>,
    ): String? = sentence(index) ?: things.mapNotNull { nameOf(it) }.joinToString().takeIf(String::isNotBlank)

    /** A reply answers the last thing that somebody said to him. Every other question brings its own words. */
    private fun InteractionDef.asked(context: Ctx): String {
        if (present != Presentation.REPLY &&
            prompt.isNotBlank()
        ) {
            return if (tool == null) prompt else prompt.withoutKeyword()
        }
        val rows = if (context is OpContext.InThread) before.threads[context.id]?.items else before.timelines[context]
        val last = rows?.lastOrNull { it is Item.Bubble && it.from != before.player } as? Item.Bubble
        return last?.visibleFragment()?.takeIf(String::isNotBlank) ?: prompt
    }

    /** The sentence that he chose for his case, or the one he took apart. */
    private fun World.sentence(index: Int): String? {
        val def = pack.interactions[index]
        val given = answered(index) ?: return null
        val said = given as? Target.Against ?: def.settledBy(given)?.let(def::declared) as? Target.Against
        return pack.sentences(index).firstOrNull { it.id == said?.claim }?.words
    }

    private fun World.answered(index: Int): Target? {
        val attempt = pending.attempt(index)
        val option = attempt.settled ?: return null
        return given(pack, index) ?: pack.interactions[index]
            .options[option]
            .targets
            .singleOrNull()
    }

    /** What he handed in, and never what the question would have taken. */
    private fun World.handedIn(index: Int): List<Target> {
        if (pack.interactions[index].present == Presentation.PROOF) {
            return listOfNotNull(pending.attempt(index).pins.lastOrNull()).map(Target::Pin)
        }
        return answered(index)?.pieces().orEmpty()
    }

    private fun Target.pieces(): List<Target> =
        when {
            isDeclaration() || (this is SetOf && items.size > enough) -> emptyList()
            messageRow() != null -> listOf(this)
            this is Target.Against -> target.pieces()
            this is SetOf -> items.flatMap { it.pieces() }
            else -> listOf(this)
        }

    private fun World.nameOf(paper: Target): String? =
        when (paper) {
            is Target.Pin -> pins[paper.id]?.title
            is Target.File -> files[paper.id]
            is Target.Line -> files[paper.file]
            else -> paper.messageRow()?.let { (thread, seq) -> words(thread, seq) }
        }

    private fun World.words(
        thread: ThreadId,
        seq: Int,
    ): String? = (threads[thread]?.items?.firstOrNull { it.seq == seq } as? Item.Bubble)?.visibleFragment()

    private companion object {
        val PROVING = setOf("case", "cross")
        const val ALONE = 1

        /** To pick something up is no decision, and neither is the only thing that he could do. */
        fun InteractionDef.decides(): Boolean =
            tool == null && options.size > ALONE &&
                (present != Presentation.ACTION || resolve != Resolution.OPTIONAL)
    }
}
