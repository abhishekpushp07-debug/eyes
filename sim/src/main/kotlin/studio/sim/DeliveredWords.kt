package studio.sim

import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Body
import studio.script.model.ir.Op

internal data class SourceReading(
    val source: SourceRef,
    val span: ReadingSpan,
)

/** The caller submits only revealed operations. Rendered pills and captions come from their delivery. */
internal class DeliveredWords(
    private val episode: LoweredEpisode,
) {
    private val pack = episode.pack

    fun delivered(
        index: Int,
        rendered: String? = null,
    ): SourceReading? {
        val op = pack.ops[index]
        val span =
            when (op) {
                is Op.Say -> message(op, rendered)
                is Op.Narrate -> count(ReadingKind.NARRATION, op.beats)
                is Op.Scene -> count(ReadingKind.NARRATION, op.beats)
                is Op.Sys -> rendered?.let { count(ReadingKind.PILL, listOf(it)) }
                is Op.Ask -> count(ReadingKind.PROMPT, listOf(pack.interactions[op.interaction].prompt))
                else -> null
            }
        return span?.let { SourceReading(episode.sources.refs[index], it) }
    }

    fun selected(
        index: Int,
        option: Int,
    ): SourceReading {
        val ask = pack.ops[index] as Op.Ask
        val label = pack.interactions[ask.interaction].options[option].label
        return SourceReading(episode.sources.refs[index], count(ReadingKind.LABEL, listOf(label), true))
    }

    fun outcome(
        index: Int,
        rendered: String,
    ): SourceReading {
        require(pack.ops[index] is Op.Ask)
        return SourceReading(episode.sources.refs[index], count(ReadingKind.OUTCOME, listOf(rendered), true))
    }

    private fun message(
        op: Op.Say,
        rendered: String?,
    ): ReadingSpan? {
        val text = rendered ?: (op.body as? Body.Text)?.text ?: return null
        return count(ReadingKind.MESSAGE, listOf(text))
    }

    private fun count(
        kind: ReadingKind,
        texts: List<String>,
        selected: Boolean = false,
    ): ReadingSpan = ReadingSpan(kind, texts.sumOf(::countWords), delivered = true, selected = selected)
}

/** Matches the compiler's Stats and the writer's Unicode split rule, including NEXT LINE. */
internal fun countWords(text: String): Int {
    var count = ZERO
    var inWord = false
    for (character in text) {
        val word = !(character.isWhitespace() || character == '\u0085')
        if (word && !inWord) count++
        inWord = word
    }
    return count
}

internal fun Body.readable(): String =
    when (this) {
        is Body.Text -> text
        is Body.Doc -> name
        is Body.Media -> listOfNotNull(caption, transcript).joinToString(" ")
        is Body.Forward -> what
    }

private const val ZERO = 0
