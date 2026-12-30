package studio.script.compiler.bind

import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import studio.script.compiler.bind.story.examRows
import studio.script.compiler.bind.story.lockRows
import studio.script.compiler.bind.story.photoRows
import studio.script.compiler.check.MadeTables
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.film.FilmRows
import studio.script.compiler.film.WallRows
import studio.script.compiler.paper.writtenPapers
import studio.script.compiler.read.TomlSource
import studio.script.model.StreamTable
import studio.script.model.ir.PackHeader
import studio.script.model.story.BenchRows
import studio.script.model.story.Clauses
import studio.script.model.story.EditTable
import studio.script.model.story.EpisodeStandard
import studio.script.model.story.Excerpts
import studio.script.model.story.LedgerBook
import studio.script.model.story.PhonesTable
import studio.script.model.story.PlaceRows
import studio.script.model.story.SealBook
import studio.script.model.story.Sittings
import studio.script.model.story.SocialTable
import studio.script.model.story.StoryTable
import studio.script.model.story.SuspectBook
import studio.script.model.story.ThreadBook
import studio.script.model.story.WatchBook

/**
 * A table the writer fills. Not [packed] is one that is only checked, or that a `TableMaker` turns into something else.
 *
 * Whoever opens the title's pack reads it before the first evening. A file of the whole title that says anything about a
 * later one therefore has a [part]: what of it the pack of one episode may hold, or null for nothing. The title gets none.
 */
internal class WriterTable<T : Any>(
    val table: StoryTable<T>,
    packed: Boolean = true,
    private val part: ((all: T, episode: PackHeader) -> T?)? = null,
) {
    val packed: Boolean = packed && part == null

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

    /** Gives each episode what it may hold of the file. */
    fun share(
        input: SeasonInput,
        into: MadeTables,
    ) {
        val all = input.books.of(table)?.value ?: return
        for (header in input.episodes.map { it.pack.header }) {
            part?.invoke(all, header)?.let { into.put(header.episode, table, it) }
        }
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
 * Write the type with its package in the row, as 52 does: two phases that both add an import meet in the same lines.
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
                WriterTable(examRows),
                WriterTable(lockRows),
                // 59
                WriterTable(writtenPapers),
                // 61
                // 62
                WriterTable(BenchRows.TABLE, packed = false),
                // 63
                WriterTable(SocialTable.TABLE, packed = false),
                WriterTable(StreamTable.TABLE, packed = false),
                WriterTable(EditTable.TABLE),
                WriterTable(Laters, packed = false),
                // 64
                // 65
                WriterTable(FieldSpecs.TABLE, packed = false),
                // 67
                // 68
                WriterTable(PlaceRows.TABLE, packed = false),
                // 70
                WriterTable(Sittings.TABLE),
                // 71
                WriterTable(Clauses.TABLE),
                WriterTable(studio.script.model.story.Speeches.TABLE),
                WriterTable(studio.script.model.story.QuoteTable.TABLE),
                // 72
                // 73
            )

        /** For the whole title, `book/<name>.toml`. */
        private val books =
            listOf<WriterTable<*>>(
                // 52: read before the scripts, see PhoneCast
                WriterTable(studio.script.model.story.PhonesTable.TABLE, packed = false),
                // 53
                WriterTable(WatchBook.TABLE, packed = false),
                // 54
                // 55
                WriterTable(studio.script.model.story.NeedBook.TABLE, packed = false),
                WriterTable(EpisodeStandard.TABLE), // 56
                // 57
                // 58
                // 59
                // 61
                WriterTable(LedgerBook.TABLE, packed = false),
                // 62
                // 63
                WriterTable(Excerpts.TABLE),
                // 64
                // 65
                // 67
                // 68
                // 69
                WriterTable(LookRows.TABLE, packed = false),
                // 70
                // 71
                // 72
                WriterTable(SealBook.TABLE, packed = false),
                WriterTable(ThreadBook.TABLE, packed = false),
                WriterTable(SuspectBook.TABLE, packed = false),
                // 73
                WriterTable(EndingBook.TABLE, packed = false),
                WriterTable(CreditBook.TABLE, packed = false),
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
