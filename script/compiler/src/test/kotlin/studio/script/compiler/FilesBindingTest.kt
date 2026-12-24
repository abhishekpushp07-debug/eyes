package studio.script.compiler

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.containsTarget
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.PreparedTitle
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.model.CanonicalJson
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class FilesBindingTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val mini by lazy {
        val path = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        assertNotNull(ManifestReader.read(path).getOrNull())
    }
    private val tree by lazy { SeasonAssembler.assemble(mini, mini.manifest.seasons.first()) }
    private val grant by lazy {
        tree.pins.pins.values
            .first()
    }
    private val paper = AssetId("paper")

    @Test
    fun twoMiniFilesCompileWithTheirVisibilityAndAuthoredOrigins() {
        val binding = DOC + LOG + "[[pin]]\nid = '${grant.pin.id}'\ngrant = 'manual'\nsource = 'file(paper)'\n"
        val result = compile(directory(), binding)
        val title = title(result)
        val directory = assertNotNull(title.files)
        assertEquals(listOf("a"), directory.folders.map { it.id })
        assertEquals(listOf(paper, AssetId("sheet")), directory.files.map { it.id })
        val first = directory.files.first()
        assertEquals("Paper", first.details.name)
        assertEquals("29 Feb 2024", first.details.date.format())
        assertEquals(FileVisibility.Always, first.visibleFrom)
        val document = assertIs<FileContent.Document>(first.source)
        assertEquals("d", document.id)
        assertEquals(grant.episode, document.origin.episode)
        assertEquals(LAST, document.lineCount)
        val second = directory.files.last()
        assertEquals(FileVisibility.Granted(grant.pin.id, tree.season.id), second.visibleFrom)
        assertIs<FileContent.Log>(second.source)
        val episode =
            result.seasons
                .first()
                .episodes
                .single { it.pack.header.episode == grant.episode }
        assertTrue(
            episode.pack.direction.values
                .any { it["source"] == JsonPrimitive("file(paper)") },
        )
        assertFalse(CanonicalJson.encode(TitlePack.serializer(), title).decodeToString().contains(PAYLOAD))
        assertTrue(result.files.getValue("title.pack").contentEquals(title.copy().encode()))
    }

    @Test
    fun directoryConstructionAndDecodeDoNotExposeMutableLists() {
        val directory = assertNotNull(title(compile(directory())).files)
        val folders = directory.folders.toMutableList()
        val entries = directory.files.toMutableList()
        val snapshot = FileDirectory(folders, entries)
        folders.clear()
        entries.clear()
        assertEquals(directory, snapshot)
        assertFailsWith<UnsupportedOperationException> { (directory.files as MutableList).clear() }
        assertFailsWith<UnsupportedOperationException> { (snapshot.folders as MutableList).clear() }
    }

    @Test
    fun missingDocumentIsLocatedAndNoPackEscapesInEitherMode() {
        val text = directory().replace("doc = 'd'", "doc = 'missing'")
        val line = text.lines().indexOfFirst { it.startsWith("doc = ") }.inc()
        for (release in listOf(false, true)) {
            val result = compile(text, release = release)
            val errors = result.compilation.problems.filter { it.code == ProblemCode.BIND_FILE_TARGET_MISSING }
            assertEquals(SourceRef("files.toml", line), errors.single().ref)
            assertTrue(result.files.isEmpty())
        }
    }

    @Test
    fun declaredEmptyDocumentKeepsItsNameOnlyInDevelopment() {
        for (pages in listOf("", "pages=[]")) {
            val blank = "[[doc]]\nid='d'\ntemplate='typed'\n$pages\n"
            val preview = title(compile(FOLDER + PAPER, blank))
            val first = assertNotNull(preview.files).files.single()
            assertEquals("Paper", first.details.name)
            assertEquals(ZERO, assertIs<FileContent.Document>(first.source).lineCount)
            assertFalse(mapOf(first.id to first).containsTarget(Target.Line(first.id, FIRST)))
            val release = compile(FOLDER + PAPER, blank, release = true)
            assertTrue(release.files.isEmpty())
            assertTrue(release.compilation.problems.any { it.code == ProblemCode.BIND_FILE_TARGET_MISSING })
        }
    }

    @Test
    fun anchorResolvesToAnOperationWithoutShippingTheLookupString() {
        val anchor = "pin(${grant.pin.id})"
        val rule = "{ episode = ${grant.episode}, anchor = '$anchor' }"
        val result = compile((FOLDER + PAPER).replace("'always'", rule))
        val file = assertNotNull(title(result).files).files.single()
        val at = assertIs<FileVisibility.AtAnchor>(file.visibleFrom)
        val episode =
            result.seasons
                .first()
                .episodes
                .single { it.pack.header.episode == at.origin.episode }
        assertEquals(grant.pin.ref, episode.sources.refs[at.pc])
        assertFalse(CanonicalJson.encode(FileDef.serializer(), file).decodeToString().contains(anchor))
        val bad = compile((FOLDER + PAPER).replace("'always'", "{ episode = 1, anchor = 'pin(unknown)' }"))
        assertTrue(bad.compilation.problems.any { it.code == ProblemCode.BIND_FILE_TARGET_MISSING })
    }

    @Test
    fun fileAndLineTargetsUseTheDirectoryIdentityAndOneBasedBounds() {
        val episode = tree.episodes.first { it.number == grant.episode }
        val item = assertNotNull(episode.ast).items.filterIsInstance<Item.Choice>().first()
        val binding =
            """
            |[[choice]]
            |at = ${JsonPrimitive(item.prompt)}
            |[[choice.option]]
            |at = ${JsonPrimitive(item.options.first().label)}
            |targets = ['file(paper)', 'sequence(line(paper, 1), line(paper, 3))']
            |
            """.trimMargin()
        val result = compile(directory(), DOC + LOG + binding)
        val files = assertNotNull(title(result).files).files.associateBy(FileDef::id)
        val bound =
            result.seasons
                .first()
                .tree.episodes
                .first { it.number == grant.episode }
        val targets =
            bound.bindings.overrides.targets
                .getValue(item.options.first().ref)
        assertEquals(Target.File(paper), targets.first())
        assertEquals(
            listOf(Target.Line(paper, FIRST), Target.Line(paper, LAST)),
            assertIs<Target.Sequence>(targets.last()).items,
        )
        assertTrue(files.containsTarget(targets.last()))
        assertFalse(files.containsTarget(Target.Line(paper, ZERO)))
        assertFalse(files.containsTarget(Target.Line(AssetId("sheet"), FIRST)))
        val bad = compile(directory(), DOC + LOG + binding.replace("paper, 3", "paper, 4"))
        assertTrue(bad.files.isEmpty())
        assertTrue(bad.compilation.problems.any { it.code == ProblemCode.BIND_FILE_TARGET_MISSING })
    }

    @Test
    fun unknownLogThreadImagePinOrSourceCannotUnlockTheDirectory() {
        val bad =
            listOf(
                directory().replace("log = 'l'", "log = 'd'"),
                directory()
                    .replace(
                        "log = 'l'",
                        "thread = 'absent-test-thread'",
                    ).replace("kind = 'log'", "kind = 'old-chat'"),
                directory().replace("log = 'l'", "image = 'unknown'").replace("kind = 'log'", "kind = 'image'"),
                directory().replace("visibleFrom = '${grant.pin.id}'", "visibleFrom = 'unknown'"),
            )
        for (directory in bad) {
            val result = compile(directory)
            assertTrue(result.files.isEmpty())
            assertTrue(result.compilation.problems.any { it.code == ProblemCode.BIND_FILE_TARGET_MISSING })
        }
        val source = DOC + LOG + "[[pin]]\nid='${grant.pin.id}'\nsource='file(missing)'\n"
        val result = compile(directory(), source)
        assertTrue(result.compilation.problems.any { it.code == ProblemCode.BIND_FILE_TARGET_MISSING })
    }

    @Test
    fun manualGrantCannotDependOnTheFileItUnlocks() {
        val source = DOC + LOG + "[[pin]]\nid='${grant.pin.id}'\ngrant='manual'\nsource='file(sheet)'\n"
        val result = compile(directory(), source)
        assertTrue(result.files.isEmpty())
        assertTrue(result.compilation.problems.any { it.code == ProblemCode.BIND_PIN_SOURCE_UNREACHABLE })
    }

    @Test
    fun ambiguousDocumentsAndLogsRejectTheDirectory() {
        for (extra in listOf(DOC, LOG)) {
            val result = compile(directory(), DOC + LOG + extra)
            assertTrue(result.compilation.problems.any { it.code == ProblemCode.BIND_FILE_TARGET_MISSING })
        }
    }

    @Test
    fun knownArchiveThreadResolvesWithoutACompanionDocument() {
        val id =
            tree.resolved.threads.threads.keys
                .first()
        val raw = PAPER.replace("doc = 'd'", "thread = '$id'").replace("'document'", "'old-chat'")
        val pack = title(compile(FOLDER + raw, ""))
        val source = assertNotNull(pack.files).files.single().source
        assertEquals(FileContent.OldChat(id), source)
    }

    @Test
    fun legacyConstructorCopyAndReencodeDoNotAddAnEmptyDirectory() {
        val result = Emitter.prepare(mini, CompileOptions())
        val title = title(result)
        assertNull(title.files)
        val original = with(title) { TitlePack(manifest, cast, lexicon, catalog, places, assets, release, contentHash) }
        val json = CanonicalJson.encode(TitlePack.serializer(), original).decodeToString()
        assertFalse("files" in Json.parseToJsonElement(json).jsonObject)
        val emitted = result.files.getValue("title.pack")
        assertTrue(emitted.contentEquals(title.copy().encode()))
        // Archive declarations may populate history even without an explicit seed table.
        val legacy = title.copy(seeds = null).encode()
        assertTrue(legacy.contentEquals(original.copy().encode()))
        val decoded = assertNotNull(TitlePack.decode(legacy).getOrNull())
        assertNull(decoded.seeds)
        assertNull(decoded.files)
        assertTrue(legacy.contentEquals(decoded.encode()))
    }

    private fun title(result: PreparedTitle): TitlePack {
        val codes = result.compilation.problems.map { it.code }
        val bytes = assertNotNull(result.files["title.pack"], codes.toString())
        return assertNotNull(TitlePack.decode(bytes).getOrNull())
    }

    private fun directory(): String = FOLDER + PAPER + SHEET + "visibleFrom = '${grant.pin.id}'\n"

    private fun compile(
        raw: String,
        binding: String = DOC + LOG,
        release: Boolean = false,
    ): PreparedTitle {
        val root = temp.newFolder().toPath()
        for (name in listOf("title.toml", "cast.toml")) Files.copy(mini.titleDir.resolve(name), root.resolve(name))
        for (script in mini.scripts) {
            val file = root.resolve(mini.titleDir.relativize(script))
            Files.createDirectories(file.parent)
            Files.copy(script, file)
        }
        Files.writeString(root.resolve("files.toml"), raw)
        Files.writeString(root.resolve("seasons/${tree.season.id}/e${grant.episode}.bind.toml"), binding)
        val source: TitleSource = assertNotNull(ManifestReader.read(root).getOrNull())
        return Emitter.prepare(source, CompileOptions(release = release))
    }

    private companion object {
        const val ZERO = 0
        const val FIRST = 1
        const val LAST = 3
        const val PAYLOAD = "synthetic-test-payload"
        const val FOLDER = "[[folder]]\nid = 'a'\nname = 'A'\n"
        const val DOC = "[[doc]]\nid='d'\ntemplate='typed'\npages=[\"$PAYLOAD\\nx\", 'y']\n"
        const val LOG = "[[log]]\nid='l'\nrows=[{time='12:30',text='x'}]\n"
        const val PAPER = """[[file]]
id = 'paper'
folder = 'a'
name = 'Paper'
kind = 'document'
date = '29 Feb 2024'
doc = 'd'
visibleFrom = 'always'
"""
        const val SHEET = """[[file]]
id = 'sheet'
folder = 'a'
name = 'Sheet'
kind = 'log'
date = '1 Jan 2024'
log = 'l'
"""
    }
}
