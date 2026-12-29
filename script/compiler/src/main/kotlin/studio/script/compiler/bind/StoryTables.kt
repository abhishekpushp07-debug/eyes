package studio.script.compiler.bind

import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import studio.script.compiler.bind.story.photoRows
import studio.script.compiler.film.FilmRows
import studio.script.compiler.film.WallRows
import studio.script.compiler.read.TomlSource
import studio.script.model.story.EpisodeStandard
import studio.script.model.story.PhonesTable
import studio.script.model.story.Sittings
import studio.script.model.story.StoryTable

/** A table the writer fills. Not [packed] is one that is only checked, or that a `TableMaker` turns into something else. */
internal class WriterTable<T : Any>(
    val table: StoryTable<T>,
    val packed: Boolean = true,
) {
    /** A type that is a map of its rows has no names of its own, so it stands under the name of the table. */
    val map: Boolean = table.format.descriptor.kind == StructureKind.MAP

    /** What stands at the top of a binding file: the fields of the type. */
    val keys: Set<String> =
        if (map) {
            setOf(table.name)
        } else {
            table.format.descriptor.elementNames
                .toSet()
        }

    /** The part of a binding file that belongs to this table, and the path to it. Null when the writer wrote none. */
    fun written(data: JsonObject): Pair<JsonElement, String>? {
        if (map) return data[table.name]?.let { it to table.name }
        return JsonObject(data.filterKeys(keys::contains)).takeIf { it.isNotEmpty() }?.let { it to "" }
    }
}

/**
 * Every table a writer can fill beside the script. A phase adds its one line under its own number and nothing else: the
 * type of the table already says what the TOML may hold. Its keys are explained to the writer in `docs/bindings/<name>.md`.
 */
internal class StoryTables(
    val episode: List<WriterTable<*>>,
    val title: List<WriterTable<*>>,
) {
    val keys: Set<String> = episode.flatMapTo(mutableSetOf()) { it.keys }

    companion object {
        /** In `eNN.bind.toml`, beside the older blocks. */
        private val rows =
            listOf<WriterTable<*>>(
                // 52
                // 53
                // 54
                WriterTable(FilmRows.TABLE, packed = false),
                WriterTable(WallRows.TABLE, packed = false),
                // 57
                // 58
                WriterTable(photoRows),
                // 59
                // 61
                // 62
                // 63
                // 64
                // 65
                // 67
                // 68
                // 70
                WriterTable(Sittings.TABLE),
                // 71
                // 72
                // 73
            )

        /** For the whole title, `book/<name>.toml`. */
        private val books =
            listOf<WriterTable<*>>(
                WriterTable(PhonesTable.TABLE, packed = false), // 52: read before the scripts, see PhoneCast
                // 53
                // 54
                WriterTable(EpisodeStandard.TABLE), // 56
                // 57
                // 58
                // 59
                // 61
                // 62
                // 63
                // 64
                // 65
                // 67
                // 68
                // 70
                // 71
                // 72
                // 73
            )

        val all = StoryTables(rows, books)
    }
}

/** The part of a binding file that only the types of its tables can read, once every line of the script has its number. */
internal class StoryToml(
    val file: String,
    val source: TomlSource,
    val tables: StoryTables,
)
