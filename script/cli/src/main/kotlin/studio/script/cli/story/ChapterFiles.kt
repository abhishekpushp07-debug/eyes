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

/** A chapter of the writer's folder, under the number its own first line gives it. */
internal data class ChapterFile(
    val number: Int,
    val file: Path,
) {
    val name: String get() = "e$number.txt"
}

/** Finds the chapters however they are called. What a file is called may be a word of the story, so nobody repeats it. */
internal object ChapterFiles {
    private val scripts = setOf("txt", "story")
    private val header = Regex("""= EP ([0-9]{1,3})(?![0-9]).*""")
    private val numbered =
        listOf(
            Regex("""(?<![a-z])(?:episode|chapter|ep|ch|e)[ _.-]*0*([0-9]{1,3})(?![0-9])""", RegexOption.IGNORE_CASE),
            Regex("""^0*([0-9]{1,3})(?![0-9])"""),
        )

    /** All of them in order, or a question for each thing that is not clear. [known] are the chapters the title has already. */
    fun find(
        folder: Path,
        known: Set<Int> = emptySet(),
    ): Outcome<List<ChapterFile>> {
        val papers = files(folder).map { Paper(it, it.header(), it.numberInName()) }
        // A file with neither a number nor a first line of its own is a note of the writer, and none of our business.
        val chapters = papers.filter { it.said != null || it.called != null }
        val questions = chapters.mapNotNull(::unclear) + twice(chapters) + gaps(chapters, known)
        if (questions.isNotEmpty()) return Outcome.Err(questions)
        return Outcome.Ok(chapters.mapNotNull { it.chapter() }.sortedBy { it.number })
    }

    private class Paper(
        val file: Path,
        val said: Int?,
        val called: Int?,
    ) {
        val number: Int? get() = said ?: called

        val shown: String get() = called?.let { "the file called $it" } ?: "a file without a number in its name"

        fun chapter(): ChapterFile? = said?.let { ChapterFile(it, file) }
    }

    private fun unclear(paper: Paper): Problem? =
        when (paper.said) {
            null -> {
                val message = "Its first line should be '= EP ${paper.called} | name | date | what happens'"
                question(ProblemCode.STORY_CHAPTER_UNNAMED, paper.shown, message)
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
    ): List<Problem> {
        val there = known + chapters.flatMap { listOfNotNull(it.said, it.called) }
        // A file with two numbers has its own question. The higher one may be the slip, and then nothing is missing below it.
        val last = (known + chapters.mapNotNull { it.number }).maxOrNull() ?: ONE
        return ((ONE..last) - there).map {
            question(ProblemCode.STORY_CHAPTER_GAP, "the folder", "Chapter $it is not there. Is it still to come?")
        }
    }

    /** Beside each other, or each in a folder of its own name as the drafts lie: `e01/e01.txt`. */
    private fun files(folder: Path): List<Path> =
        folder.listDirectoryEntries().sorted().mapNotNull { entry ->
            when {
                entry.name.startsWith('.') -> null
                Files.isRegularFile(entry, NOFOLLOW_LINKS) -> entry.takeIf { it.extension.lowercase() in scripts }
                Files.isDirectory(entry, NOFOLLOW_LINKS) -> entry.resolve("${entry.name}.txt").takeIf { it.isPlain() }
                else -> null
            }
        }

    private fun Path.isPlain() = Files.isRegularFile(this, NOFOLLOW_LINKS)

    private fun Path.header(): Int? {
        val first =
            readBytes()
                .decodeToString()
                .removePrefix("\uFEFF")
                .lineSequence()
                .firstOrNull { it.isNotBlank() }
        return first?.let(header::matchEntire)?.number()
    }

    private fun Path.numberInName(): Int? = numbered.firstNotNullOfOrNull { it.find(nameWithoutExtension) }?.number()

    private fun MatchResult.number() = groupValues.last().toInt()

    private const val ONE = 1

    private fun question(
        code: ProblemCode,
        file: String,
        message: String,
    ) = Problem(code, Severity.ERROR, message, SourceRef(file, ONE))
}
