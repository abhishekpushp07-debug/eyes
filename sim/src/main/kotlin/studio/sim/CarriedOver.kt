package studio.sim

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.FlagExpr
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.PhoneProfile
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
import studio.script.model.pack.TitlePack
import studio.script.model.story.EndingTable

/** What becomes of something that an episode wrote down, once its evening is over. */
public enum class Fate {
    /** A later evening of the round asks for it, or an ending inside the round. */
    READ,

    /** Only an evening after the round does. */
    AFTER,

    /** On every road it is written once more before anybody asks for it, so the first time made no difference. */
    OVERWRITTEN,
    NEVER,
}

public enum class Kept { FLAG, PIN, METER }

/** A place that asks for what an earlier evening wrote down. A table and the end of a season stand on no line. */
public data class Reader(
    val episode: Int,
    val line: Int? = null,
)

/** Something that stays when the evening ends, and where it was written first in this [episode], counted from the first. */
public data class Carried(
    val kind: Kept,
    val name: String,
    val episode: Int,
    val line: Int,
)

/** [readers] come before it is written once more on every road. */
public data class CarriedFate(
    val what: Carried,
    val fate: Fate,
    val readers: List<Reader>,
)

/** A question with several ways on, and the later places that can tell which of them was taken. */
public data class Decision(
    val episode: Int,
    val line: Int,
    val fate: Fate,
    val readers: List<Reader>,
    /** Its own evening asks, further on. */
    val today: Boolean,
)

public data class CarriedOver(
    /** All episodes of the title as a writer calls them, such as `s1.e3`. */
    val names: List<String>,
    val through: Int,
    val decisions: List<Decision>,
    val all: List<CarriedFate>,
) {
    /** No later evening of the round knows which way was taken. Some choices are meant to be small: no mistake. */
    val small: List<Decision> get() = decisions.filter { it.fate != Fate.READ }

    /** No later evening of the whole title does. */
    val forgotten: List<Decision> get() = decisions.filter { it.readers.isEmpty() }
}

/** Reads the packs and plays nothing. The [episodes] are those of the whole title, because the later ones may ask for much. */
internal fun carriedOver(
    title: TitlePack,
    episodes: List<LoweredEpisode>,
    through: Int,
): CarriedOver {
    val phone = Json.encodeToJsonElement(PhoneProfile.serializer(), title.manifest.phone)
    val always = (title.tables - EndingTable.TABLE.name).values.plus(phone).flatMap { it.names() }
    val evenings = episodes.mapIndexed { at, episode -> EveningNotes(at.inc(), episode, always) }
    val season = SeasonNotes(EndingTable.TABLE.of(title), evenings, through)
    val round = evenings.take(through)
    return CarriedOver(
        episodes.map { it.pack.address },
        through,
        round.flatMap { evening -> evening.asked.map { season.decision(evening, it) } },
        round.flatMap { evening -> evening.first().map(season::fate) },
    )
}

/** What an answer writes down. Two answers that move one meter by different steps can be told apart. */
private data class Written(
    val kind: Kept,
    val name: String,
    val by: Int = 0,
)

/** One place that writes something down. */
private class Note(
    val what: Carried,
    val pc: Int,
    /** Nobody gets past this place without writing it. */
    val always: Boolean,
)

/** A question that can be left in more than one way. [telling] is what somebody has afterwards and somebody else has not. */
private class Asked(
    val pc: Int,
    val interaction: Int,
    val telling: Set<String>,
)

/** [always] is asked for on every evening, by the phone itself and by the tables of the title. The endings ask at the end. */
private class EveningNotes(
    val number: Int,
    private val episode: LoweredEpisode,
    always: List<String>,
) {
    private val pack: EpisodePack = episode.pack
    val header = pack.header
    val notes: List<Note> = pack.ops.indices.flatMap(::notes)
    val asked: List<Asked> = pack.ops.indices.mapNotNull(::asked)
    private val reads: List<Set<String>> = pack.ops.map { it.reads() }
    private val beside: Set<String> =
        ((pack.tables - EndingTable.TABLE.name).values + pack.direction.values + Json.encodeToJsonElement(pages, pack.infoPages))
            .flatMap { it.names() }
            .plus(always)
            .toSet()

    fun line(pc: Int): Int? = episode.sources.refs.getOrNull(pc)?.line

    fun first(): List<Carried> = notes.map { it.what }.distinctBy { it.kind to it.name }

    /** Where [name] is asked for. A table asks from the beginning of the evening. */
    fun asks(name: String): List<Int> =
        listOfNotNull(BEGINNING.takeIf { name in beside }) + reads.indices.filter { name in reads[it] }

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
        return Asked(pc, index, telling.mapTo(mutableSetOf()) { it.name })
            .takeIf { telling.isNotEmpty() || question.settling().size > 1 }
    }

    companion object {
        const val BEGINNING = -1
        private val things = ListSerializer(Target.serializer())
        private val pages = ListSerializer(InfoPage.serializer())
    }
}

/** Where something happens: in which evening, and at which of its operations. */
private data class Place(
    val evening: EveningNotes,
    val pc: Int,
) : Comparable<Place> {
    override fun compareTo(other: Place): Int = compareValuesBy(this, other, { it.evening.number }, { it.pc })

    fun reader() = Reader(evening.number, evening.line(pc))
}

private class SeasonNotes(
    private val ending: EndingTable?,
    private val evenings: List<EveningNotes>,
    private val through: Int,
) {
    fun fate(what: Carried): CarriedFate {
        val season = evenings[what.episode.dec()].header.season
        val later = evenings.drop(what.episode).filter { it.header.season == season }
        val end = end(what.episode).takeIf { ending?.flags.orEmpty().any { it.value == what.name } }
        val asking = later.flatMap { evening -> evening.asks(what.name).map { Place(evening, it) } } + listOfNotNull(end)
        val again =
            later
                .flatMap { evening ->
                    evening.notes.filter { it.always && it.what.name == what.name }.map { Place(evening, it.pc) }
                }.minOrNull()
        val hearing = asking.filter { again == null || it <= again }.sorted().map { it.reader() }
        return CarriedFate(what, hearing.fate(lost = asking.isNotEmpty()), hearing.distinct())
    }

    fun decision(
        evening: EveningNotes,
        asked: Asked,
    ): Decision {
        val fates = evening.notes.filter { it.pc == asked.pc && it.what.name in asked.telling }.map { fate(it.what) }
        val chosen =
            end(evening.number).takeIf {
                ending?.chose.orEmpty().any {
                    it.episode == evening.header.episode && it.interaction == asked.interaction
                }
            }
        val readers =
            (fates.flatMap { it.readers } + listOfNotNull(chosen?.reader()))
                .distinct()
                .sortedWith(compareBy({ it.episode }, { it.line ?: Int.MAX_VALUE }))
        val today = asked.telling.flatMap(evening::asks).any { it > asked.pc || it == EveningNotes.BEGINNING }
        val fate = readers.fate(lost = fates.any { it.fate == Fate.OVERWRITTEN })
        return Decision(evening.number, checkNotNull(evening.line(asked.pc)), fate, readers, today)
    }

    /** The end of the season that [episode] belongs to. An ending is told apart by flags or by the answers themselves. */
    private fun end(episode: Int): Place? {
        val own = evenings[episode.dec()].header
        val last = evenings.find { it.header.season == own.season && it.header.episode == ending?.after }
        return last?.takeIf { it.number >= episode }?.let { Place(it, Int.MAX_VALUE) }
    }

    private fun List<Reader>.fate(lost: Boolean): Fate =
        when {
            any { it.episode <= through } -> Fate.READ
            isNotEmpty() -> Fate.AFTER
            lost -> Fate.OVERWRITTEN
            else -> Fate.NEVER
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
private fun JsonElement.names(): List<String> =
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
