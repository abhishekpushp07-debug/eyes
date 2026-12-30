package studio.script.cli.story

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.TitleId
import studio.script.cli.DraftSource
import studio.script.cli.Intake
import studio.script.cli.PHONE_NAME
import studio.script.cli.intakeOf
import studio.script.cli.ownWords
import studio.script.compiler.Compiler
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.Lack
import studio.script.compiler.emit.Need
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.ManifestRules
import studio.script.compiler.read.TitleSource
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readLines
import kotlin.io.path.readText
import kotlin.io.path.writeText

/** Chapters of [folder] on their way into the title at [place]. Only the chapters in [replace] may change one that is there. */
internal class Move(
    val folder: Path,
    val place: Path,
    val replace: Set<Int> = emptySet(),
    val dry: Boolean = false,
)

/** What came of it. The title lies in its place, unless [stopped] or on a dry run; then nothing at all has changed. */
internal class Moved(
    val questions: List<Question> = emptyList(),
    val faults: List<Doubt> = emptyList(),
    val intake: Intake? = null,
    val toMake: List<Need> = emptyList(),
    val versions: List<NewVersion> = emptyList(),
) {
    val stopped: Boolean get() = faults.isNotEmpty() || questions.any { it.ask.stops }
}

/** One command from the writer's folder to a playable title: read, ask, seal, skeleton, compile, take. */
internal class MoveIn(
    private val move: Move,
    /** Called before each step. A test lets it fail. */
    private val before: (Step) -> Unit = {},
) {
    enum class Step { READ, SEAL, SKELETON, COMPILE, TAKE }

    private val exchange = Exchange(move.place)
    private var versions = emptyList<NewVersion>()

    fun run(): Moved {
        exchange.settle()
        return try {
            read()
        } finally {
            exchange.drop()
        }
    }

    private fun read(): Moved {
        before(Step.READ)
        val old = if (move.place.resolve(TITLE).exists()) ManifestReader.read(move.place) else null
        val title = old?.getOrNull()
        if (old != null && title == null) return refused(old.problemsOrEmpty())
        val known =
            title
                ?.manifest
                ?.seasons
                ?.last()
                ?.episodes
                .orEmpty()
                .map { it.number }
        val found = ChapterFiles.find(move.folder, known.toSet())
        val chapters = found.getOrNull() ?: return refused(found.problemsOrEmpty())
        if (chapters.isEmpty() && title == null) return refused(listOf(nothing()))
        return seal(title, chapters)
    }

    private fun seal(
        title: TitleSource?,
        chapters: List<ChapterFile>,
    ): Moved {
        before(Step.SEAL)
        val season =
            title
                ?.manifest
                ?.seasons
                ?.last()
                ?.id
                ?.value ?: "s1"
        val into = exchange.open().resolve("seasons/$season")
        into.parent.createDirectories()
        versions = chapters.mapNotNull { it.version(into) }
        val sealed = Seal.take(chapters, into, move.replace)
        val names = sealed.getOrNull()?.sums?.keys ?: return refused(sealed.problemsOrEmpty())
        val all = names.map { ChapterFile(it.filter(Char::isDigit).toInt(), into.resolve(it)) }.sortedBy { it.number }
        return furnish(title, all)
    }

    private fun furnish(
        title: TitleSource?,
        all: List<ChapterFile>,
    ): Moved {
        before(Step.SKELETON)
        val trial = exchange.folder
        val season = LooseSeason.read(all, title?.manifest?.vocab ?: ownWords(move.folder))
        val files = title?.let { Skeleton.missing(it, season) } ?: Skeleton.of(season, id())
        for ((path, text) in files) trial.resolve(path).also { it.parent.createDirectories() }.writeText(text)
        before(Step.COMPILE)
        val read = ManifestReader.read(trial).flatMap(ManifestRules::validate)
        val source = read.getOrNull() ?: return refused(read.problemsOrEmpty())
        return compile(source, title, season)
    }

    private fun compile(
        source: TitleSource,
        title: TitleSource?,
        season: LooseSeason,
    ): Moved {
        val compiled = Compiler.compile(source)
        if (compiled.problems.any { it.severity == Severity.ERROR }) return refused(compiled.problems)
        if (title != null) versions.forEach { it.saves = saveEffect(title, source, compiled, it.name) }
        val moved = settled(source, title, season, compiled.problems)
        before(Step.TAKE)
        if (!move.dry) exchange.take()
        return moved
    }

    private fun settled(
        source: TitleSource,
        title: TitleSource?,
        season: LooseSeason,
        problems: List<Problem>,
    ): Moved {
        val people =
            title?.let { People(season.chapters, season.vocab, it.written) } ?: People(season.chapters, season.vocab)
        val intake = intakeOf(season.sources, move.folder, season.vocab)
        val open = Skeleton.open(Skeleton.files(exchange.folder))
        // Whose phone it is, People asks better: with a title at hand it knows more names than one evening's chapters do.
        val asked =
            intake.questions
                .filterNot {
                    it.code == PHONE_NAME
                }.map { Doubt(it.code, SourceRef("e${it.chapter}.txt", it.line)) }
        // What the season's rules only warn of plays all the same. Still, nobody but the writer can say whether it is meant.
        val warned =
            problems
                .filter { it.severity == Severity.WARNING && it.code.name in Questions.rows }
                .mapNotNull { problem -> problem.ref?.let { Doubt(problem.code.name, it) } }
        val lacking =
            Emitter
                .look(source)
                .getOrNull()
                ?.needs
                .orEmpty()
                .filter { need -> need.lacks.any { it in made } }
        return Moved(ask(people.doubts() + asked + warned + open), emptyList(), intake, lacking, versions)
    }

    /**
     * Problems the writer can answer are questions. For every other one there is a line to mend. A problem without a line, such
     * as a pack that does not hold together, often comes from one that has a line, so it waits until those are mended.
     */
    private fun refused(problems: List<Problem>): Moved {
        val errors = problems.filter { it.severity == Severity.ERROR }
        val doubts =
            errors
                .filter { it.ref != null }
                .ifEmpty { errors }
                .map { lost(it.ref) ?: Doubt(it.code.name, it.ref ?: SourceRef(TITLE, FIRST)) }
                .distinct()
        val (asked, faults) = doubts.partition { it.code in Questions.rows }
        return Moved(questions = ask(asked), faults = faults, versions = versions)
    }

    /** The version of a chapter that replaces the one [season] has, if it is another one. */
    private fun ChapterFile.version(season: Path): NewVersion? {
        val old = season.resolve(name).takeIf { number in move.replace && it.exists() }?.readText()
        val new = file.readText()
        return if (old == null || old == new) null else NewVersion(name, old.lines(), new.lines())
    }

    /** A fault in the bindings of a chapter that was replaced, when it speaks of a line that is gone. */
    private fun lost(ref: SourceRef?): Doubt? {
        val chapter =
            ref
                ?.file
                ?.substringAfterLast('/')
                ?.takeIf { it.endsWith(BINDING) }
                ?.removeSuffix(BINDING)
        val version = versions.find { it.name.substringBefore('.') == chapter }
        val binding = ref?.let(::place)?.readLines()
        return if (version == null || binding == null) null else version.lost(binding, ref.line)
    }

    private fun ask(doubts: List<Doubt>): List<Question> = Questions(::line).of(doubts, Questions.answered(move.place))

    /** The text a question stands on, wherever its file is by now. */
    private fun line(ref: SourceRef): String? = place(ref)?.readLines()?.getOrNull(ref.line.dec())

    private fun place(ref: SourceRef): Path? {
        val folder = exchange.folder
        val seasons =
            folder
                .resolve(
                    "seasons",
                ).takeIf { it.exists() }
                ?.toFile()
                ?.listFiles()
                .orEmpty()
                .map { it.toPath() }
        return (listOf(folder) + seasons).map { it.resolve(ref.file) }.firstOrNull { it.exists() }
    }

    private fun nothing() =
        Problem(ProblemCode.STORY_CHAPTER_UNNAMED, Severity.ERROR, "", SourceRef("the folder", FIRST))

    private fun id() = TitleId(move.place.fileName.toString())

    private companion object {
        const val TITLE = "title.toml"
        const val BINDING = ".bind.toml"
        const val FIRST = 1
        val made = setOf(Lack.FILE, Lack.STAND_IN)
    }
}
