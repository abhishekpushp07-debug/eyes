package studio.sim

import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.script.model.scene.PlaceRef
import studio.script.model.story.places
import studio.testkit.Fixtures
import java.nio.file.Files

/** The small story about the store room, as the compiler gives it. */
internal object PlaceTitle {
    private val inputs =
        checkNotNull(CompiledInputs.read(Fixtures.repoRoot().resolve("build/titles/p68")).getOrNull())

    val title: TitlePack = inputs.title
    val bound: EpisodePack = inputs.episodes.single()
    val place: PlaceRef = bound.places().values.single()

    /** The script alone, as a title is played on its first day. */
    val plain: EpisodePack by lazy {
        val folder = Files.createTempDirectory("p68")
        try {
            Fixtures
                .repoRoot()
                .resolve("titles/_fixtures/p68")
                .toFile()
                .copyRecursively(folder.toFile(), true)
            Files.delete(folder.resolve("seasons/s1/e1.bind.toml"))
            checkNotNull(DevelopmentInputs.read(folder).getOrNull()).single().pack
        } finally {
            folder.toFile().deleteRecursively()
        }
    }
}
