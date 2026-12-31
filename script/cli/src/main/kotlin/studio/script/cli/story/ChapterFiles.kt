package studio.script.cli.story

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.nameWithoutExtension
import kotlin.io.path.readBytes

/** A chapter of the writer's folder, under the number its own first line gives it, and the [name] it has in the title. */
internal data class ChapterFile(
    val number: Int,
    val file: Path,
    val name: String = "e$number.txt",
)

/** Whatever is no letter and no digit, what nobody can see among it. */
private const val SIGNS = """[^\p{L}\p{N}]*"""

/** What lies beside the chapters and nobody read. */
internal data class Aside(
    val files: Int,
    val folders: Int,
)

/** Finds the chapters however they are called. What a file is called may be a word of the story, so nobody repeats it. */
internal object ChapterFiles {
    val scripts = setOf("txt", "story")
    private val documents = setOf("", "text", "md", "doc", "docx", "odt", "rtf", "pages")
    private val header = Regex("""= EP ([0-9]{1,3})(?![0-9]).*""")
    private const val NUMBER = """0*([0-9]{1,3})(?![0-9])"""
    private const val WORD = """(?:episode|chapter|ep|ch|e)[ _.-]*$NUMBER"""
    private val numbered = listOf(Regex("(?<![a-z])$WORD", RegexOption.IGNORE_CASE), Regex("^$NUMBER"))
    private val strictly = listOf(Regex("^$WORD", RegexOption.IGNORE_CASE), Regex("^$NUMBER$"))

    /** `Episode 3`, `=EP 3: The gate`, `= PE 3 | The gate`, `3 | The gate | 1 May | He waits.`, and anything with a year in its place. */
    private val nearly =
        listOf(
            "(?:ep|episode|chapter)$SIGNS\\p{N}",
            "=.*\\|",
            "\\p{N}+ *(?:\\|[^|]*){3}",
            "[^|]+\\|[^|]*\\|[^|]*\\p{N}{4} *\\|",
        ).map { Regex("^$SIGNS$it", RegexOption.IGNORE_CASE) }

    /**
     * All of them in order, or a question for each thing that is not clear. [known] are the chapters the title has already,
     * and [due] those that have to be here because she wants them to come anew.
     */
    fun find(
        folder: Path,
        known: Set<Int> = emptySet(),
        due: Set<Int> = emptySet(),
    ): Outcome<List<ChapterFile>> {
        val papers = files(folder).map(::read)
        // A file with neither a number nor a first line of its own is a note of the writer, and none of our business.
        val chapters = papers.filter { it.said != null || it.called != null || it.near }
        val strange = strangers(folder, known + chapters.mapNotNull { it.number })
        val all = chapters + strange
        val questions = all.mapNotNull(::unclear) + twice(chapters) + gaps(all, known, due)
        if (questions.isNotEmpty()) return Outcome.Err(questions)
        return Outcome.Ok(chapters.mapNotNull { it.chapter() }.sortedBy { it.number })
    }

    /** What is in [folder] and is none of its [chapters]. The writer's rules beside them are read too. */
    fun aside(
        folder: Path,
        chapters: List<ChapterFile>,
    ): Aside {
        val taken = chapters.map { it.file }.toSet()
        // A path is a row of paths too, and `+` would add each of its folders.
        val homes = taken.map { it.parent }.toSet().minusElement(folder)
        val beside = homes.plusElement(folder).flatMap { it.listDirectoryEntries() } - taken - homes
        val (folders, files) = beside.filterNot { it.isHidden() || it.name in rules }.partition { it.isFolder() }
        return Aside(files.size, folders.size)
    }

    private val rules = setOf("RULES.md", "rules.toml", "clues.toml", "guards.toml", Seal.SUMS)

    private class Paper(
        val file: Path,
        val said: Int?,
        val called: Int?,
        /** It was meant as a chapter: its first line is nearly one, or nobody can read its letters. */
        val near: Boolean = false,
        private val kind: String = "file",
    ) {
        val number: Int? get() = said ?: called

        val shown: String get() = called?.let { "the $kind called $it" } ?: "a file without a number in its name"

        fun chapter(): ChapterFile? = said?.let { ChapterFile(it, file) }
    }

    private fun unclear(paper: Paper): Problem? =
        when (paper.said) {
            null -> {
                val message = "Its first line should be '= EP number | name | date | what happens', in UTF-8"
                question(ProblemCode.STORY_CHAPTER_UNNAMED, paper.shown, message)
            }

            NONE -> {
                question(
                    ProblemCode.SEMANTIC_EPISODE_SEQUENCE,
                    paper.shown,
                    "Chapters are counted from 1, a prologue too",
                )
            }

            paper.called ?: paper.said -> {
                null
            }

            else -> {
                val message = "Its first line says that it is chapter ${paper.said}. Which of the two is right?"
                question(ProblemCode.STORY_CHAPTER_NUMBER, paper.shown, message)
            }
        }

    private fun twice(chapters: List<Paper>): List<Problem> =
        chapters.filter { it.said != null }.groupBy { it.said }.filterValues { it.size > ONE }.map { (number, same) ->
            val message = "${same.size} files say that they are chapter $number. Which one is it?"
            question(ProblemCode.STORY_CHAPTER_TWICE, same.map { it.shown }.sorted().joinToString(" and "), message)
        }

    private fun gaps(
        chapters: List<Paper>,
        known: Set<Int>,
        due: Set<Int>,
    ): List<Problem> {
        val there = known + chapters.flatMap { listOfNotNull(it.said, it.called) }
        // A file with two numbers has its own question. The higher one may be the slip, and then nothing is missing below it.
        val last = (known + due + chapters.mapNotNull { it.number }).maxOrNull() ?: ONE
        return ((ONE..last) - there).map {
            question(ProblemCode.STORY_CHAPTER_GAP, "the folder", "Chapter $it is not there. Is it still to come?")
        }
    }

    /** Beside each other, or each in a folder of its own name as the drafts lie: `e01/e01.txt`. */
    private fun files(folder: Path): List<Path> =
        folder
            .listDirectoryEntries()
            .sorted()
            .filterNot { it.isHidden() }
            .flatMap { if (it.isFolder()) it.own() else listOf(it) }
            .filter { it.isScript() }

    /** Chapters whose number nobody has yet, saved as a text document or in a folder under another name. */
    private fun strangers(
        folder: Path,
        there: Set<Int>,
    ): List<Paper> =
        folder.listDirectoryEntries().sorted().filterNot { it.isHidden() }.mapNotNull { entry ->
            val chapterly =
                if (entry.isFolder()) entry.scripts().isNotEmpty() else entry.extension.lowercase() in documents
            val number = entry.nameWithoutExtension.takeIf { chapterly }?.number(strictly)
            Paper(entry, null, number, kind = if (entry.isFolder()) "folder" else "file")
                .takeIf { number != null && number !in there }
        }

    private fun read(file: Path): Paper {
        // A link is not followed, so nobody knows what it says.
        val bytes = file.takeIf { Files.isRegularFile(it, NOFOLLOW_LINKS) }?.readBytes()
        val lines =
            bytes
                ?.decodeToString()
                ?.removePrefix("\uFEFF")
                ?.lines()
                .orEmpty()
        val first = lines.firstOrNull { it.isNotBlank() }.orEmpty()
        val near = bytes?.isText() != true || nearly.any { it.containsMatchIn(first) } || lines.any(header::matches)
        return Paper(file, header.matchEntire(first)?.number(), file.nameWithoutExtension.number(numbered), near)
    }

    /** UTF-8, and no other coding that only looks like it. */
    private fun ByteArray.isText(): Boolean =
        NOTHING !in this && runCatching { decodeToString(throwOnInvalidSequence = true) }.isSuccess

    private fun Path.isHidden() = name.startsWith('.')

    private fun Path.isFolder() = Files.isDirectory(this, NOFOLLOW_LINKS)

    private fun Path.isScript() = extension.lowercase() in scripts

    private fun Path.own() = scripts().filter { it.nameWithoutExtension == name }

    private fun Path.scripts() = listDirectoryEntries().filter { it.isScript() && !it.isHidden() }

    private fun String.number(ways: List<Regex>): Int? = ways.firstNotNullOfOrNull { it.find(this) }?.number()

    private fun MatchResult.number() = groupValues.last().toInt()

    private const val NONE = 0
    private const val ONE = 1
    private const val NOTHING: Byte = 0

    private fun question(
        code: ProblemCode,
        file: String,
        message: String,
    ) = Problem(code, Severity.ERROR, message, SourceRef(file, ONE))
}
