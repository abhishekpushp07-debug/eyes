package studio.script.compiler

import studio.kernel.ProblemCode
import studio.script.compiler.emit.AssetFacts
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.read.ManifestReader
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class AssetManifestTest {
    @Test fun readsRealHeadersAndReportsTheMeasuredLimit() {
        val root = Files.createTempDirectory("manifest")
        try {
            val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
            for (file in listOf("title.toml", "cast.toml")) Files.copy(mini.resolve(file), root.resolve(file))
            for (path in listOf("img/e1/square.webp", "audio/voice/e1/tone.ogg", "model/triangle.glb")) {
                val out = root.resolve("assets/$path")
                Files.createDirectories(out.parent)
                assertNotNull(javaClass.getResourceAsStream("/media/${out.fileName}")).use { Files.copy(it, out) }
            }
            val source = assertNotNull(ManifestReader.read(root).getOrNull())
            val facts = AssetManifest.collect(source).files.associate { it.kind to it.facts }
            assertEquals(AssetFacts(SIDE, SIDE, true), facts["image"])
            assertEquals(AssetFacts(durationMs = SECOND, channels = ONE), facts["voice"])
            assertEquals(AssetFacts(triangles = ONE), facts["model"])
            val original = root.resolve("assets/img/e1/square.webp")
            Files.write(original.resolveSibling("huge.webp"), Files.readAllBytes(original).copyOf(LIMIT.inc()))
            val error = AssetManifest.collect(source).problems.single { it.code == ProblemCode.ASSET_TOO_LARGE }
            assertTrue(LIMIT.toString() in error.message && LIMIT.inc().toString() in error.message)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    private companion object {
        const val SIDE = 4
        const val SECOND = 1000L
        const val ONE = 1
        const val LIMIT = 450 * 1024
    }
}
