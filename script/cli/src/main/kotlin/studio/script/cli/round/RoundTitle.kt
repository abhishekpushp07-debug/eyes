package studio.script.cli.round

import studio.kernel.Hash
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.Severity
import studio.panel.PanelLanguage
import studio.panel.round.RoundStory
import studio.panel.round.StandIn
import studio.script.cli.EpisodeFile
import studio.script.cli.ReleasedTitle
import studio.script.cli.TitleFolder
import studio.script.cli.refuse
import studio.script.cli.releasedThrough
import studio.script.compiler.CompileOptions
import studio.script.compiler.RoundRelease
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.Missing
import studio.script.compiler.emit.Need
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.text.TypedAnswer
import studio.script.compiler.text.typedAnswers
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readBytes

/** The title of a round as it is before it is sealed: compiled, and cut after the last episode. */
internal class RoundTitle private constructor(
    val released: ReleasedTitle,
    /** Everything a player meets in the whole title, with where he meets it first. */
    val met: List<Pair<Need, StandIn>>,
    private val rules: ByteArray,
    private val source: TitleSource,
) {
    val language: PanelLanguage = languageOf(released.folder.pack.manifest.locale)

    /**
     * By this a report says what it was made of. The index holds the digest of every file, so one word is enough. What the
     * writer expects of a season stands in no build, and seasons that were played before he said so prove nothing of it.
     */
    val digest: String by lazy { Hash.sha256(released.folder.index() + rules).hex }

    /**
     * What a release says of this round and a draft lets pass. The list of the things he meets names every picture that
     * lacks something already, so while there is [said] one, files are not named a second time.
     */
    fun refusals(
        story: RoundStory,
        said: Boolean,
    ): List<Problem> =
        staged { stage -> Emitter.emit(source, stage, story.release()).problemsOrEmpty() }
            .filter { it.severity == Severity.ERROR && !(said && it.code == ProblemCode.ASSET_MISSING) }

    /** What a player of [season] types as an answer, by its episode. */
    fun typed(season: Int): List<Pair<Int, TypedAnswer>> =
        EpisodeFile.all(released.folder).filter { it.season == "s$season" }.flatMap { episode ->
            episode.pack.typedAnswers().map { episode.number to it }
        }

    private fun mustBe(title: String) {
        val here = released.folder.pack.manifest.id.value
        if (here != title) refuse("The round is of $title, and this folder holds $here")
    }

    companion object {
        private const val BUILDERS = "builders"
        private const val NONE = 0
        private const val RULES = "rules.toml"

        fun of(
            folder: Path,
            story: RoundStory,
        ): RoundTitle = of(folder, story.slot(), CompileOptions(round = story.end())).also { it.mustBe(story.title) }

        /**
         * As strangers get it: every rule of a release holds, but for the stand-ins the owner has said yes to. A real one
         * that was exchanged since his yes stops it too.
         */
        fun release(
            folder: Path,
            story: RoundStory,
        ): RoundTitle {
            val title = of(folder, story.slot(), story.release())
            title.mustBe(story.title)
            val open = title.open(story).size
            if (open > NONE) refuse("$open things of this round are not ready. `studioc round check` names them")
            return title
        }

        private fun RoundStory.slot() = "s$season/e$through"

        private fun RoundStory.end() = RoundRelease(SeasonId("s$season"), through)

        private fun RoundStory.release(): CompileOptions {
            val yes = placeholders.mapTo(mutableSetOf()) { it.asset to it.digest }
            return CompileOptions(release = true, round = end().copy(yes = yes))
        }

        private fun <T> staged(work: (Path) -> T): T {
            val stage = Files.createTempDirectory("round-")
            return try {
                work(stage)
            } finally {
                stage.toFile().deleteRecursively()
            }
        }

        /** @param folder the title as it was written. A refusal quotes no line of the story. */
        fun of(
            folder: Path,
            through: String,
            options: CompileOptions = CompileOptions(),
        ): RoundTitle {
            if (folder.any { "$it".equals(BUILDERS, ignoreCase = true) }) refuse("This is not the folder of a title")
            val read = ManifestReader.read(folder)
            val source = read.getOrNull() ?: refuse(faults(read.problemsOrEmpty().size))
            val rules = folder.resolve(RULES).takeIf(Files::isRegularFile)?.readBytes() ?: byteArrayOf()
            return staged { stage ->
                val emitted = Emitter.emit(source, stage, options)
                val whole = TitleFolder.read(emitted.getOrNull() ?: refuse(faults(emitted.problemsOrEmpty().size)))
                val released = whole.releasedThrough(through)
                val end = EpisodeFile.all(released.folder).last()
                val round = RoundRelease(SeasonId(end.season), end.number)
                // Without this list nobody would be asked about anything.
                val look = Emitter.look(source, round = round)
                val needs = look.getOrNull()?.needs ?: refuse(faults(look.problemsOrEmpty().size))
                val files = AssetManifest.collect(source).files
                val met = released.met(EpisodeFile.all(whole), needs, files, Missing.records(folder))
                RoundTitle(released, met, rules, source)
            }
        }

        private fun faults(count: Int) =
            "The title does not compile, $count things are said. `studioc check` names them"
    }
}
