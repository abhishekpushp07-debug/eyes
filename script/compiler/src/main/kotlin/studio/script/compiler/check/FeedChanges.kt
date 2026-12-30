package studio.script.compiler.check

import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.StoryLine

/**
 * The line [at] takes a message down, or gives it other [words]. When no row names the message it is the last one of
 * its writer, so none of the [later] ones may have come.
 */
internal class Change(
    val at: Fact,
    private val place: String,
    val words: String?,
    val later: List<Fact> = emptyList(),
) {
    fun happens(road: Road): Boolean = at in road.facts && later.none(road.facts::contains)

    /** What the writer reads when this takes the message away, or null when it [stays] what it was in its new words. */
    fun takes(stays: (String) -> Boolean): String? =
        when {
            words == null -> "is deleted before it"
            stays(words) -> null
            else -> "has other words since $place"
        }
}

/** What each message of the season lives through, read as the phone reads it. */
internal class FeedChanges(
    private val input: SeasonInput,
    private val lines: SeasonLines,
    private val places: RoadWords,
) {
    private val all = lines.all(input)
    private val named =
        input.episodes
            .mapNotNull { it.tables.of(EditTable.TABLE) }
            .flatMap { it.value.edit }
            .associate { it.at to it.of }

    /** The changes of a message, in the order of the script. */
    val byMessage: Map<StoryLine, List<Change>> =
        all
            .flatMap { (at, op) -> (op as? Op.Sys)?.let { changes(at, it.event) }.orEmpty() }
            .groupBy({ it.first }, { it.second })

    private fun changes(
        at: StoryLine,
        event: SysEvent,
    ): List<Pair<StoryLine, Change>> {
        val words = event.fields[Edit.WORDS]
        val deletes = event.kind == Edit.DELETED
        if (!deletes && (event.kind != Edit.EDITED || words.isNullOrBlank())) return emptyList()
        val of = named[at]?.let(::listOf) ?: if (deletes) emptyList() else said(at, event)
        return of.mapIndexed { index, line ->
            val later = of.drop(index.inc()).map(StoryLine::passed)
            line to Change(at.passed(), places.place(at.passed()), words.takeUnless { deletes }, later)
        }
    }

    /**
     * What its writer has said on this page so far. A line without a row changes the last of it, so what stands before a
     * message that comes on every road is safe.
     */
    private fun said(
        at: StoryLine,
        event: SysEvent,
    ): List<StoryLine> {
        val page = lines.thread(at) ?: return emptyList()
        val writer = event.fields["who"]?.let { input.source.cast.resolve(it.trim()) }?.id ?: return emptyList()
        val said =
            all
                .takeWhile { it.first != at }
                .filter { (_, op) -> op is Op.Say && op.from == writer && op.body is Body.Text }
                .map { it.first }
                .filter { lines.thread(it) == page }
        return said.drop(said.indexOfLast(::always).coerceAtLeast(said.indices.first))
    }

    private fun always(line: StoryLine) =
        input.episodes
            .first { it.pack.header.episode == line.episode }
            .pack
            .guard(line.pc) == null
}

/** Every operation of the season with its line, in the order of the script. */
internal fun SeasonLines.all(input: SeasonInput): List<Pair<StoryLine, Op>> =
    input.episodes.flatMap { part ->
        part.pack.ops.mapIndexed { pc, op -> line(Fact.Passed(part.pack.header.episode, pc)) to op }
    }
