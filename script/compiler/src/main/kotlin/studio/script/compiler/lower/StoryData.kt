package studio.script.compiler.lower

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.SourceRef
import studio.script.compiler.bind.ScriptWords
import studio.script.compiler.bind.StoryNames
import studio.script.compiler.bind.StoryReader
import studio.script.compiler.bind.StoryToml
import studio.script.compiler.bind.WriterTable
import studio.script.compiler.read.TomlSource
import studio.script.model.story.StoryTable

/** One table as the writer wrote it, and where each of its rows stands. */
public class Written<T> internal constructor(
    public val value: T,
    private val file: String,
    private val source: TomlSource,
) {
    /** The line of a row or of one key, by the names of the type: `at("walls[2]")`, `at("walls[2].id")`. */
    public fun at(path: String): SourceRef = SourceRef(file, source.line(path))
}

/**
 * The tables of one episode, or of the whole title, as the checks read them: with the writer's own fields and the line of
 * every row. The pack holds the same tables without either.
 */
public class StoryData internal constructor(
    private val tables: Map<StoryTable<*>, Written<*>> = emptyMap(),
    internal val packed: Map<String, JsonObject> = emptyMap(),
    internal val pictures: Map<String, JsonObject> = emptyMap(),
) {
    /** Null when the writer wrote nothing for this table. */
    @Suppress("UNCHECKED_CAST") // StoryDataReader files each table under the one whose type decoded it.
    public fun <T : Any> of(table: StoryTable<T>): Written<T>? = tables[table] as Written<T>?

    /** With one that a phase worked out. It may not hide another of the same name. */
    internal fun <T : Any> with(
        table: StoryTable<T>,
        value: T,
    ): StoryData {
        check(table.name !in packed && table.name !in pictures) { "The table ${table.name} is there already" }
        val row = table.name to table.encode(value)
        return if (table.picture) {
            StoryData(
                tables,
                packed,
                pictures + row,
            )
        } else {
            StoryData(tables, packed + row, pictures)
        }
    }
}

/** Collects tables from any number of files. One fault anywhere and there is no result. */
internal class StoryDataReader(
    private val names: StoryNames,
    private val words: ScriptWords,
) {
    private val tables = mutableMapOf<StoryTable<*>, Written<*>>()
    private val packed = mutableMapOf<String, JsonObject>()
    private val pictures = mutableMapOf<String, JsonObject>()
    val problems: MutableList<Problem> = mutableListOf()

    /** The blocks of a binding file. Older blocks in it are not for us. */
    fun episode(toml: StoryToml) {
        val data = toml.source.data
        for (table in toml.tables.episode) {
            val own = JsonObject(data.filterKeys(table.keys::contains))
            if (own.isEmpty()) continue
            val name = table.table.name
            if (table.map) {
                read(
                    table,
                    toml.file,
                    toml.source,
                    own.getValue(name),
                    name,
                )
            } else {
                read(table, toml.file, toml.source, own)
            }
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
        val entry = reader.read(table.table.format, data, path)
        problems.addAll(reader.problems)
        if (entry == null) return
        tables[table.table] = Written(entry.value, file, source)
        if (!table.packed) return
        val target = if (table.table.picture) pictures else packed
        target[table.table.name] = entry.packed.jsonObject
    }

    fun result(): Outcome<StoryData> =
        if (problems.isEmpty()) Outcome.Ok(StoryData(tables, packed, pictures)) else Outcome.Err(problems)
}
