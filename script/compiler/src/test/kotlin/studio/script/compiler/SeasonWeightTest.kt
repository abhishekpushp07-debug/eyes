package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.assets.MediaLimit
import studio.script.compiler.emit.AssetFacts
import studio.script.compiler.emit.AssetFile
import studio.script.compiler.emit.mediaLimits
import studio.script.compiler.read.ManifestReader
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Decision 126: three sums, so that a film never uses up the room of the pictures, and no sum is without a wall. */
@Suppress("MagicNumber") // One byte more than the wall.
internal class SeasonWeightTest {
    private val title =
        assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/_fixtures/three")).getOrNull())
    private val episodes =
        title.manifest.seasons
            .single()
            .episodes.size

    @Test fun eachSumOfAnEpisodeHasAWallOfItsOwn() {
        for ((path, wall, words) in kinds) {
            val full = listOf(file(path, wall.bytes))
            assertEquals(emptyList(), told(full), "$words fit to the last byte")
            val over = told(listOf(file(path, wall.bytes + 1)))
            assertEquals(listOf("$words of episode 1"), over.map { it.substringBefore(':') })
            assertContains(over.single(), "${wall.bytes + 1} bytes, and at most ${wall.bytes} ")
            assertContains(over.single(), path)
        }
    }

    @Test fun eachSumOfTheSeasonHasAWallOfItsOwn() {
        for ((path, limit, words) in kinds) {
            val wall = average(limit)
            val full = (1..episodes).map { file(path.replace("/e1/", "/e$it/"), wall.bytes) }
            assertEquals(emptyList(), told(full), "$words fit to the last byte")
            val shared = file(path.replace("/e1/", "/"), 1)
            assertEquals(listOf("$words of the season"), told(full + shared).map { it.substringBefore(':') })
            assertContains(told(full + shared).single(), "at most ${wall.bytes * episodes} ")
        }
    }

    @Test fun noSumTakesTheRoomOfAnother() {
        val full =
            kinds.flatMap { (path, wall) ->
                (1..episodes).map { file(path.replace("/e1/", "/e$it/"), average(wall).bytes) }
            }
        assertEquals(emptyList(), told(full))
    }

    private fun average(wall: MediaLimit) = if (wall == MediaLimit.EPISODE) MediaLimit.SEASON else wall

    private fun told(files: List<AssetFile>): List<String> =
        mediaLimits(title, files).map {
            assertEquals(ProblemCode.ASSET_TOO_LARGE to Severity.ERROR, it.code to it.severity)
            it.message
        }

    private fun file(
        path: String,
        size: Long,
    ) = AssetFile(path, if (path.endsWith(".mp4")) "clip" else "image", size, path, AssetFacts())

    private companion object {
        val kinds =
            listOf(
                Triple("assets/img/e1/hall.webp", MediaLimit.EPISODE, "Everything but the films"),
                Triple("assets/clip/e1/hall.mp4", MediaLimit.SMALL_FILMS, "The small films"),
                Triple("assets/clip/e1/hall.large.mp4", MediaLimit.LARGE_FILMS, "The large films"),
            )
    }
}
