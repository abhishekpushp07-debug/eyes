package studio.script.cli

import studio.kernel.Fold
import studio.kernel.SourceRef
import studio.script.cli.story.Aside
import studio.script.cli.story.ChapterFile
import studio.script.cli.story.ChapterFiles
import studio.script.compiler.Draft
import studio.script.compiler.check.ClueLedger
import studio.script.compiler.check.Guards
import studio.script.compiler.check.RuleResult
import studio.script.compiler.check.TitleRules
import studio.script.compiler.report.Need
import studio.script.compiler.report.NeedState
import studio.script.compiler.report.NeedsTable
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolveDraft
import studio.script.compiler.sem.StoryNote
import studio.script.compiler.sem.Way
import studio.script.model.Vocab
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path

internal const val NOTE_UNREAD = "INTAKE_NOTE"
internal const val PHONE_NAME = "INTAKE_PHONE_NAME"
internal const val WAY_OPEN = "INTAKE_HOW"
internal const val LOCK_OPEN = "INTAKE_LOCK"
internal const val SAME_ALONE = "INTAKE_SAME"

/** A code of the closed list and its place. Nothing that was written in the chapter. */
internal data class Finding(
    val code: String,
    val chapter: Int,
    val line: Int,
)

/** Everything one command knows about chapters that came in: what the check found, what they ask for and what only the writer knows. */
internal class Intake(
    val chapters: List<LooseChapter>,
    val findings: List<Finding>,
    val questions: List<Finding>,
    val needs: List<Need>,
    val brokenRules: List<RuleResult>,
) {
    val unread = findings.filter { it.code.isUnread() }
    val doubtful = findings - unread.toSet()
}

/** A line with such a code says nothing to the compiler. The others are read, yet something in them is wrong. */
private fun String.isUnread() = startsWith("PARSE_") && !startsWith("PARSE_TEXT_") && this != "PARSE_FLAG_LOOKALIKE"

internal fun readIntake(folder: Path): Intake = intakeOf(readChapters(folder), folder, ownWords(folder))

/** [folder] is where the owner keeps the rules beside the chapters. */
internal fun intakeOf(
    sources: List<DraftSource>,
    folder: Path,
    vocab: Vocab,
): Intake {
    val chapters = checkLoose(sources, folder)
    val whole = sources.map { it.whole() }
    val draft = resolveDraft(whole, contacts(whole), vocab)
    val notes = DraftNotes(draft)
    val questions = notes.questions()
    val asked = questions.toSet()
    val found = chapters.flatMap { it.findings() }
    val places = found.map { it.chapter to it.line }.toSet()
    val behind = whole.flatMap { one -> one.problems.map { Finding(it.code.name, one.number, it.ref?.line ?: HEAD) } }
    val more = (behind + notes.findings()).filterNot { (it.chapter to it.line) in places }
    return Intake(
        chapters,
        (found + more).sortedWith(compareBy({ it.chapter }, { it.line })),
        questions,
        NeedsTable.of(draft.source, draft.tree).filterNot { it.isAsked(asked) },
        OwnRules(folder, sources.associate { it.number to it.raw.joinToString("\n") }).broken(draft),
    )
}

/** What lies in the folder and is none of the chapters that were read. */
internal fun Intake.aside(folder: Path): Aside =
    ChapterFiles.aside(folder, chapters.map { ChapterFile(it.number, folder.script(it.number)) })

/** Free words after HOW are a question for the writer, so they are not also a thing that nobody has built. */
private fun Need.isAsked(questions: Set<Finding>) =
    state == NeedState.New && Finding(WAY_OPEN, episode, ref.line) in questions

/** Every phone of a chapter is checked with the chapter's first line. If that one is wrong, once is enough. */
private fun LooseChapter.findings(): List<Finding> {
    val (head, rest) = problems.partition { it.code.isHeaderCode() }
    return (head.take(HEAD) + rest).map { Finding(it.code, number, it.line) }
}

/** The words that open a tool are the title's own. RULES.md names them until there is a title: `Tools: FIND search, CLOCK clock`. */
internal fun ownWords(folder: Path): Vocab {
    val tools = declared(folder, "Tools").associate { it.substringBeforeLast(' ') to it.substringAfterLast(' ') }
    return Vocab(tools = tools, quotedSpeech = true)
}

/** The writer's notes across all chapters: which cannot be used, and which leave something open. */
private class DraftNotes(
    private val draft: Draft,
) {
    private val episodes = draft.tree.episodes

    fun findings(): List<Finding> {
        val strange = phones().map { (it) -> it.chapter to it.line }.toSet()
        return episodes
            .flatMap { one -> one.story.problems.map { finding(NOTE_UNREAD, one, it.ref) } }
            .filterNot { (it.chapter to it.line) in strange }
            .distinct()
    }

    /** Whoever holds a phone does so in every chapter. Once is enough to ask who it is. */
    fun questions(): List<Finding> = phones().distinctBy { (_, name) -> name }.map { it.first } + open() + alone()

    private inline fun <reified N : StoryNote> each(): List<Pair<SeasonEpisode, N>> =
        episodes.flatMap { one -> one.story.notes<N>().map { one to it.note } }

    private fun phones() =
        each<StoryNote.Phone>()
            .filter { (_, note) -> draft.source.cast.resolve(note.who) == null }
            .map { (one, note) -> finding(PHONE_NAME, one, note.ref) to Fold.normalize(note.who) }

    private fun open() =
        each<StoryNote.How>().filter { it.second.way == Way.Other }.map { finding(WAY_OPEN, it.first, it.second.ref) } +
            each<StoryNote.Locked>().filter { it.second.chapter == null }.map {
                finding(
                    LOCK_OPEN,
                    it.first,
                    it.second.ref,
                )
            }

    /** One message met on two phones needs two places. */
    private fun alone() =
        each<StoryNote.Same>()
            .groupBy { (_, note) -> Fold.normalize(note.id) }
            .values
            .mapNotNull { it.singleOrNull() }
            .map { (one, note) -> finding(SAME_ALONE, one, note.ref) }

    private fun finding(
        code: String,
        one: SeasonEpisode,
        ref: SourceRef?,
    ) = Finding(code, one.number, ref?.line ?: HEAD)
}

/** Rules the owner keeps beside the chapters. A rule about a chapter that has not come yet waits for it. */
private class OwnRules(
    private val folder: Path,
    private val raw: Map<Int, String>,
) {
    fun broken(draft: Draft): List<RuleResult> {
        val title = file("rules.toml")?.let { TitleRules.read(it) }
        val rules = title?.getOrNull()?.check(draft.tree, draft.source.manifest, raw).orEmpty()
        val unread =
            if (title != null &&
                title.getOrNull() == null
            ) {
                listOf(RuleResult("rules.input", null, false))
            } else {
                emptyList()
            }
        val clues = file("clues.toml")?.let { ClueLedger.check(raw, it) }.orEmpty()
        val guards = file("guards.toml")?.let { Guards.check(raw, it) }.orEmpty()
        // Nothing is bound yet, so a rule about how much is bound has nothing to say.
        return (rules.filterNot { it.id.startsWith("min-coverage") } + unread + clues + guards)
            .filter { !it.passed && (it.episode == null || it.episode in raw) }
    }

    private fun file(name: String): Path? =
        folder.resolve(name).takeIf { Files.exists(it, NOFOLLOW_LINKS) }?.also {
            require(Files.isRegularFile(it, NOFOLLOW_LINKS))
        }
}
