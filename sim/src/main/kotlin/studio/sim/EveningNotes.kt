package studio.sim

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.FlagExpr
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InfoPage
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.CaseTable
import studio.script.model.story.EndingTable
import studio.script.model.story.Mark
import studio.script.model.story.SuspectTable

/** What an answer writes down. Two answers that move one meter by different steps can be told apart. */
internal data class Written(
    val kind: Kept,
    val name: String,
    val by: Int = 0,
)

/** One place that writes something down. */
internal class Note(
    val what: Carried,
    val pc: Int,
    /** Nobody gets past this place without writing it. */
    val always: Boolean,
)

/** A question that can be left in more than one way. [telling] is what somebody has afterwards and somebody else has not. */
internal class Asked(
    val pc: Int,
    val interaction: Int,
    val telling: Set<String>,
)

/** [always] is asked for on every evening, by the phone and by the tables of the title. The endings ask at the end. */
internal class EveningNotes(
    val number: Int,
    private val episode: LoweredEpisode,
    always: List<String>,
) {
    private val pack: EpisodePack = episode.pack
    val header = pack.header
    private val seals =
        CaseTable.TABLE
            .of(pack)
            ?.seals
            .orEmpty()
    val notes: List<Note> = pack.ops.indices.flatMap { notes(it) }
    val asked: List<Asked> = pack.ops.indices.mapNotNull { asked(it) }
    private val reads: List<Set<String>> = pack.ops.map { it.reads() }
    private val beside: Set<String> =
        (pack.tables + pack.direction - EndingTable.TABLE.name)
            .values
            .plus(Json.encodeToJsonElement(pages, pack.infoPages))
            .flatMap { it.names() }
            .plus(always)
            .toSet()

    fun line(pc: Int): Int? = episode.line(pc)

    fun first(): List<Carried> = notes.map { it.what }.distinctBy { it.kind to it.name }

    /** Where [name] is asked for. A table asks from the beginning of the evening. */
    fun asks(name: String): List<Int> =
        listOfNotNull(BEGINNING.takeIf { name in beside }) + reads.indices.filter { name in reads[it] }

    /** The moments at which a sealed answer to [question] is taken out again and read to him. No flag tells of them. */
    fun opened(question: Int): List<Mark.Reached> =
        seals.filter { it.interaction == question }.flatMap { it.opens }.filterIsInstance<Mark.Reached>()

    private fun Op.reads(): Set<String> =
        when (this) {
            is Op.JumpUnless -> expr.flags.mapTo(mutableSetOf()) { it.value }
            is Op.Ask -> pack.interactions[interaction].options.flatMapTo(mutableSetOf()) { it.reads() }
            else -> emptySet()
        }

    private fun OptionDef.reads(): List<String> =
        pins.map { it.value } + Json.encodeToJsonElement(things, targets).names()

    private fun notes(pc: Int): List<Note> =
        when (val op = pack.ops[pc]) {
            is Op.Grant -> {
                val what = Carried(Kept.PIN, op.pin.value, number, checkNotNull(line(pc)))
                listOf(Note(what, pc, op.mode == GrantMode.AUTO && everybodyComes(pc)))
            }

            is Op.Ask -> {
                val question = pack.interactions[op.interaction]
                val sure = if (everybodyComes(pc)) question.sure().map { it.kind to it.name } else emptyList()
                question.options.flatMap { it.writes() }.map { it.kind to it.name }.distinct().map { (kind, name) ->
                    val what = Carried(kind, name, number, checkNotNull(line(pc)))
                    // A meter that moves again remembers the first time.
                    Note(what, pc, kind != Kept.METER && kind to name in sure)
                }
            }

            else -> {
                emptyList()
            }
        }

    /** No road goes round this place, and none is over before it. */
    private fun everybodyComes(pc: Int): Boolean =
        pack.ops.take(pc).none { op ->
            when (op) {
                is Op.Jump -> op.to > pc
                is Op.JumpUnless -> op.to > pc
                is Op.Lock -> op.endsEpisode
                else -> false
            }
        }

    private fun asked(pc: Int): Asked? {
        val index = (pack.ops[pc] as? Op.Ask)?.interaction ?: return null
        val question = pack.interactions[index]
        val telling = question.options.flatMap { it.writes() }.toSet() - question.sure()
        // Whom he suspects tonight he keeps to himself. Only a flag of the writer makes a choice of it.
        val chooses = question.tool != SuspectTable.NIGHT && question.settling().size > ONE_WAY
        return Asked(pc, index, telling.mapTo(mutableSetOf()) { it.name }).takeIf { telling.isNotEmpty() || chooses }
    }

    companion object {
        const val BEGINNING = -1
        private const val ONE_WAY = 1
        private val things = ListSerializer(Target.serializer())
        private val pages = ListSerializer(InfoPage.serializer())
    }
}

/** The answers after which a question is over. */
private fun InteractionDef.settling(): List<OptionDef> =
    options.filter {
        when {
            resolve == Resolution.COMMIT -> true
            present == Presentation.PROOF -> it.result == ChoiceResult.RIGHT
            else -> resolve != Resolution.RETRY || it.result != ChoiceResult.WRONG
        }
    }

/** What everybody has written down behind this question. A proof can fail, and an optional question can be left alone. */
private fun InteractionDef.sure(): Set<Written> {
    val ways = settling().map { it.writes() }
    if (ways.isEmpty() || present == Presentation.PROOF || resolve == Resolution.OPTIONAL) return emptySet()
    return ways.reduce(Set<Written>::intersect)
}

private fun OptionDef.writes(): Set<Written> =
    flags.mapTo(mutableSetOf()) { Written(Kept.FLAG, it.value) } +
        meters.map { Written(Kept.METER, it.meter.value, it.delta) } +
        outcome.filterIsInstance<Op.Grant>().map { Written(Kept.PIN, it.pin.value) }

/** Every word of the data that can be a name, alone or in a condition. So a table of a later phase needs no line here. */
internal fun JsonElement.names(): List<String> =
    when (this) {
        is JsonObject -> values.flatMap { it.names() }
        is JsonArray -> flatMap { it.names() }
        is JsonPrimitive -> if (isString) listOf(content) + conditions(content) else emptyList()
    }

private fun conditions(text: String): List<String> =
    FlagExpr
        .parse(text)
        .getOrNull()
        ?.flags
        ?.map { it.value }
        .orEmpty()
