package studio.script.compiler.bind

import studio.kernel.FlagExpr
import studio.kernel.Outcome
import studio.kernel.SourceRef
import studio.script.compiler.check.openUntil
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.TitleSource
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.nearestKey
import studio.script.model.story.EndingTable.Row
import studio.script.model.story.EndingTable.Settled

private const val ONE = 1
private const val EXAMPLE = "Write it as in 'KEPT-WROTE, chose e3 <question> · <answer>'"

/**
 * One row of an ending in the writer's words: `KEPT-WROTE, chose e3 <question> · <answer>`. It reads flags that an answer
 * of the season sets, and answers to questions that nobody can leave open.
 */
internal class EndingRows(
    source: TitleSource,
    episodes: List<LoweredEpisode>,
) {
    private val last = episodes.maxOf { it.pack.header.episode }
    private val asked = episodes.flatMap { episode -> episode.asked() }
    private val meters = source.manifest.meters.map { it.id.value }
    private val flags =
        asked.flatMap { it.options }.flatMapTo(
            sortedSetOf(),
        ) { option -> option.flags.map { it.value } }

    fun read(
        text: String,
        ref: SourceRef,
    ): Outcome<Row> {
        val parts = text.split(chose)
        val chosen = mutableListOf<Settled>()
        for (words in parts.drop(ONE)) {
            when (val found = answer(words.trim(), ref)) {
                is Outcome.Ok -> chosen.add(found.value)
                is Outcome.Err -> return found
            }
        }
        if (chosen.distinctBy { it.question }.size < chosen.size) {
            return fault(ref, "A question has one answer: write the second one as a row of its own")
        }
        val first = parts.first().trim()
        if (first.isEmpty() && chosen.isNotEmpty()) return Outcome.Ok(Row(chose = chosen))
        return condition(first, ref).map { Row(it, chosen) }
    }

    /** Every row that none of [rows] takes. */
    fun otherwise(rows: List<Row>): Sequence<Row> =
        rows.others { one ->
            asked.first { it.episode == one.episode && it.number == one.interaction }.options.size
        }

    private fun condition(
        text: String,
        ref: SourceRef,
    ): Outcome<FlagExpr> {
        val meter = meters.firstOrNull { it in text }
        if (meter != null) {
            val advice = "Nobody could prove that every road has one ending. Let an answer set a flag"
            return fault(ref, "An ending cannot read the meter '$meter'. $advice")
        }
        val signed = text.split(',').map(String::trim).joinToString("") { if (it.startsWith('-')) it else "+$it" }
        val read = FlagExpr.parse(signed)
        if (read !is Outcome.Ok) return fault(ref, "'$text' is no condition. $EXAMPLE")
        val strange = read.value.flags.firstOrNull { it.value !in flags } ?: return read
        val near = nearestKey(strange.value, flags)?.let { ". Did you mean '$it'?" }.orEmpty()
        return fault(ref, "No answer of the season sets '$strange'$near")
    }

    private fun answer(
        text: String,
        ref: SourceRef,
    ): Outcome<Settled> {
        val (number, question, answer) =
            place.matchEntire(text)?.destructured ?: return fault(ref, "'chose $text' names no answer: $EXAMPLE")
        val here = asked.filter { "${it.episode}" == number }
        if (number.toInt() >
            last
        ) {
            return fault(ref, "Episode $number comes after the end. It cannot decide which end he has")
        }
        val meant = here.filter { it.prompt.startsWith(question) }
        if (meant.isEmpty()) {
            val near = nearestKey(question, here.map { it.prompt })?.let { ". The nearest is \"$it\"" }.orEmpty()
            return fault(ref, "Nothing in episode $number asks \"$question\"$near")
        }
        val found = meant.flatMap { ask -> ask.numbers(answer).map { ask to it } }
        val (ask, option) = found.singleOrNull() ?: return fault(ref, unclear(meant, answer, found))
        if (ask.open) {
            val advice = "Then nobody knows what he would have said. Read a flag of its answers"
            return fault(ref, "\"$question\" can be left open. $advice")
        }
        return Outcome.Ok(Settled(ask.episode, ask.number, option))
    }

    private fun unclear(
        meant: List<Asked>,
        answer: String,
        found: List<Pair<Asked, Int>>,
    ): String {
        if (found.isEmpty()) {
            val labels = meant.flatMap { it.options }.joinToString { "\"${it.label}\"" }
            return "No answer starts with \"$answer\". There are $labels"
        }
        val several = found.joinToString(" or ") { (ask, at) -> "\"${ask.options[at].label}\" in line ${ask.line}" }
        return "\"$answer\" may mean $several. Write more of its words, or read a flag"
    }

    private fun fault(
        ref: SourceRef,
        message: String,
    ) = Outcome.Err(listOf(invalid(ref, message)))

    private companion object {
        val chose = Regex("""(?:^|,)\s*chose\s+""")

        /** The question itself may hold a dot, `CASE · Who had the key?`, so the last one parts it from what he answered. */
        val place = Regex("""e(\d+)\s+(.+)\s+·\s+(.+)""")
    }
}

/** A question of the season as the script asks it. */
private class Asked(
    val episode: Int,
    val number: Int,
    val line: Int,
    def: InteractionDef,
    val open: Boolean,
) {
    val prompt = def.prompt
    val options = def.options

    /** The answers that start like this. One that reads exactly so is meant alone. */
    fun numbers(words: String): List<Int> {
        val exact = options.indices.filter { words in options[it].words() }
        return exact.ifEmpty { options.indices.filter { at -> options[at].words().any { it.startsWith(words) } } }
    }

    private fun OptionDef.words() = listOfNotNull(label, say)
}

private fun LoweredEpisode.asked(): List<Asked> =
    pack.ops.withIndex().mapNotNull { (pc, op) ->
        val def = (op as? Op.Ask)?.let { pack.interactions[it.interaction] } ?: return@mapNotNull null
        Asked(pack.header.episode, op.interaction, sources.refs[pc].line, def, pack.openUntil(pc) != null)
    }

private val Settled.question get() = episode to interaction
