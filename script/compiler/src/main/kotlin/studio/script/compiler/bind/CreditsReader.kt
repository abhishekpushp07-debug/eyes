package studio.script.compiler.bind

import kotlinx.serialization.Serializable
import studio.kernel.Problem
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.CheckedSeason
import studio.script.compiler.check.MadeTables
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.emit.AssetFile
import studio.script.model.story.Credits
import studio.script.model.story.StoryTable
import studio.script.model.story.Words

/**
 * Who made it, `book/credits.toml`. A line says with `covers` which files below `assets/` it speaks of, and [ours] names those
 * that need no line. A `*` stands for anything.
 */
@Serializable
internal data class CreditBook(
    val section: List<Section>,
    @Words(false) val ours: List<String> = emptyList(),
) {
    @Serializable
    data class Section(
        @Words val title: String,
        val line: List<Line>,
    )

    @Serializable
    data class Line(
        @Words val name: String,
        @Words val role: String? = null,
        @Words val rights: String? = null,
        @Words(false) val covers: List<String> = emptyList(),
    )

    companion object {
        /** `book/credits.toml`. It is never packed as it is written. */
        val TABLE: StoryTable<CreditBook> = StoryTable("credits", serializer())
    }
}

/** From the last evening on every pack holds the roll, in the order of the file. A name that is still missing leaves no gap in it. */
internal fun makeCredits(
    input: SeasonInput,
    into: MadeTables,
) {
    val book = input.books.of(CreditBook.TABLE)?.value ?: return
    val evenings = input.episodes.map { it.pack.header.episode }
    val after = input.endings()?.getOrNull()?.after ?: evenings.max()
    val sections =
        book.section.mapNotNull { section ->
            val named = section.line.filter { it.name.isNotBlank() }
            val lines = named.map { Credits.Line(it.name, it.role, it.rights) }
            if (lines.isEmpty()) null else Credits.Section(section.title, lines)
        }
    evenings.filter { it >= after }.forEach { into.put(it, Credits.TABLE, Credits(sections)) }
}

/**
 * Every one of the [files] has somebody who made it. A draft may have gaps or no book at all, a [release] may not.
 * Only the end of a season shows the names, so for a title without one the missing book stops nothing.
 */
internal fun List<CheckedSeason>.creditProblems(
    files: List<AssetFile>,
    release: Boolean,
): List<Problem> {
    val books = firstOrNull()?.books
    val written = books?.of(CreditBook.TABLE)
    // A book that nobody can read has its own fault.
    val unread = any { season -> season.problems.any { it.ref?.file == FILE } }
    if (written == null && (unread || !release)) return emptyList()
    val book = written?.value ?: CreditBook(emptyList())
    val names = files.map { it.path.removePrefix("assets/") }
    val strict = release && (written != null || books?.of(EndingBook.TABLE) != null)
    return CreditCheck(book, { written?.at(it) ?: SourceRef(FILE, FIRST_LINE) }, names, strict).problems()
}

private const val FILE = "book/credits.toml"
private const val FIRST_LINE = 1

private class CreditCheck(
    private val book: CreditBook,
    private val ref: (String) -> SourceRef,
    private val files: List<String>,
    strict: Boolean,
) {
    private val severity = if (strict) Severity.ERROR else Severity.WARNING

    /** Every pattern with the place where it is written. */
    private val patterns =
        book.ours.mapIndexed { index, text -> "ours[$index]" to text } +
            lines().flatMap { (at, line) -> line.covers.mapIndexed { index, text -> "$at.covers[$index]" to text } }

    private fun lines() =
        book.section.flatMapIndexed { section, own ->
            own.line.mapIndexed { index, line -> "section[$section].line[$index]" to line }
        }

    fun problems(): List<Problem> = unnamed() + idle() + uncovered()

    private fun unnamed() =
        lines().filter { (_, line) -> line.name.isBlank() }.map { (at, line) ->
            gap("$at.name", "The name is still missing" + line.role?.let { ": $it" }.orEmpty())
        }

    private fun idle() =
        patterns.filter { (_, text) -> files.none(pattern(text)::matches) }.map { (at, text) ->
            invalid(ref(at), "No file is called like \"$text\"").copy(severity = Severity.WARNING)
        }

    /** One line for each folder: a hundred voices of one evening are one gap and not a hundred. */
    private fun uncovered(): List<Problem> {
        val known = patterns.map { (_, text) -> pattern(text) }
        val open = files.filter { file -> known.none { it.matches(file) } }.groupBy { it.substringBeforeLast('/', "") }
        return open.map { (folder, own) ->
            val more = if (own.size == ONE) "" else " and ${own.size.dec()} more in $folder"
            gap("section", "Nobody is named for ${own.first()}$more. Let a line cover it, or write it under ours")
        }
    }

    private fun gap(
        at: String,
        message: String,
    ) = invalid(ref(at), message).copy(severity = severity)

    private fun pattern(text: String) = Regex(text.split('*').joinToString(".*", transform = Regex::escape))

    private companion object {
        const val ONE = 1
    }
}
