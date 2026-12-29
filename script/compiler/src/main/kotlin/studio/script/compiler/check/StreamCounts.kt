package studio.script.compiler.check

import studio.script.model.StreamCount
import studio.script.model.StreamDef
import studio.script.model.StreamTable
import studio.script.model.ir.Op
import studio.script.model.story.StoryLine

/** Reads out of the words of a broadcast how many watch and what the chat throws in. The phone gets it as numbers and symbols. */
internal object StreamCounts : TableMaker {
    private val words = StreamWords()

    override fun make(
        input: SeasonInput,
        into: MadeTables,
    ) {
        val lines = SeasonLines(input)
        for (episode in input.episodes) {
            val written = episode.tables.of(StreamTable.TABLE)?.value ?: continue
            val streams = written.stream.map { it.copy(counts = it.counts + it.found(lines)) }
            into.put(episode.pack.header.episode, StreamTable.TABLE, StreamTable(streams))
        }
    }

    /** A line for which the writer gives the numbers himself is not read. */
    private fun StreamDef.found(lines: SeasonLines): List<StreamCount> =
        (listOf(open) + captions)
            .filterNot { line -> counts.any { it.at == line } }
            .flatMap { line -> lines.op(line).numbered().mapNotNull { (beat, text) -> count(line, beat, text) } }

    private fun count(
        line: StoryLine,
        beat: Int,
        text: String,
    ): StreamCount? =
        StreamCount(line, beat, words.countIn(text), words.symbolsIn(text))
            .takeIf { it.viewers != null || it.reactions != null }
}

/** What stands on the screen at once, by its number. A notice comes as a whole. */
internal fun Op.numbered(): List<Pair<Int, String>> =
    when (this) {
        is Op.Narrate -> beats.mapIndexed { index, text -> index.inc() to text }
        is Op.Sys -> event.fields.values.map { WHOLE to it }
        else -> emptyList()
    }

private const val WHOLE = 1
