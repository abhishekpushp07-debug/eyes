package studio.script.compiler.lower

import studio.kernel.Outcome
import studio.kernel.SourceRef
import studio.script.compiler.CheckedSeason
import studio.script.compiler.bind.StoryNames
import studio.script.compiler.bind.WriterTable
import studio.script.compiler.bind.invalid
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.model.nearestKey
import studio.script.model.story.TimelineTable

/** Reads `book/` once for all seasons, when every line of the script has its number. */
internal fun readBooks(
    title: TitleSource,
    seasons: List<CheckedSeason>,
    tables: List<WriterTable<*>>,
): Outcome<StoryData> {
    val data = StoryDataReader(StoryNames(title, seasons.map { it.tree }), TitleLines(seasons), ofTitle = true)
    // The times have a reader of their own, see TimelineStep.
    for ((name, path) in title.book - forTheStudio - TimelineTable.TABLE.name) {
        val file = "book/$name.toml"
        val table = tables.find { it.table.name == name }
        if (table == null) {
            val near = nearestKey(name, tables.map { it.table.name })?.let { " Did you mean '$it'?" }.orEmpty()
            data.problems.add(invalid(SourceRef(file, FIRST), "No phase of the studio reads this file.$near"))
            continue
        }
        val toml = TomlSource.read(path)
        data.problems.addAll(toml.problemsOrEmpty().map { it.copy(ref = it.ref?.copy(file = file)) })
        toml.getOrNull()?.let { data.read(table, file, it) }
    }
    return data.result()
}

private const val FIRST = 1

/** What the writer tells the studio, see docs/questions.md. It is read where it is asked for and never packed. */
private val forTheStudio = setOf("answers")
