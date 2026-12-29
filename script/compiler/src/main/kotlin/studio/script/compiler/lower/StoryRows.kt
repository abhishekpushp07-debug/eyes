package studio.script.compiler.lower

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.StoryNames
import studio.script.compiler.bind.StoryReader
import studio.script.compiler.bind.StoryToml
import studio.script.compiler.bind.invalid
import studio.script.model.ir.Op
import studio.script.model.story.EpisodeTable
import studio.script.model.story.StoryLine
import studio.script.model.story.TableUse

/** An entry of a story table and the line the writer wrote it on. */
public class Bound<T> internal constructor(
    public val value: T,
    public val ref: SourceRef,
)

/** The story tables of one episode as the checks read them. The pack holds the same rows without the writer's own fields. */
public class StoryRows internal constructor(
    private val rows: Map<EpisodeTable<*>, List<Bound<*>>> = emptyMap(),
    internal val rules: Map<String, JsonObject> = emptyMap(),
    internal val pictures: Map<String, JsonObject> = emptyMap(),
) {
    @Suppress("UNCHECKED_CAST") // StoryRowReader files each row under the table whose type decoded it.
    public fun <T : Any> of(table: EpisodeTable<T>): List<Bound<T>> = rows[table].orEmpty() as List<Bound<T>>
}

/** Turns the words a writer points with into the instruction that plays them. */
internal class ScriptLines(
    private val anchors: Anchors,
    ops: List<Op>,
    refs: List<SourceRef>,
) {
    // A change of place carries the reference of the line behind it. The line itself is what the writer means.
    private val played =
        refs.indices
            .filter { ops[it] !is Op.Enter }
            .reversed()
            .associateBy { refs[it] }

    fun at(
        words: String,
        ref: SourceRef,
    ): Outcome<StoryLine> =
        anchors.at(words, ref).flatMap { item ->
            val pc = played[item.ref]
            if (pc == null) {
                Outcome.Err(listOf(invalid(ref, "This line is never played")))
            } else {
                Outcome.Ok(StoryLine(anchors.episode.number, pc))
            }
        }
}

internal class StoryRowReader(
    private val toml: StoryToml,
    names: StoryNames,
    lines: ScriptLines,
) {
    private val reader = StoryReader(names, { SourceRef(toml.file, toml.source.line(it)) }, lines::at)

    fun read(): Outcome<StoryRows> {
        val rows = mutableMapOf<EpisodeTable<*>, List<Bound<*>>>()
        val packed = mutableMapOf<EpisodeTable<*>, JsonObject>()
        for (table in toml.tables.episode) {
            val source = toml.source.data[table.name] as? JsonArray ?: continue
            read(table, source, rows, packed)
        }
        if (reader.problems.isNotEmpty()) return Outcome.Err(reader.problems)
        return Outcome.Ok(StoryRows(rows, packed.of(TableUse.RULE), packed.of(TableUse.PICTURE)))
    }

    private fun <T : Any> read(
        table: EpisodeTable<T>,
        source: JsonArray,
        rows: MutableMap<EpisodeTable<*>, List<Bound<*>>>,
        packed: MutableMap<EpisodeTable<*>, JsonObject>,
    ) {
        val ids = mutableSetOf<Any?>()
        val entries =
            source.mapIndexedNotNull { index, element ->
                val path = "${table.name}[$index]"
                val ref = SourceRef(toml.file, toml.source.line(path))
                val id = (element as? JsonObject)?.get("id")
                if (id != null && !ids.add(id)) reader.problems.add(duplicate(table.name, ref))
                reader.read(table.row, element, path)?.let { it to ref }
            }
        rows[table] = entries.map { (entry, ref) -> Bound(entry.value, ref) }
        packed[table] = table.pack(entries.map { (entry) -> entry.packed.jsonObject })
    }

    private fun duplicate(
        table: String,
        ref: SourceRef,
    ): Problem = invalid(ref, "Two rows of $table have the same id", ProblemCode.BIND_DUPLICATE_KEY)

    private fun Map<EpisodeTable<*>, JsonObject>.of(use: TableUse) =
        filterKeys { it.use == use }.mapKeys { it.key.name }
}
