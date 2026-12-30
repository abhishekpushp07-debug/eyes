package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.assets.MediaLimit
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.media
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** A release asks the gate itself, whatever the writer has looked at before (R P56.03). */
internal class MediaReleaseTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val release = CompileOptions(release = true)

    private fun source(): TitleSource {
        val folder = temporary.newFolder().toPath().resolve("p68")
        Fixtures
            .repoRoot()
            .resolve("titles/_fixtures/p68")
            .toFile()
            .copyRecursively(folder.toFile())
        return checkNotNull(ManifestReader.read(folder).getOrNull())
    }

    /** The real title whose room weighs [bytes] more than its limit. The weights are all that the gate reads of a file. */
    private fun roomOver(bytes: Long): List<Problem> {
        val source = source()
        val files = AssetManifest.collect(source).files
        val room = files.filter { it.path.contains("/place/") && !it.path.endsWith(".json") }
        val model = room.single { it.path.endsWith(".glb") }
        val more = MediaLimit.PLACE.bytes + bytes - room.sumOf { it.size }
        val heavy = files.map { if (it == model) it.copy(size = it.size + more) else it }
        val title = Emitter.prepare(source, release, AssetManifest(heavy, emptySet(), emptyList()))
        return title.media(release = true)
    }

    @Test
    fun oneKilobyteOverTheLimitIsRefusedByNameAndUnderItOnlyWarned() {
        val over = roomOver(KILOBYTE).single()
        assertEquals(ProblemCode.ASSET_TOO_LARGE to Severity.ERROR, over.code to over.severity)
        assertContains(over.message, "place storeroom weighs 3,001 KB of 3,000 KB.")
        val under = roomOver(NOTHING).single()
        assertEquals(Severity.WARNING, under.severity)
        assertContains(under.message, "place storeroom weighs 3,000 KB of 3,000 KB, so little is left.")
    }

    /** What holds the title back, in its own words. */
    private fun TitleSource.refused(options: CompileOptions): List<String> =
        Emitter
            .emit(this, temporary.newFolder().toPath(), options)
            .problemsOrEmpty()
            .filter { it.severity == Severity.ERROR }
            .map { it.message }

    @Test
    fun aRoomThatNobodyShowsHoldsTheReleaseAndNoDraft() {
        val source = source()
        assertEquals(emptyList(), source.refused(release))
        val room = source.titleDir.resolve("assets/place/storeroom-a.webp")
        Files.copy(room, room.resolveSibling("attic.webp"))
        val idle = "assets/place/attic.webp is in the folder and nobody shows it. Bind it or delete it."
        assertEquals(listOf(idle), source.refused(release))
        assertEquals(emptyList(), source.refused(CompileOptions()))
    }

    private companion object {
        const val KILOBYTE = 1_000L
        const val NOTHING = 0L
    }
}
