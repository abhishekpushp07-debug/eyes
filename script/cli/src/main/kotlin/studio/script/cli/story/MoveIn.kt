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
import studio.script.model.SeasonDef
import java.io.IOException
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readLines
import kotlin.io.path.readText
import kotlin.io.path.writeText
import studio.script.compiler.report.Need as Beat

/** Chapters of [folder] on their way into the title at [place]. Only the chapters in [replace] may change one that is there. */
internal class Move(
    val folder: Path,
    val place: Path,
    val replace: Set<Int> = emptySet(),
    val dry: Boolean = false,
)

private const val NONE = 0

/** What the writer's folder held: the numbers of the chapters that were read, and what was left aside. */
internal class Found(
    /** Null while something in the folder is not clear. */
    val chapters: List<Int>? = null,
    val aside: Aside = Aside(NONE, NONE),
    /** The numbers of the chapters that the title has, by the names of their files. A name of her own is on no page. */
    val called: Map<String, Int> = emptyMap(),
) {
    /** By the number of the chapter that comes anew. */
    val versions = sortedMapOf<Int, NewVersion>()
}

/** What the title is made of once its chapters fit. */
internal class Fits(
    val intake: Intake,
    val toMake: List<Need>,
    /** What the compiler wonders about, when no question is about it. */
    val noticed: List<Doubt>,
    /** What the phone can do and no binding says how, so that it plays as plain text. */
    val unbound: List<Beat> = emptyList(),
)

/** One command from the writer's folder to a playable title: read, ask, seal, skeleton, compile, take. */
internal class MoveIn(
    private val move: Move,
    /** Called before each step. A test lets it fail. */
    private val before: (Step) -> Unit = {},
) {
    enum class Step { READ, SEAL, SKELETON, COMPILE, TAKE }

    private val exchange = Exchange(move.place)
    private var found = Found()

    fun run(): Moved =
        exchange.alone {
            exchange.settle()
            try {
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
        val gone = old == null && Skeleton.hasSeasons(move.place)
        if (gone) return ask(listOf(Doubt(Skeleton.GONE, SourceRef(TITLE, FIRST))))
        val files = ChapterFiles.find(move.folder, title.rows().keys - move.replace, move.replace)
        val chapters = files.getOrNull() ?: return refused(files.problemsOrEmpty())
        val called = title.rows().entries.associate { (number, name) -> name to number }
        found = Found(chapters.map { it.number }, ChapterFiles.aside(move.folder, chapters), called)
        if (chapters.isEmpty() && title == null) return refused(listOf(nothing()))
        val unlike = Seal.unlike(move.folder, chapters)
        return if (unlike.isEmpty()) seal(title, chapters) else ask(unlike)
    }

    private fun seal(
        title: TitleSource?,
        chapters: List<ChapterFile>,
    ): Moved {
        before(Step.SEAL)
        val into = exchange.open().resolve("seasons/${title.season()?.id?.value ?: "s1"}")
        into.parent.createDirectories()
        val held = Seal.held(into, title.rows())
        val twice = held.values.filter { it.singleOrNull() == null }
        if (twice.isNotEmpty()) return ask(twice.map { (played, other) -> twice(other, played) })
        // A chapter that the title has under another name keeps that name, and a new one never gets it.
        val taken = held.values.flatten()
        val named = chapters.map { it.copy(name = held[it.number]?.single() ?: it.nameBeside(taken)) }
        for (chapter in named) chapter.version(into)?.let { found.versions[chapter.number] = it }
        val sealed = Seal.take(named, into, move.replace, played = title.rows().values)
        val names = sealed.getOrNull()?.sums?.keys ?: return refused(sealed.problemsOrEmpty())
        val all = held.mapValues { it.value.single() } + named.associate { it.number to it.name }
        val there =
            all.filterValues { it in names }.map { (number, name) ->
                ChapterFile(number, into.resolve(name), name)
            }
        return furnish(title, there.sortedBy { it.number })
    }

    private fun furnish(
        title: TitleSource?,
        all: List<ChapterFile>,
    ): Moved {
        before(Step.SKELETON)
        val trial = exchange.folder
        val season = LooseSeason.read(all, title?.manifest?.vocab ?: ownWords(move.folder))

        fun write(files: Map<String, String>) =
            files.forEach { (path, text) ->
                trial.resolve(path).also { it.parent.createDirectories() }.writeText(text)
            }
        // Without a title the writer may still have begun one of its files. Then it is hers, and gets only what it lacks.
        if (title == null) write(Skeleton.of(season, id()).filterKeys { !trial.resolve(it).exists() })
        (title ?: ManifestReader.read(trial).getOrNull())?.let { write(Skeleton.missing(it, season)) }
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
        if (title != null) {
            found.versions.forEach { (number, version) -> version.saves = saveEffect(title, source, compiled, number) }
        }
        val moved = settled(source, title, season, compiled.problems)
        before(Step.TAKE)
        if (!move.dry && !moved.refused) exchange.take()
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
        // Whose phone it is, People asks better: with a title at hand it knows more names than one evening's chapters do.
        val asked =
            intake.questions
                .filterNot { it.code == PHONE_NAME }
                .map { Doubt(it.code, SourceRef("e${it.chapter}.txt", it.line)) }
        // These two read a chapter without its title, so they do not know what the title calls it.
        val names = season.files.entries.associate { (number, name) -> "e$number.txt" to name }

        fun SourceRef.inTitle() = copy(file = names[file] ?: file)
        val loose = (people.doubts() + asked).map { it.copy(ref = it.ref.inTitle()) }
        // What the season's rules only warn of plays all the same. Still, nobody but the writer can say whether it is meant.
        val warned =
            problems
                .filter { it.severity == Severity.WARNING && it.code !in shown }
                .mapNotNull { problem -> problem.ref?.let { Doubt(problem.code.name, it) } }
        val (open, noticed) = warned.partition { it.code in Questions.rows }
        val own =
            open +
                found.versions.flatMap { (number, version) ->
                    version.slipped(bindings(number), elsewhere(source, number))
                }
        val doubts = loose + own + Skeleton.renamed(source, season) + Skeleton.open(Skeleton.files(exchange.folder))
        val questions = Questions(::line).of(doubts, answered(), answered(Moved.MEANT))
        val look = Emitter.look(source).getOrNull()
        val toMake = look?.needs.orEmpty().filter { need -> need.lacks.any { it in made } }
        val fits = Fits(intake, toMake, noticed.distinct(), look?.unbound.orEmpty())
        return Moved(questions.any { it.ask.stops }, questions, found = found, fits = fits)
    }

    /**
     * Problems the writer can answer are questions. For every other one there is a line to mend. A problem without a line, such
     * as a pack that does not hold together, often comes from one that has a line, so it waits until those are mended.
     */
    private fun refused(problems: List<Problem>): Moved {
        val errors = problems.filter { it.severity == Severity.ERROR }
        if (errors.any { it.code == ProblemCode.IO_PACK_WRITE }) throw IOException("The disk is full or shut")
        val doubts =
            errors
                .filter { it.ref != null }
                .ifEmpty { errors }
                .map { lost(it.ref) ?: Doubt(it.code.name, it.ref ?: SourceRef(TITLE, FIRST)) }
        return ask(doubts.distinct())
    }

    /** Nothing moves in for these. An answer in words does not take one of them away, only the cure does. */
    private fun ask(doubts: List<Doubt>): Moved {
        val (asked, faults) = doubts.partition { it.code in Questions.rows }
        return Moved(refused = true, Questions(::line).of(asked), faults, found)
    }

    private fun ChapterFile.nameBeside(taken: List<String>): String = if (name in taken) "e$number.$STORY" else name

    /** The version of a chapter that replaces the one [season] has, if it is another one. */
    private fun ChapterFile.version(season: Path): NewVersion? {
        val old = season.resolve(name).takeIf { number in move.replace && it.exists() }?.readText()
        val new = file.readText()
        return if (old == null || old == new) null else NewVersion(name, old.lines(), new.lines())
    }

    /**
     * A fault in what is bound to a chapter that was replaced, when it speaks of a line that is gone. Its own bindings are asked
     * first. A file, a row of the book and the bindings of another evening can hang on that line as well.
     */
    private fun lost(ref: SourceRef?): Doubt? {
        val binding = ref?.takeIf { it.file.endsWith(TOML) }?.let(::place)?.readLines() ?: return null
        val own = ref.file.substringAfterLast('/').removeSuffix(BINDING)
        val versions = found.versions.entries.sortedByDescending { (number) -> "e$number" == own }
        // A row that names a line speaks first, in whichever chapter: any other word may stand in a line that is gone by chance.
        return listOf(NewVersion::points, { _: String -> true }).firstNotNullOfOrNull { rows ->
            versions.firstNotNullOfOrNull { it.value.lost(binding, ref.line, rows) }
        }
    }

    private fun bindings(number: Int) = place(SourceRef("e$number$BINDING", FIRST))?.readLines().orEmpty()

    private fun answered(word: String = "") = Questions.answered(move.place, word)

    /** What the other files of the title hang on a line of chapter [number]. */
    private fun elsewhere(
        source: TitleSource,
        number: Int,
    ): List<Bound> {
        val season = checkNotNull(source.season()).id.value
        val files =
            exchange.folder
                .toFile()
                .walk()
                .filter { it.name.endsWith(TOML) && it.name != "e$number$BINDING" }
        return files.flatMap { Bound.of(it.readLines(), season, number) }.toList()
    }

    /** The text a question stands on, wherever its file is by now. */
    private fun line(ref: SourceRef): String? = place(ref)?.readText()?.lines()?.getOrNull(ref.line.dec())

    private fun place(ref: SourceRef): Path? {
        val folder = exchange.folder
        val seasons =
            folder
                .resolve("seasons")
                .toFile()
                .listFiles()
                .orEmpty()
                .map { it.toPath() }
        return (listOf(folder) + seasons).map { it.resolve(ref.file) }.firstOrNull { it.exists() }
    }

    private fun nothing() =
        Problem(ProblemCode.STORY_CHAPTER_UNNAMED, Severity.ERROR, "", SourceRef("the folder", FIRST))

    private fun twice(
        other: String,
        played: String,
    ) = Doubt(ProblemCode.STORY_CHAPTER_TWICE.name, SourceRef(other, FIRST), SourceRef(played, FIRST))

    private fun id() = TitleId(move.place.fileName.toString())

    /** New chapters go into the last season. */
    private fun TitleSource?.season(): SeasonDef? = this?.manifest?.seasons?.last()

    private fun TitleSource?.rows(): Map<Int, String> = season()?.episodes.orEmpty().associate { it.number to it.file }

    private companion object {
        const val TITLE = "title.toml"
        const val BINDING = ".bind.toml"
        const val TOML = ".toml"
        const val STORY = "story"
        const val FIRST = 1
        val made = setOf(Lack.FILE, Lack.STAND_IN)

        /** The page has a table of its own for what is to be made and for what waits for a phase. */
        val shown =
            setOf(ProblemCode.ASSET_MISSING, ProblemCode.STORY_NEED_OPEN, ProblemCode.STORY_NEED_PLANNED)
    }
}
