package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.Severity
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Corner
import studio.script.compiler.bind.Pointed
import studio.script.compiler.bind.PointedAt
import studio.script.compiler.bind.Stroke
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A place is drawn on a picture, and then the picture is another one. */
class PictureCutsTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val root: Path by lazy {
        val copy = temporary.newFolder().toPath()
        val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini").toFile()
        check(mini.copyRecursively(copy.toFile(), true))
        copy
    }
    private val source by lazy { assertNotNull(ManifestReader.read(root).getOrNull()) }
    private val season by lazy { bindSeason(source, source.manifest.seasons.single(), false) }
    private val hand by lazy { PointedAt(source, season, FIRST) }
    private val text by lazy { Files.readString(root.resolve(BINDING)) }
    private val gate = AssetId("return-gate")
    private val door = Pointed.Place(gate, listOf(Corner(LEFT, TOP), Corner(RIGHT, BOTTOM)), "Lower door")
    private val option by lazy {
        val items = assertNotNull(season.episodes.first().ast).items
        val options = items.filterIsInstance<Item.Choice>().flatMap { it.options }
        options.single { it.label.startsWith("Save") }.ref
    }

    /** The binding file as it is now, compiled: the findings at the places of the picture, by the name of the place. */
    private fun asked(
        text: String,
        release: Boolean = false,
    ): Map<String, Severity> {
        Files.writeString(root.resolve(BINDING), text)
        val now = assertNotNull(ManifestReader.read(root).getOrNull())
        val all = Emitter.prepare(now, CompileOptions(release = release)).compilation.problems
        assertTrue(release || all.none { it.severity == Severity.ERROR }, "$all")
        return all.filter { "is a new one" in it.message }.associate { problem ->
            val line = assertNotNull(problem.ref).line
            assertEquals("[[art.regions]]", text.lines()[line.dec()])
            assertContains(problem.message, "'" + text.lines()[line].split('"')[FIRST] + "'")
            text.lines()[line].split('"')[FIRST] to problem.severity
        }
    }

    private fun Stroke?.or(text: String): String = assertNotNull(assertNotNull(this).on(text).getOrNull())

    private fun picture(name: String) {
        val folder = Files.createDirectories(root.resolve("assets/img/e1"))
        val file = Fixtures.repoRoot().resolve("titles/_fixtures/box/$name.webp")
        Files.copy(file, folder.resolve("return-gate.webp"), StandardCopyOption.REPLACE_EXISTING)
    }

    @Test
    fun aPlaceIsAskedForAgainWhenItsPictureIsCutAnew() {
        val early = hand.answer(text, option, door).getOrNull().or(text)
        assertContains(early, "altLabel = \"Lower door\"\ncut = \"none\"")
        assertEquals(emptyMap(), asked(early))
        picture("box-front")
        assertEquals(mapOf("lower-door" to Severity.WARNING), asked(early))
        assertEquals(mapOf("lower-door" to Severity.ERROR), asked(early, true))
        // Drawing it again or one yes ends it. The places that were typed by hand are asked about from then on.
        val again = hand.answer(early, option, door).getOrNull().or(early)
        assertEquals(emptyMap(), asked(again))
        val yes = hand.stillFits(early, gate).getOrNull().or(early)
        assertEquals(emptyMap(), asked(yes))
        picture("box-back")
        assertEquals(setOf("lower-door"), asked(again).keys)
        val all = asked(yes)
        assertContains(all.keys, "lower-door")
        assertTrue(all.size > FIRST)
        assertEquals(emptyMap(), asked(hand.stillFits(yes, gate).getOrNull().or(yes)))
        assertEquals(emptyMap(), asked(text))
    }

    private companion object {
        const val BINDING = "seasons/s1/e1.bind.toml"
        const val FIRST = 1
        const val LEFT = 0.405
        const val TOP = 0.2
        const val RIGHT = 0.559
        const val BOTTOM = 0.6
    }
}
