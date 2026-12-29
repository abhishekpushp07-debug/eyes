package studio.script.compiler

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.emit.AssetFacts
import studio.script.compiler.emit.AssetFile
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.AssetRecord
import studio.script.compiler.emit.Lack
import studio.script.compiler.emit.Missing
import studio.script.compiler.emit.Need
import studio.script.compiler.emit.Placeholders
import studio.script.compiler.emit.stops
import studio.script.compiler.read.ManifestReader
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Lines and episodes count from one.
internal class MissingTest {
    private val source =
        assertNotNull(ManifestReader.read(withMedia()).getOrNull())
    private val seasons = source.manifest.seasons.map { checkSeason(source, it) }
    private val good = AssetRecord("CC0", standIn = false)

    @Test
    fun oneOfEachIsFoundInTheOrderThePlayerMeetsThem() {
        val collected = AssetManifest.collect(source)
        val names = needs(collected) { good }.filter { it.episode > 0 }.map { it.id }
        assertTrue(names.size >= KINDS, "mini names only $names")
        val files = names.map { name -> collected.files.firstOrNull { it.matches(name) } ?: made(name, collected) }
        val bad = files.first { it.kind == "image" || it.kind == "voice" }
        val full = AssetManifest(files, emptySet(), emptyList())
        val silent = full.lacking { good }
        assertEquals(listOf(Lack.WORDS), silent.flatMap { it.lacks }.distinct())
        assertEquals(
            listOf("image", "voice"),
            silent.map { it.kind },
            "the photo without alt and the note without transcript",
        )

        assertEquals(setOf(Lack.STAND_IN), full.lacksOf(bad) { AssetRecord("CC0", standIn = it == bad) })
        assertEquals(
            setOf(Lack.LICENCE),
            full.lacksOf(bad) {
                AssetRecord(
                    if (it ==
                        bad
                    ) {
                        " "
                    } else {
                        "CC0"
                    },
                    standIn = false,
                )
            },
        )
        assertEquals(setOf(Lack.RECORD), full.lacksOf(bad) { record -> good.takeUnless { record == bad } })
        assertEquals(setOf(Lack.FILE), full.copy(files = files - bad).lacksOf(bad) { good })
        val heavy = Problem(ProblemCode.ASSET_TOO_LARGE, Severity.ERROR, "", SourceRef(bad.path, 1))
        assertEquals(setOf(Lack.LIMIT), full.copy(problems = listOf(heavy)).lacksOf(bad) { good })

        val nothing = needs(AssetManifest(emptyList(), setOf("ringtone"), emptyList())) { null }
        assertEquals("ringtone", nothing.first().id)
        assertEquals(nothing.map { it.episode }.sorted(), nothing.map { it.episode })
        val first = nothing.filter { it.episode == 1 }.map { it.place.line }
        assertEquals(first.sorted(), first)
    }

    @Test
    fun aReleaseStopsAtTheFirstWithItsPlaceInTheScript() {
        val assets = AssetManifest(emptyList(), emptySet(), emptyList())
        val problem = Missing(assets) { null }.needs(seasons, packs(assets)).stops().first()
        assertEquals(ProblemCode.ASSET_MISSING to Severity.ERROR, problem.code to problem.severity)
        val place = assertNotNull(problem.ref)
        val script = Files.readAllLines(source.titleDir.resolve(place.file))
        assertTrue(place.line in 1..script.size && script[place.line - 1].isNotBlank())
    }

    @Test
    fun filesOfOneThingShareOneRecord() {
        val dir = createTempDirectory()
        val folder = Files.createDirectories(dir.resolve("assets/video/e1"))
        folder.resolve("yard.asset.toml").writeText("licence = \"CC0\"\nstand_in = true\n")
        folder.resolve("gate.asset.toml").writeText("licence = \n")
        val records = Missing.records(dir)
        assertEquals(AssetRecord("CC0", standIn = true), records(file("assets/video/e1/yard.small.mp4", "clip")))
        assertNull(records(file("assets/video/e1/gate.small.mp4", "clip")), "a broken record is no record")
        assertNull(records(file("assets/video/e1/roof.strip.webp", "image")))
    }

    /** The small fixture with a photo nobody described, a voice note with its words and one without. */
    private fun withMedia(): Path {
        val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        val copy = createTempDirectory()
        mini.toFile().copyRecursively(copy.toFile())
        val script = copy.resolve("seasons/s1/e1.story")
        val line = "23:50 Nell: Someone just returned the book we lost last year.\n"
        val media =
            listOf("[photo] The slot.", "[voice note, 0.03]", "\"Lock the slot now.\"", "[voice note, 0.04]", "Hello?")
        val text = script.readText()
        assertTrue(line in text)
        script.writeText(text.replace(line, line + media.joinToString("") { "23:50 Nell: $it\n" }))
        return copy
    }

    private fun AssetManifest.lacking(record: (AssetFile) -> AssetRecord?) =
        needs(this, record).filter {
            it.lacks.isNotEmpty()
        }

    private fun AssetManifest.lacksOf(
        file: AssetFile,
        record: (AssetFile) -> AssetRecord?,
    ): Set<Lack> {
        val before =
            needs(copy(files = (files + file).distinct(), problems = emptyList())) { good }.associate {
                it.id to
                    it.lacks
            }
        val changed = needs(this, record).filter { it.lacks != before[it.id] }
        assertEquals(file.kind, changed.single().kind, "only the one that was spoiled")
        return changed.single().lacks - before.getValue(changed.single().id)
    }

    private fun needs(
        assets: AssetManifest,
        record: (AssetFile) -> AssetRecord?,
    ): List<Need> = Missing(assets, record).needs(seasons, packs(assets))

    private fun packs(assets: AssetManifest) =
        seasons.flatMap { assertNotNull(Placeholders.resolve(source, it, assets).getOrNull()) }

    private fun made(
        name: String,
        collected: AssetManifest,
    ): AssetFile {
        val kind = needs(collected) { good }.first { it.id == name }.kind
        return file("assets/made/$name.bin", kind)
    }

    private fun file(
        path: String,
        kind: String,
    ) = AssetFile(path, kind, 1L, path, AssetFacts())

    private companion object {
        const val KINDS = 3
    }
}
