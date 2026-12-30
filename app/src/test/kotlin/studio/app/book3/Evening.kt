package studio.app.book3

import kotlinx.collections.immutable.toPersistentSet
import studio.engine.world.Carry
import studio.kernel.FlagId
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import java.io.File

/** One episode of a compiled title. [quiet] is the option that answers a question on the way, [reports] takes the pictures. */
internal class Evening(
    val title: String = "p53",
    val episode: Int = 1,
    val quiet: Int = 1,
    val reports: String = "phase-53",
    flags: Set<String> = emptySet(),
) {
    /** What earlier episodes have left behind. */
    val carry = Carry(flags = flags.map(::FlagId).toPersistentSet())
    private val folder = Fixtures.repoRoot().resolve("build/titles/$title").toFile()

    /** The title with [language] on the phone. */
    fun title(language: String): TitlePack {
        val id = checkNotNull(TitleId.of(title).getOrNull())
        val read = checkNotNull(PackReader.readTitle(folder.resolve("title.pack").readBytes(), id).getOrNull())
        val told = read.manifest
        return read.copy(
            manifest =
                TitleManifest(
                    told.id,
                    told.name,
                    told.version,
                    told.engineApi,
                    language,
                    told.seasons,
                    told.vocab,
                    told.apps,
                    eventPatterns = told.eventPatterns,
                    phone = told.phone,
                ),
        )
    }

    fun episode(of: TitlePack): EpisodePack {
        val expected = PackExpectation(of.manifest.id, SeasonId("s1"), episode, of.cast)
        val file = File(folder, "s1/e0$episode.pack")
        return checkNotNull(PackReader.read(file.readBytes(), expected).getOrNull())
    }
}
