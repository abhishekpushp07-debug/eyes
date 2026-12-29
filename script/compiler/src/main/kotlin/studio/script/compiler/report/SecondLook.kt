package studio.script.compiler.report

import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Target

private const val LOG_ROWS = 3
private const val MANY = 3
private const val PAIR = 2
private const val LOOP = "video.loop"
private val rowOfALog = Regex("""^\W*\d{1,2}[:.]\d{2}\b.*""")
private val howFar =
    Regex(
        """\b\d+([.,]\d+)?\s?(mm|cm|m|km|ft|foot|feet|inch|inches|metres?|meters?|steps?)\b""",
        RegexOption.IGNORE_CASE,
    )

/** Why a beat that was written before films and rooms existed may be better as one. */
internal enum class WhyBetter(
    val form: MediaKind,
    val label: String,
) {
    TYPED_LOG(MediaKind.FILM, "times typed one under the other"),
    TOLD_FILM(MediaKind.FILM, "a film that is only told"),
    TOUCHED_STILL(MediaKind.PLACE, "a picture with $MANY things or more to choose from"),
    HOW_FAR(MediaKind.PLACE, "a distance to choose"),
    ONE_ROOM(MediaKind.PLACE, "$MANY pictures or more of one room"),
}

/** [beat] and [questions] count from nought. It holds no word of the story, so that the list may travel. */
internal data class Proposal(
    val episode: Int,
    val beat: Int,
    val why: WhyBetter,
    val questions: List<Int>,
) {
    /** The name under which the writer says yes or no. A question keeps its number longer than a line keeps its place. */
    val item: String
        get() = "e$episode." + (questions.firstOrNull()?.let { "q${it.inc()}" } ?: "b${beat.inc()}")
}

/** The beats that most questions stand on come first. What is a film or a room already is left alone. */
internal fun EpisodePack.secondLook(): List<Proposal> {
    val known = mediaRows().flatMapTo(mutableSetOf()) { it.files + it.item }
    return (told() + asked(known) + rooms(known))
        .distinctBy { it.item }
        .sortedWith(compareByDescending<Proposal> { it.questions.size }.thenBy { it.beat })
}

private fun EpisodePack.told(): List<Proposal> {
    val logs = ops.indices.filter { ops[it].rows() >= LOG_ROWS } + runs()
    val loops = ops.indices.filter { ((ops[it] as? Op.Say)?.body as? Body.Media)?.kind == LOOP }
    return logs.distinct().map { proposal(it, WhyBetter.TYPED_LOG, questionsOn(ops[it])) } +
        loops.map { proposal(it, WhyBetter.TOLD_FILM, questionsOn(ops[it])) }
}

/** Lines of one speaker, one after the other, each with its time: a log sent message by message. The first stands for all. */
private fun EpisodePack.runs(): List<Int> {
    val rows = ops.map { op -> (op as? Op.Say)?.takeIf { rowOfALog.matches(it.words()) }?.from }
    return rows.indices.filter { first ->
        rows[first] != null && rows.getOrNull(first.dec()) != rows[first] &&
            rows.drop(first).takeWhile { it == rows[first] }.size >= LOG_ROWS
    }
}

private fun EpisodePack.asked(known: Set<String>): List<Proposal> =
    ops.indices.mapNotNull { beat ->
        val question = (ops[beat] as? Op.Ask)?.interaction ?: return@mapNotNull null
        interactions[question].better(known)?.let { proposal(beat, it, listOf(question)) }
    }

private fun InteractionDef.better(known: Set<String>): WhyBetter? {
    val touched = options.flatMap { it.targets }.filterIsInstance<Target.Hotspot>().filter { it.asset.value !in known }
    return when {
        options.count { howFar.containsMatchIn(it.label) } >= PAIR -> WhyBetter.HOW_FAR
        touched.groupBy { it.asset }.any { (_, all) -> all.distinct().size >= MANY } -> WhyBetter.TOUCHED_STILL
        else -> null
    }
}

/** Pictures of one room share the first part of their names: `office-door`, `office-desk`, `office-window`. */
private fun EpisodePack.rooms(known: Set<String>): List<Proposal> =
    header.assetRefs
        .filter { it.kind == "image" && !it.placeholder && '-' in it.id && it.id !in known }
        .distinctBy { it.id }
        .groupBy { it.id.substringBeforeLast('-') }
        .values
        .filter { it.size >= MANY }
        .mapNotNull { pictures -> pictures.first().op }
        .map { proposal(it, WhyBetter.ONE_ROOM, emptyList()) }

private fun EpisodePack.proposal(
    beat: Int,
    why: WhyBetter,
    questions: List<Int>,
) = Proposal(header.episode, beat, why, questions)

/** Questions that are answered by touching this message. */
private fun EpisodePack.questionsOn(op: Op): List<Int> {
    val words = (op as? Op.Say)?.words().orEmpty()
    return interactions.indices.filter { question ->
        interactions[question].options.flatMap { it.targets }.any { it is Target.Message && it.fragment in words }
    }
}

private fun Op.rows(): Int =
    (this as? Op.Say)
        ?.words()
        .orEmpty()
        .lines()
        .count(rowOfALog::matches)

internal fun Op.Say.words(): String =
    when (val body = body) {
        is Body.Text -> body.text
        is Body.Media -> body.caption
        is Body.Forward -> body.what
        is Body.Doc -> body.name
    }
