package studio.script.compiler

import java.nio.file.Path
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import studio.kernel.*
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.*
import studio.script.compiler.check.transcribeGranted
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.compiler.resolve.*
import studio.script.model.ir.*

class GrantedTranscriptionTest {
    private val origin = Item.Pin(PinId("start"), "Blue", SourceRef("input", 1))
    private val pin = Item.Pin(PinId("p"), "“North road”", SourceRef("input", 2))
    private val message = Item.Message("open", "12:00", SourceRef("input", 3))

    private fun check(
        items: List<Item>,
        grant: String = "manual",
        release: Boolean = true,
        words: String = "North road",
        gate: String = "start",
    ): Outcome<studio.script.compiler.check.Transcription.Table> {
        fun row(vararg pairs: Pair<String, String>) = JsonArray(listOf(JsonObject(
            pairs.associate { it.first to JsonPrimitive(it.second) },
        )))
        val manifest = JsonObject(mapOf(
            "folder" to row("id" to "a", "name" to "A"),
            "file" to row("id" to "box", "folder" to "a", "name" to "Sheet", "date" to "1 Jan 2028",
                "kind" to "document", "doc" to "old", "visibleFrom" to gate),
        ))
        val directory = TitleSource(Outcome.Ok(TomlSource(manifest, emptyMap()))).fileDeclarations().getOrNull()!!
        val ep = SeasonEpisode(2, Ast(items))
        val tree = SeasonTree(listOf(ep), PinIndex(mapOf(origin.id to Origin(2, origin))))
        val data = JsonObject(mapOf(
            "doc" to row("id" to "old", "template" to "base"),
            "pin" to row("id" to "p", "source" to "file(box)", "grant" to grant),
        ))
        TomlSource.input = TomlSource(data, mapOf("doc[0]" to 2, "pin[0]" to 11))
        val input = BindingFile.read(Path.of("paper.toml")).getOrNull()!!
        val doc = Document("old", "base", listOf(Page(listOf(Para(listOf(words))))), DocMeta())
        return input.transcribeGranted(emptyMap(), mapOf("old" to doc), release, Anchors(tree, ep, directory))
    }

    @Test fun laterPinCannotUnlockAnEarlierManualGrant() {
        for (release in listOf(false, true)) {
            val result = check(listOf(pin, origin), release = release)
            assertNull(result.getOrNull())
            val problem = result.problemsOrEmpty().single()
            assertEquals(ProblemCode.BIND_PIN_SOURCE_UNREACHABLE, problem.code)
            assertEquals(11, problem.ref?.line)
        }
    }

    @Test fun absentGrantOriginAndAmbiguousTargetRejectTheBinding() {
        val missing = check(listOf(pin), gate = "absent").problemsOrEmpty().single()
        assertEquals(ProblemCode.BIND_PIN_SOURCE_UNREACHABLE, missing.code)
        val duplicate = check(listOf(origin, pin, pin)).problemsOrEmpty().single()
        assertEquals(ProblemCode.BIND_ANCHOR_AMBIGUOUS, duplicate.code)
    }

    @Test fun autoUsesTheBindersOwnPolicyAndStillChecksWords() {
        val table = check(listOf(pin, origin), "auto", words = "North lane").getOrNull()!!
        assertTrue(table.failed)
        assertEquals(listOf("North road"), table.rows.single().missing)
        assertEquals(listOf("North lane"), table.rows.single().actualLines)
    }

    @Test fun earlierGrantUsesOnlyThisEpisodesVocabulary() {
        val text = "North road Blue open"
        val ok = check(listOf(origin, pin, message), words = text).getOrNull()!!
        assertFalse(ok.failed)
        assertEquals("box", ok.rows.single().file)
        val changed = check(listOf(origin, pin), words = text).getOrNull()!!
        assertEquals(listOf("open"), changed.rows.single().additions)
    }

    @Test fun attachedQuotePreservesOrderEvenWhenAllWordsAreKnown() {
        val label = Item.Pin(pin.id, "सूचना‘North road’ and 「Blue」", pin.ref)
        for (release in listOf(false, true)) {
            val items = listOf(origin, Item.Message("North", message.time, message.ref), label)
            val wrong = check(items, release = release, words = "Blue North road").getOrNull()!!
            assertEquals(release, wrong.failed)
            with(wrong.rows.single()) {
                assertEquals(listOf("North road"), found)
                assertEquals(listOf("Blue"), missing)
                assertEquals(listOf("Blue North road"), actualLines)
                assertTrue(additions.isEmpty())
            }
        }
    }

    @Test fun attachedQuoteContributesItsOwnVocabularyAndStillNeedsAnEarlierGrant() {
        val label = Item.Pin(pin.id, "सूचना‘North road’ and 「Blue」", pin.ref)
        val words = "North road Blue"
        val row = check(listOf(origin, label), words = words).getOrNull()!!.rows.single()
        assertTrue(row.additions.isEmpty())
        assertEquals(listOf("North road", "Blue"), row.found)
        val err = check(listOf(label, origin), words = words).problemsOrEmpty().single()
        assertEquals(ProblemCode.BIND_PIN_SOURCE_UNREACHABLE, err.code)
        assertEquals(11, err.ref?.line)
    }
}
