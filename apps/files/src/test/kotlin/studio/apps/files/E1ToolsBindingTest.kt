package studio.apps.files

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.search.FileSearch
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import kotlin.test.Test

/** Read the same compiled packs that are consumed by the player. No story text enters test diagnostics. */
internal class E1ToolsBindingTest {
    private val titleId = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
    private val root = "build/titles/$titleId"
    private val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$root/title.pack")).getOrNull())
    private val pack = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$root/s1/e01.pack")).getOrNull())

    @Test
    fun onlyTheThreeCaseHeadingsOpenAndTheirPagesReconstructThePin() {
        val listed = checkNotNull(title.files).files
        val source = pack.pins.first().description
        val headings = CASE.findAll(source).map { it.value }.toList()
        check(headings.size == THREE && headings == listed.map { it.details.name })
        val pages =
            listed.map { file ->
                val gate = file.visibleFrom as FileVisibility.AtAnchor
                val doc = file.source as FileContent.Document
                check(doc.origin == gate.origin && doc.origin.episode == pack.header.episode)
                check(gate.pc in pack.ops.indices && doc.lineCount > ZERO)
                val entries = pack.direction.getValue("doc.${doc.id}").getValue("pages") as JsonArray
                (entries.single() as JsonPrimitive).content
            }
        check(source == pages.joinToString(" "))
    }

    @Test
    fun theTwoNamesInTheFilesQuestionHaveNoFileButRemainInTheExistingPage() {
        val app = title.manifest.apps.single { it.kind == "files" }
        val start = pack.ops.indexOfFirst { it is Op.Enter && it.context == OpContext.InApp(app.id) }
        check(start >= ZERO)
        val ask =
            pack.ops
                .drop(start.inc())
                .takeWhile { it !is Op.Enter }
                .filterIsInstance<Op.Ask>()
                .single()
        val prompt = pack.interactions[ask.interaction].prompt
        val (first, second) = checkNotNull(MISSING.find(prompt)).destructured
        check(first != second)
        val directory = checkNotNull(title.files)
        val names = FileSearch(directory) { emptyList() }
        val contents =
            FileSearch(directory) { file ->
                pack.documentPages(file.source as FileContent.Document).flatMap { it.lines.map { row -> row.text } }
            }
        for (file in directory.files) check(names.find(file.details.name) == listOf(file.id))
        for (name in listOf(first, second)) {
            check(names.find(name).isEmpty())
            val match = contents.firstLines(name).entries.single()
            check(match.key == directory.files.last().id && match.value > ZERO)
        }
    }

    @Test
    fun eachToolHasAnExplicitPresentationAndSearchUsesThreeDifferentMessages() {
        val tools = pack.interactions.filter { it.present == Presentation.TOOL }
        check(tools.map { it.tool }.toSet() == setOf("clock", "compare", "search"))
        check(tools.size == THREE)
        val bound = tools.count { tool -> tool.options.isNotEmpty() && tool.options.all { it.targets.isNotEmpty() } }
        check(bound == THREE)
        val search = tools.single { it.tool == "search" }
        val messages = search.options.map { it.targets.single() as Target.Message }
        check(messages.distinct().size == THREE && messages.all { it.fragment.isNotBlank() })
        val clock = tools.single { it.tool == "clock" }
        val index = pack.interactions.indexOf(clock)
        val pc = pack.ops.indexOfFirst { it is Op.Ask && it.interaction == index }
        val metadata = pack.direction.getValue("choice.$pc")
        val info = pack.infoPages.single()
        check(metadata["artifact"] == JsonPrimitive("info(${info.thread.value})"))
        check(metadata["clockDeduction"] == JsonPrimitive(true))
        check(clock.options.size == THREE && clock.options.all { it.targets.single() is Target.Pick })
    }

    private companion object {
        const val THREE = 3
        const val ZERO = 0
        val MISSING = Regex("""^(\S+) and (\S+) .+ no file\b""")
        val CASE = Regex("""\b[A-Z][a-z]+ [a-z]\. [A-Z]\. [^,:]+, \d{4}(?=[:.])""")
    }
}
