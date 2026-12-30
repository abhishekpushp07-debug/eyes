package studio.script.compiler

import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.Lack
import studio.script.compiler.emit.Placeholders
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A scene outside shows a clip, plans and stills, and it speaks. When one of these files is missing, somebody notices. */
class FieldAssetsTest {
    private val binding =
        Fixtures.read("titles/_fixtures/p72/$FIELD_FILE") + "\n" +
            FIELD_BINDING
                .replace("[[field.watch.window]] # wheel", "still = \"rain-still\"\n[[field.watch.window]] # wheel")
                .replace("line = \"Stop there!\"", "line = \"Stop there!\"\nvoice = \"stop-there\"")
    private val title = fieldTitle(binding)
    private val source = title.source
    private val files =
        mapOf(
            "lane-view" to "clip",
            "rain-still" to "image",
            "market" to "image",
            "shed" to "image",
            "stop-there" to "voice",
        )

    private fun packs(release: Boolean) =
        Placeholders.resolve(source, title.season(), AssetManifest.collect(source), release)

    @Test
    fun aMissingClipAndAMissingPlanGetTheirPlaceholder() {
        val evening = assertNotNull(packs(release = false).getOrNull()).single { it.header.episode == ONE }
        val shown = evening.header.assetRefs.filter { it.id in files }
        assertEquals(files.toList(), shown.map { it.id to it.kind })
        assertEquals(setOf(true), shown.map { it.placeholder }.toSet())
    }

    /** `studioc missing` prints this list. */
    @Test
    fun theyStandInTheListOfWhatIsMissing() {
        val needs = assertNotNull(Emitter.look(source).getOrNull()).needs.filter { it.id in files }
        assertEquals(files, needs.associate { it.id to it.kind })
        for (need in needs) {
            assertEquals(lineOf("\"${need.id}\""), need.place.line, "$need")
            assertTrue(Lack.FILE in need.lacks, "$need")
        }
    }

    @Test
    fun aReleaseStopsAtTheLineThatNamesThem() {
        val stops = assertIs<Outcome.Err>(packs(release = true)).problems.filter { it.severity == Severity.ERROR }
        assertEquals(setOf(ProblemCode.ASSET_MISSING), stops.map { it.code }.toSet())
        val lines = stops.filter { it.ref?.file?.endsWith("e1.bind.toml") == true }.map { it.ref?.line }
        assertEquals(emptyList(), files.keys.map { lineOf("\"$it\"") } - lines.toSet())
    }

    private fun lineOf(text: String): Int = binding.lines().indexOfLast { it.endsWith("= $text") }.inc()

    private companion object {
        const val ONE = 1
    }
}
