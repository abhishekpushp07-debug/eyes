package studio.app.walk

import org.junit.Assume.assumeNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.MINI_ID
import studio.kernel.TitleId
import studio.testkit.Fixtures
import kotlin.test.assertEquals

/**
 * An evening that a writer has still to finish. The test sleeps until a title of this repository, not a fixture, has it. Then
 * it walks every road that the cover names, from a save of the evenings before, with nothing to be found on the way.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(application = StoryEvening.App::class)
internal abstract class StoryEvening(
    private val walk: WalkOrder.Walk?,
) : WalkCase() {
    @Test fun `every road of the cover ends as in the engine`() {
        assumeNotNull(walk)
        stage { stage ->
            val finding = StopFinding(stage.player, stage.finger, stage.words)
            stage.play(checkNotNull(walk).plans(stage.title), atStop = listOf(WalkSave(stage.player), finding))
            assertEquals(emptyList(), finding.found())
        }
    }

    internal class App : WalkApp(title ?: MINI_ID)

    internal companion object {
        private const val FEW = 3

        /** The title whose season is longest. A sampler of one or two evenings does not count. */
        private val title: TitleId? by lazy {
            val folders =
                Fixtures
                    .repoRoot()
                    .resolve("titles")
                    .toFile()
                    .listFiles()
                    .orEmpty()
            folders
                .filterNot { it.name.startsWith("_") }
                .map { TitleId(it.name) }
                .filter { evenings(it) > FEW }
                .maxByOrNull(::evenings)
        }

        private fun evenings(id: TitleId): Int =
            Fixtures
                .repoRoot()
                .resolve("build/titles/${id.value}/s1")
                .toFile()
                .listFiles { file -> file.extension == "pack" }
                .orEmpty()
                .size

        /** The roads of evening [number], or one empty walk while nobody has written it. */
        fun walks(number: Int): List<WalkOrder.Walk?> {
            val known = title?.takeIf { evenings(it) >= number } ?: return listOf(null)
            return WalkOrder(known, number, roads = null).walks()
        }
    }
}
