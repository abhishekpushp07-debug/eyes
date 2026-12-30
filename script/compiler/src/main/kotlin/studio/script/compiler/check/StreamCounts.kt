package studio.script.compiler.check

import studio.kernel.Lexicon
import studio.script.compiler.read.LexiconReader
import studio.script.model.StreamCount
import studio.script.model.StreamDef
import studio.script.model.StreamTable
import studio.script.model.Words
import studio.script.model.ir.Op
import studio.script.model.story.StoryLine

/** Reads out of the words of a broadcast how many watch and what the chat throws in. The phone gets it as numbers and symbols. */
internal object StreamCounts : TableMaker {
    override fun make(
        input: SeasonInput,
        into: MadeTables,
    ) {
        val lines = SeasonLines(input)
        val words = words(input)
        for (episode in input.episodes) {
            val written = episode.tables.of(StreamTable.TABLE)?.value ?: continue
            val streams = written.stream.map { it.copy(counts = it.counts + found(it, lines, words)) }
            into.put(episode.pack.header.episode, StreamTable.TABLE, StreamTable(streams))
        }
    }

    /** What the phone of this title says, in its language and with the words of its own lexicon.toml. */
    fun words(input: SeasonInput): StreamWords {
        val phone = Words.of(input.source.manifest.locale)
        val own = LexiconReader.read(input.source.titleDir).getOrNull() ?: return StreamWords.of(phone)
        return StreamWords.of(Lexicon.layered(phone, own))
    }

    /** A line for which the writer gives the numbers himself is not read. */
    fun read(stream: StreamDef): List<StoryLine> =
        (listOf(stream.open) + stream.captions).filterNot { line -> stream.counts.any { it.at == line } }

    fun found(
        stream: StreamDef,
        lines: SeasonLines,
        words: StreamWords,
    ): List<StreamCount> =
        read(stream).flatMap { line ->
            lines.op(line).numbered().mapNotNull { (beat, text) -> words.count(line, beat, text) }
        }

    private fun StreamWords.count(
        line: StoryLine,
        beat: Int,
        text: String,
    ): StreamCount? =
        StreamCount(line, beat, countIn(text), symbolsIn(text))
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
