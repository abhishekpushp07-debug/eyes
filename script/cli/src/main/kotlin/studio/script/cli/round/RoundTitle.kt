package studio.script.cli.round

import studio.kernel.Hash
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
import studio.script.compiler.emit.Need
import studio.script.compiler.read.ManifestReader
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readBytes

/** The title of a round as it is before it is sealed: compiled, and cut after the last episode. */
internal class RoundTitle private constructor(
    val released: ReleasedTitle,
    /** Everything a player meets in the whole title, with where he meets it first. */
    val met: List<Pair<Need, StandIn>>,
    private val rules: ByteArray,
) {
    val language: PanelLanguage = languageOf(released.folder.pack.manifest.locale)

    /**
     * By this a report says what it was made of. The index holds the digest of every file, so one word is enough. What the
     * writer expects of a season stands in no build, and seasons that were played before he said so prove nothing of it.
     */
    val digest: String by lazy { Hash.sha256(released.folder.index() + rules).hex }

    private fun mustBe(title: String) {
        val here = released.folder.pack.manifest.id.value
        if (here != title) refuse("The round is of $title, and this folder holds $here")
    }

    companion object {
        private const val BUILDERS = "builders"
        private const val RULES = "rules.toml"

        fun of(
            folder: Path,
            story: RoundStory,
        ): RoundTitle = of(folder, "s${story.season}/e${story.through}").also { it.mustBe(story.title) }

        /** As strangers get it: every rule of a release holds, but for the stand-ins the owner has said yes to. */
        fun release(
            folder: Path,
            story: RoundStory,
        ): RoundTitle {
            val yes = story.placeholders.mapTo(mutableSetOf()) { it.asset to it.digest }
            val options = CompileOptions(release = true, round = RoundRelease(story.through, yes))
            return of(folder, "s${story.season}/e${story.through}", options).also { it.mustBe(story.title) }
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
            val stage = Files.createTempDirectory("round-")
            try {
                val emitted = Emitter.emit(source, stage, options)
                val whole = TitleFolder.read(emitted.getOrNull() ?: refuse(faults(emitted.problemsOrEmpty().size)))
                val needs = Emitter.needs(source).getOrNull().orEmpty()
                val released = whole.releasedThrough(through)
                val files = AssetManifest.collect(source).files
                return RoundTitle(released, released.met(EpisodeFile.all(whole), needs, files), rules)
            } finally {
                stage.toFile().deleteRecursively()
            }
        }

        private fun faults(count: Int) =
            "The title does not compile, $count things are said. `studioc check` names them"
    }
}
