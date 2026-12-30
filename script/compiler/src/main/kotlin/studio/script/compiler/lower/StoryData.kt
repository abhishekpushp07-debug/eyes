package studio.script.compiler.lower

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.SourceRef
import studio.script.compiler.bind.ScriptWords
import studio.script.compiler.bind.StoryNames
import studio.script.compiler.bind.StoryReader
import studio.script.compiler.bind.StoryToml
import studio.script.compiler.bind.WriterTable
import studio.script.compiler.bind.decodeAt
import studio.script.compiler.bind.invalid
import studio.script.compiler.read.TomlSource
import studio.script.model.story.StoryTable

/** One table as the writer wrote it, and where each of its rows stands. */
public class Written<T> internal constructor(
    public val value: T,
    private val file: String,
    private val source: TomlSource,
) {
    /**
     * The line of a row or of one key, by the names of the type: `at("walls[2]")`, `at("walls[2].id")`.
     * What nobody wrote stands where its row does.
     */
    public fun at(path: String): SourceRef {
        val places = generateSequence(path) { it.substringBeforeLast('.', "").ifEmpty { null } }
        return SourceRef(file, source.line(places.firstOrNull { it in source.lines } ?: path))
    }
}

/**
 * The tables of one episode, or of the whole title, as the checks read them: with the writer's own fields and the line of
 * every row. The pack holds the same tables without either.
 */
public class StoryData internal constructor(
    internal val written: Map<StoryTable<*>, Written<*>> = emptyMap(),
    internal val packed: Map<String, JsonObject> = emptyMap(),
    internal val pictures: Map<String, JsonObject> = emptyMap(),
) {
    /** Null when the writer wrote nothing for this table. */
    @Suppress("UNCHECKED_CAST") // StoryDataReader files each table under the one whose type decoded it.
    public fun <T : Any> of(table: StoryTable<T>): Written<T>? = written[table] as Written<T>?

    /** With one that a phase worked out. It may not hide another of the same name. */
    internal fun <T : Any> with(
        table: StoryTable<T>,
        value: T,
    ): StoryData {
        check(table.name !in packed && table.name !in pictures) { "The table ${table.name} is there already" }
        val row = table.name to table.encode(value)
        return if (table.picture) {
            StoryData(
                written,
                packed,
                pictures + row,
            )
        } else {
            StoryData(written, packed + row, pictures)
        }
    }
}

/** Collects tables from any number of files. One fault anywhere and there is no result. */
internal class StoryDataReader(
    private val names: StoryNames,
    private val words: ScriptWords,
    private val ofTitle: Boolean = false,
) {
    private val tables = mutableMapOf<StoryTable<*>, Written<*>>()
    private val packed = mutableMapOf<String, JsonObject>()
    private val pictures = mutableMapOf<String, JsonObject>()
    val problems: MutableList<Problem> = mutableListOf()

    /** The blocks of a binding file. Older blocks in it are not for us. */
    fun episode(toml: StoryToml) {
        for (table in toml.tables.episode) {
            val (data, path) = table.written(toml.source.data) ?: continue
            read(table, toml.file, toml.source, data, path)
        }
    }

    @Suppress("LongParameterList")
    fun <T : Any> read(
        table: WriterTable<T>,
        file: String,
        source: TomlSource,
        data: JsonElement = source.data,
        path: String = "",
    ) {
        val reader = StoryReader(names, words) { SourceRef(file, source.line(it)) }
        val value = reader.read(table.table.format, data, path)
        problems.addAll(reader.problems)
        if (value == null) return
        tables[table.table] = Written(value, file, source)
        if (!table.packed) return
        val pack = table.table.encode(value)
        val alone = decodeAt(table.table.format, pack, "").fault
        if (alone != null) {
            val message = "A rule of this table needs a field that never reaches the player: ${alone.second}"
            problems.add(invalid(SourceRef(file, source.line(alone.first)), message))
            return
        }
        // A title has no saves to protect, so it keeps all its tables in one place.
        (if (table.table.picture && !ofTitle) pictures else packed)[table.table.name] = pack
    }

    fun result(): Outcome<StoryData> =
        if (problems.isEmpty()) Outcome.Ok(StoryData(tables, packed, pictures)) else Outcome.Err(problems)
}
