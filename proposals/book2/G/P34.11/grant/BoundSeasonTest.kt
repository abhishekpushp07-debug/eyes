package studio.script.compiler.bind

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import studio.kernel.*
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.MediaTags
import studio.script.compiler.resolve.VoicePairing
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ir.*

class BoundSeasonTest {
    private val directory = FileDeclarations(listOf("a", "b").associate {
        requireNotNull(AssetId.of(it).getOrNull()) to FileEntry(FileGate.Always)
    })
    private val files = mapOf("a" to "one", "b" to "two extra").mapValues { (id, text) ->
        Document(id, "typed", listOf(Page(listOf(Para(listOf(text))))), DocMeta())
    }

    private fun accepted(
        n: Int,
        stack: Boolean,
        scalar: String = "file(b)",
        catalog: FileDeclarations = directory,
    ): Pair<SeasonEpisode, PinBinding> {
        val ref = SourceRef("example", n)
        val pin = Item.Pin(PinId("p$n"), "", if (stack) "“one” “two”" else "“two”", ref)
        val items = if (stack) listOf(pin, Item.Message("", "", "extra", false, ref)) else listOf(pin)
        val ast = EpisodeAst(n, "", StoryDate(2001, 1, n), "", items)
        val episode = SeasonEpisode(n, ast, emptyList())
        val anchors = Anchors(SeasonTree(listOf(episode)), episode, catalog)
        val single = JsonPrimitive(scalar)
        val source = if (stack) "sources" to JsonArray(listOf(JsonPrimitive("file(a)"), single))
            else "source" to single
        val block = BindingBlock(JsonObject(mapOf("id" to JsonPrimitive(pin.id.value), source)), ref)
        return episode to requireNotNull(PinBinding.read(anchors, block).getOrNull())
    }

    private val stack = accepted(1, true)
    private val single = accepted(2, false)
    private val episodes = listOf(stack.first, single.first)
    private val bindings = listOf(single.second, stack.second)

    @Test fun scalarProjectionWouldLoseTheConflict() {
        assertEquals(1, bindings.count { it.source != null })
        val tables = requireNotNull(reviewBoundPapers(episodes, bindings, files, false))
        for (table in tables) {
            assertTrue(table.failed)
            assertEquals(setOf("BIND_PIN_SOURCE_SHARED"), table.rows.single().report.errors)
        }
    }

    @Test fun sharedFileDoesNotShareEpisodeVocabulary() {
        val tables = requireNotNull(reviewBoundPapers(episodes, bindings, files, true, setOf("b")))
        assertEquals(listOf(false, true), tables.map { it.failed })
        assertEquals(listOf("extra"), tables.last().rows.single().additions["b"])
    }

    @Test fun incompleteOrStaleResolutionCannotPass() {
        assertNull(reviewBoundPapers(episodes, bindings.take(1), files, false))
        assertNull(reviewBoundPapers(episodes.take(1), bindings, files, false))
        assertNull(reviewBoundPapers(episodes, bindings + single.second, files, false))
        assertNull(reviewBoundPapers(episodes, listOf(single.second, accepted(1, true).second), files, false))
        assertNull(reviewBoundPapers(episodes + SeasonEpisode(3, null, emptyList()), bindings, files, false))
    }

    @Test fun malformedScalarReportsTheBindingLocationBeforeSeasonReview() {
        val episode = single.first
        val anchors = Anchors(SeasonTree(episodes), episode, directory)
        val ref = SourceRef("bindings.toml", 13)
        for (source in listOf(" file(b)", "file (b)", "FILE(b)", " file  (b)", "file")) {
            for (grant in listOf("manual", "auto")) {
                val block = BindingBlock(JsonObject(mapOf(
                    "id" to JsonPrimitive(single.second.pin.id.value),
                    "source" to JsonPrimitive(source),
                    "grant" to JsonPrimitive(grant),
                )), ref)
                val result = PinBinding.read(anchors, block)
                assertNull(source, result.getOrNull())
                val problem = result.problemsOrEmpty().single()
                assertEquals(ProblemCode.BIND_INVALID, problem.code)
                assertEquals(ref, problem.ref)
            }
        }
    }

    @Test fun staleMalformedScalarCannotConcealSharingWithAStack() {
        for (source in listOf(" file(b)", "file (b)", "FILE(b)", " file  (b)")) {
            val original = single.second
            val data = JsonObject(original.block.data + ("source" to JsonPrimitive(source)))
            val stale = original.copy(block = BindingBlock(data, original.block.ref))
            for (release in listOf(false, true)) {
                assertNull(source, reviewBoundPapers(episodes, listOf(stale, stack.second), files, release))
            }
        }
    }

    private fun catalog(second: FileLink) = FileDeclarations(mapOf(
        AssetId("a") to FileEntry(FileGate.Always, FileLink("doc", "first")),
        AssetId("b") to FileEntry(FileGate.Always, second),
    ))

    private val linked = files + mapOf(
        "first" to files.getValue("a").copy(id = "first"),
        "second" to files.getValue("b").copy(id = "second"),
    )

    private fun review(catalog: FileDeclarations, docs: Map<String, Document>): PinSourcesBinding.Table? {
        val (episode, binding) = accepted(1, true, catalog = catalog)
        return reviewBoundPapers(listOf(episode), listOf(binding), docs, true, directory = catalog)?.single()
    }

    @Test fun matchingDecoysCannotHideAWrongDocument() {
        val catalog = catalog(FileLink("doc", "second"))
        val changed = linked + ("second" to files.getValue("a").copy(id = "second"))
        val report = requireNotNull(review(catalog, changed))
        assertTrue(report.failed)
        assertEquals(listOf("a", null), report.rows.single().report.passages.map { it.file })
    }

    @Test fun directoryNamesSurviveEvenWithoutSameNamedDocuments() {
        val catalog = catalog(FileLink("doc", "second"))
        val table = requireNotNull(review(catalog, linked - "a" - "b"))
        assertFalse(table.failed)
        assertEquals(listOf("a", "b"), table.rows.single().report.passages.map { it.file })
        assertEquals(setOf("a", "b"), table.rows.single().additions.keys)
    }

    @Test fun linksRequireTheDeclaredKindAndMatchingDocumentIdentity() {
        val catalog = catalog(FileLink("doc", "second"))
        assertNull(review(catalog, linked - "second"))
        assertNull(review(catalog, linked + ("second" to files.getValue("b"))))
        assertNull(review(catalog(FileLink("image", "second")), linked))
    }

    @Test fun nonPaperPinHasPassageBoundariesButPlainMessagesStayLiteral() {
        val ref = SourceRef("example", 3)
        val paper = single.second.pin
        val scene = Item.Pin(PinId("scene"), "", "label‘extra’", ref)
        val literal = Item.Message("", "", scene.description, false, ref)
        for (asPin in listOf(false, true)) {
            val items = listOf(paper, if (asPin) scene else literal)
            val ast = EpisodeAst(2, "", StoryDate(2001, 1, 2), "", items)
            val episode = SeasonEpisode(2, ast, emptyList())
            val anchors = Anchors(SeasonTree(listOf(episode)), episode, directory)
            val bound = items.filterIsInstance<Item.Pin>().map { item ->
                val source = if (item === paper) "file(b)" else "scene"
                val block = BindingBlock(JsonObject(mapOf(
                    "id" to JsonPrimitive(item.id.value), "source" to JsonPrimitive(source),
                )), item.ref)
                requireNotNull(PinBinding.read(anchors, block).getOrNull())
            }
            val table = requireNotNull(reviewBoundPapers(listOf(episode), bound, files, true)).single()
            assertEquals(!asPin, table.failed)
            assertEquals(if (asPin) emptyList() else listOf("extra"), table.rows.single().additions["b"])
        }
    }

    @Test fun stackUsesOnlySpokenWordsAfterPairing() {
        val pin = stack.second.pin
        val items = listOf(
            Item.Message("12:00", "A", "[voice note, 0.10]", false, SourceRef("sample", 1)),
            Item.Message("12:00", "A", "\"extra\"", false, SourceRef("sample", 2)),
            pin,
        )
        val ast = EpisodeAst(1, "", StoryDate(2001, 1, 1), "", items)
        val pair = VoicePairing.pair(ast, MediaTags.extract(ast).value).value
        val episode = SeasonEpisode(1, pair.episode, emptyList(), pair.media)
        fun review(papers: Map<String, Document>) =
            requireNotNull(reviewBoundPapers(listOf(episode), listOf(stack.second), papers, true)).single()
        assertFalse(review(files).failed)
        val tagged = Document("a", "typed", listOf(Page(listOf(Para(listOf("one voice"))))), DocMeta())
        val report = review(files + ("a" to tagged))
        assertTrue(report.failed)
        assertEquals(listOf("voice"), report.rows.single().additions["a"])
    }
}
