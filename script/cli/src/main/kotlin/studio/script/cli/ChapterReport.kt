package studio.script.cli

import studio.kernel.ProblemCode
import studio.script.cli.story.Questions
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/** The only output boundary for loose checks. Even parser and file exceptions can contain chapter text. */
internal fun runLoose(
    args: Args,
    root: Path,
    output: PrintStream,
): Int =
    runCatching {
        val folder = root.draftFolder(args.operands.single())
        val chapters = checkLoose(folder)
        val markdown = chapterReport(chapters)
        val target = args.out
        if (target == null) {
            output.print(markdown)
        } else {
            publish(folder, root.resolve(target).toAbsolutePath().normalize(), markdown)
            output.appendLine(summary(chapters))
        }
        SUCCESS
    }.getOrElse {
        output.appendLine("Chapter check failed.")
        CONTENT_ERROR
    }

/** A folder of chapters, never through a link and never one that is kept private. */
internal fun Path.draftFolder(name: String): Path {
    val folder = resolve(name).toAbsolutePath().normalize()
    require(folder == folder.toRealPath() && folder.isOpen())
    return folder
}

private fun Path.isOpen() = none { it.toString().equals("builders", ignoreCase = true) }

internal fun publish(
    folder: Path,
    file: Path,
    text: String,
) {
    val parent = requireNotNull(file.parent)
    require(parent.isOpen())
    require(!file.startsWith(folder) || parent == folder)
    require(!Files.exists(file, NOFOLLOW_LINKS) || Files.isRegularFile(file, NOFOLLOW_LINKS))
    require(parent == parent.toRealPath())
    val temp = Files.createTempFile(parent, "chapter-check-", ".tmp")
    try {
        Files.writeString(temp, text)
        Files.move(temp, file, ATOMIC_MOVE, REPLACE_EXISTING)
    } finally {
        Files.deleteIfExists(temp)
    }
}

private fun summary(chapters: List<LooseChapter>): String =
    "${chapters.size} chapters, ${chapters.sumOf { it.problems.size }} problems"

internal fun chapterReport(chapters: List<LooseChapter>): String =
    buildString {
        appendLine("# Chapter check")
        appendLine()
        appendLine(summary(chapters))
        for (chapter in chapters.sortedBy { it.number }) {
            appendLine()
            appendLine("## Chapter ${chapter.number.toString().padStart(CHAPTER_DIGITS, '0')}")
            appendLine()
            counts(chapter.counts)
            appendLine()
            appendLine("| Code | Line | Guidance |")
            appendLine("| --- | ---: | --- |")
            for (problem in chapter.problems.sortedBy { it.line }) {
                val code = knownCode(problem.code)
                val count = if (code == SEARCH_COUNT && problem.found != null) " Found ${problem.found}." else ""
                appendLine("| `$code` | ${problem.line} | ${guidance.getValue(code)}$count |")
            }
        }
    }

private fun StringBuilder.counts(counts: LooseCounts) {
    with(counts) {
        appendLine("| Lines | Messages | Questions | Answers | Flags set | Flags read |")
        appendLine("| ---: | ---: | ---: | ---: | ---: | ---: |")
        appendLine("| $lines | $messages | $questions | $answers | $flagsSet | $flagsRead |")
        appendLine()
        appendLine("| Phone pieces | Pictures | Voice notes | Films | Writer notes |")
        appendLine("| ---: | ---: | ---: | ---: | ---: |")
        appendLine("| $pieces | $pictures | $voiceNotes | $films | $notes |")
    }
}

internal fun knownCode(code: String): String = code.takeIf { it in guidance } ?: UNKNOWN

internal fun adviceOn(code: String): String = guidance.getValue(knownCode(code))

/** What a code without a sentence of its own means to a writer. */
private fun family(code: String): String =
    when (code.substringBefore('_')) {
        "BIND" -> "Something that is bound to the chapters, in a bind.toml or in the folder book, does not fit."
        "ASSET" -> "A picture, a sound or a film is missing, too large or there twice."
        "STORY" -> "A rule of the story is not kept here."
        else -> "The studio stumbled here, not the story. Tell the people who build it."
    }

private const val CHAPTER_DIGITS = 2
private const val UNKNOWN = "CHECK_UNKNOWN"

/** A closed vocabulary. No source path, message or arbitrary code ever becomes report text. */
private val guidance by lazy {
    val row = Regex("""\| `([A-Z_0-9]+)` \| (.*?) \|""")
    val resource = checkNotNull(LooseChapter::class.java.getResourceAsStream("/dsl-diagnostics.md"))
    val fixed =
        resource.bufferedReader().useLines { lines ->
            lines.mapNotNull { row.matchEntire(it)?.destructured?.let { (code, text) -> code to text } }.toMap()
        }
    val own =
        mapOf(
            "ID_INVALID" to "Use a valid identifier.",
            "BIND_DUPLICATE_KEY" to "Give each entry a unique key.",
            "STORY_RULE_FAILED" to "Give the proof question at least two answers.",
            "LOOSE_AWAY_UNCLOSED" to "Close this interval with # AWAY END.",
            "LOOSE_AWAY_UNEXPECTED" to "Open an interval before closing it.",
            "LOOSE_SAME_MISMATCH" to "Use the same time and words for both copies of the message.",
            "LOOSE_SAME_MISSING" to "Give the marker an ID and place it immediately before a message.",
            "LOOSE_THREAD_NEEDED" to "Add an @ heading before sending a message when returning to the phone.",
            "LOOSE_SPEAKER_MISSING" to "Name the speaker before the opening quote in this reply.",
            "LOOSE_FUSE_UNPAIRED" to "Add # IF NO ANSWER before the timed question.",
            "LOOSE_NOTE_BETWEEN" to "Move this note before the question or after its last reply.",
            NOTE_UNREAD to
                "Compare this note with the table of notes in docs/dsl.md. It cannot be read, or stands in the wrong place.",
            UNKNOWN to "Review the indicated line.",
        ) + Questions.rows.mapValues { it.value.words } + fixed
    ProblemCode.entries.associate { it.name to family(it.name) } + own
}
