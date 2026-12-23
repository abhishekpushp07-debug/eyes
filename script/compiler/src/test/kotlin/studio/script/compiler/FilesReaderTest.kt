package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.FlagExpr
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.FileGate
import studio.script.compiler.bind.FilesReader
import studio.script.compiler.bind.InteractionBinding
import studio.script.compiler.bind.OptionBinding
import studio.script.compiler.bind.TargetBinding
import studio.script.compiler.bind.fileAnchor
import studio.script.compiler.bind.grantReachable
import studio.script.compiler.bind.resolveImage
import studio.script.compiler.emit.AssetFacts
import studio.script.compiler.emit.AssetFile
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TomlSource
import studio.script.compiler.resolve.BranchBlock
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.model.SeasonDef
import studio.script.model.ir.FileContent
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class FilesReaderTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun aConditionalSourceDoesNotUnlockALaterManualPinOnAnotherPath() {
        val branches = listOf(BranchBlock(assertNotNull(FlagExpr.parse("X").getOrNull()), START, END))
        assertTrue(branches.grantReachable(START, END))
        assertTrue(branches.grantReachable(START.dec(), END.inc()))
        assertFalse(branches.grantReachable(START, END.inc()))
        assertFalse(branches.grantReachable(END, END))
        assertFalse(branches.grantReachable(END, START))
    }

    @Test
    fun malformedLineTargetsAreReportedWithoutThrowing() {
        val path = Files.writeString(temp.newFile().toPath(), VALID)
        val directory = assertNotNull(FilesReader(assertNotNull(TomlSource.read(path).getOrNull())).read().getOrNull())
        val root = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        val mini = assertNotNull(ManifestReader.read(root).getOrNull())
        val tree = SeasonAssembler.assemble(mini, mini.manifest.seasons.first())
        val episode = tree.episodes.first { it.ast?.items?.any { item -> item is Item.Choice } == true }
        val item = assertNotNull(episode.ast).items.filterIsInstance<Item.Choice>().first()
        val file = assertNotNull(BindingFile.read(Files.writeString(temp.newFile().toPath(), "[[choice]]")).getOrNull())
        val parser = TargetBinding(Anchors(tree, episode, directory), file)
        val block = file.blocks("choice").single()
        val args =
            listOf("", "paper", "paper,", "paper, -1", "paper, 0", "paper, +1", "paper, 1,2", "paper, 2147483648")
        for (arg in args) {
            val option = OptionBinding(false, null, listOf("line($arg)"))
            val choices = mapOf(item.options.indices.first to option)
            val choice = InteractionBinding(item, null, null, choices, null, block)
            val result = parser.resolve(choice)
            assertNull(result.getOrNull())
            assertEquals(ProblemCode.BIND_INVALID, result.problemsOrEmpty().single().code)
        }
    }

    @Test
    fun blankPageElementsAreMalformedBeforeEitherBuildModeCanEmitThem() {
        for (pages in listOf("['']", "['   ', '  ']", "[1]")) {
            val raw = "[[doc]]\nid='d'\ntemplate='typed'\npages=$pages\n"
            val result = BindingFile.read(Files.writeString(temp.newFile().toPath(), raw))
            assertNull(result.getOrNull())
            assertEquals(ProblemCode.BIND_INVALID, result.problemsOrEmpty().single().code)
        }
    }

    @Test
    fun aSingleMatchCannotHideAnAmbiguousAnchorInAnotherSeason() {
        val root = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        val mini = assertNotNull(ManifestReader.read(root).getOrNull())
        val season = mini.manifest.seasons.first()
        val checked = checkSeason(mini, season)
        val grant =
            checked.tree.pins.pins.values
                .first()
        val point = FileGate.Point(grant.episode, "pin(${grant.pin.id})")
        val ref = SourceRef("files.toml", START)
        assertNotNull(listOf(checked).fileAnchor(point, ref))
        val repeated =
            checked.tree.episodes.map { episode ->
                if (episode.number != grant.episode) return@map episode
                val ast = assertNotNull(episode.ast)
                episode.copy(ast = ast.copy(items = ast.items + grant.pin))
            }
        val other = SeasonDef(SeasonId("other"), season.name, season.episodes)
        val ambiguous = checked.copy(tree = checked.tree.copy(season = other, episodes = repeated))
        assertNull(listOf(ambiguous, checked).fileAnchor(point, ref))
        assertNull(listOf(checked, ambiguous).fileAnchor(point, ref))
        assertNull(listOf(checked, checked).fileAnchor(point, ref))
    }

    @Test
    fun imageMustBeUnambiguousInThePackedAssetMap() {
        val photo = AssetFile("img/a.webp", "image", SIZE, "x", AssetFacts())
        val mesh = AssetFile("model/a.glb", "model", SIZE, "y", AssetFacts())
        val assets = AssetManifest(listOf(photo), emptySet(), emptyList())
        assertEquals(FileContent.Image(AssetId("a")), assets.resolveImage("a"))
        assertNull(assets.copy(files = listOf(photo, mesh)).resolveImage("a"))
        assertNull(assets.copy(files = listOf(mesh)).resolveImage("a"))
    }

    @Test
    fun malformedVisibilityCannotBecomeAlwaysVisible() {
        for (rule in listOf("true", "''", "'a b'", "{ episode = 0, anchor = 'point' }")) {
            reject(ENTRY + "visibleFrom=$rule", ProblemCode.PARSE_VALUE_INVALID)
        }
        for (anchor in listOf("pin(P1", "pin()", "event(\"prefix", "event(\"\")", "event(other)")) {
            reject(ENTRY + "visibleFrom={episode=1,anchor='$anchor'}", ProblemCode.PARSE_VALUE_INVALID)
        }
        reject(ENTRY, ProblemCode.PARSE_KEY_MISSING)
        reject(ENTRY + "visibleFrom={episode=1}", ProblemCode.PARSE_KEY_MISSING)
        reject(ENTRY + "visibleFrom={episode='1',anchor='a'}", ProblemCode.PARSE_VALUE_INVALID)
        reject(ENTRY + "visibleFrom={episode=1,anchor='a',other=1}", ProblemCode.PARSE_KEY_UNKNOWN)
    }

    @Test
    fun conflictingSourceKeysDuplicateIdsAndMissingFoldersFailClosed() {
        reject(VALID + "image='other'", ProblemCode.PARSE_KEY_UNKNOWN)
        reject(FOLDER + VALID, ProblemCode.BIND_DUPLICATE_KEY)
        reject(VALID + VALID.removePrefix(FOLDER), ProblemCode.BIND_DUPLICATE_KEY)
        reject(VALID.removePrefix(FOLDER), ProblemCode.BIND_FILE_TARGET_MISSING)
        reject("unexpected = true\n" + VALID, ProblemCode.PARSE_KEY_UNKNOWN)
        reject("file = 1", ProblemCode.PARSE_VALUE_INVALID)
        reject("folder = [true]", ProblemCode.PARSE_VALUE_INVALID)
    }

    @Test
    fun rejectsInvalidIdsDatesAndNonTextValues() {
        reject(VALID.replace("29 Feb 2024", "29 Feb 2023"), ProblemCode.PARSE_VALUE_INVALID)
        reject(VALID.replace("paper", "../paper"), ProblemCode.PARSE_VALUE_INVALID)
        reject(VALID.replace("Paper", "  "), ProblemCode.PARSE_VALUE_INVALID)
        reject(VALID.replace("doc='d'", "doc=1"), ProblemCode.PARSE_VALUE_INVALID)
    }

    private fun reject(
        raw: String,
        expected: ProblemCode,
    ) {
        val path = Files.writeString(temp.newFile().toPath(), raw)
        val result = FilesReader(assertNotNull(TomlSource.read(path).getOrNull())).read()
        assertNull(result.getOrNull())
        assertEquals(expected, result.problemsOrEmpty().single().code)
    }

    private companion object {
        const val SIZE = 1L
        const val START = 1
        const val END = 3
        const val FOLDER = "[[folder]]\nid='a'\nname='A'\n"
        const val ENTRY =
            FOLDER + """[[file]]
id='paper'
folder='a'
name='Paper'
kind='document'
date='29 Feb 2024'
doc='d'
"""
        const val VALID = ENTRY + "visibleFrom='always'\n"
    }
}
