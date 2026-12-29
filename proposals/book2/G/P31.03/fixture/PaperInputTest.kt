package studio.script.compiler.bind

import kotlinx.serialization.json.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.kernel.Outcome
import studio.kernel.SourceRef
import studio.script.compiler.read.TomlSource
import studio.script.model.ir.Annotation
import studio.script.model.ir.Hand
import studio.script.model.ir.Para
import java.nio.file.Path

class PaperInputTest {
    private fun obj(vararg pairs: Pair<String, JsonElement>) = JsonObject(mapOf(*pairs))
    private fun text(value: String) = JsonPrimitive(value)
    private fun number(value: Int) = JsonPrimitive(value.toString(), false)
    private fun array(vararg values: JsonElement) = JsonArray(values.toList())
    private val templates = mapOf("base" to DocBindingV2.Template(fields = true, columns = 3))
    private val para = obj("kind" to text("para"), "number" to text("auto"), "words" to array(text("a"), text("b")))
    private val note = obj("words" to array(text("N")), "ink" to text("blue"))
    private val positions = mapOf(
        "doc[0]" to 2, "doc[0].block[0]" to 5, "doc[0].block[1]" to 8, "doc[0].block[2]" to 11,
        "doc[0].annotation[0]" to 14, "doc[0].block[3]" to 17, "doc[0].block[4]" to 20,
    )

    private fun read(vararg entries: Pair<String, JsonElement>, lines: Map<String, Int> = positions): Outcome<BindingFile> {
        val doc = obj("id" to text("f"), "template" to text("base"), "pin" to text("p"), *entries)
        TomlSource.input = TomlSource(obj("doc" to array(doc)), lines)
        return BindingFile.read(Path.of("paper.toml"))
    }

    private fun Outcome<BindingFile>.paper() = getOrNull()!!.blocks("doc").single().paper

    @Test fun positionedTablesKeepNoteBeforeNextPage() {
        val heading = obj("kind" to text("heading"), "words" to array(text("H")))
        val next = JsonObject(para + ("page" to number(2)))
        val signature = obj("kind" to text("signature"), "words" to array(text("S")), "hand" to text("hand_a"))
        val input = read(
            "block" to array(heading, para, para, next, signature),
            "annotation" to array(note), "meta" to obj("author" to text("")), "stub" to number(2),
        ).paper()!!
        val doc = input.bind(templates).getOrNull()!!
        assertEquals(9, doc.indexedLines().size)
        assertEquals(4, doc.totalPages)
        assertEquals("", doc.meta.author)
        assertEquals(Annotation(listOf("N"), Hand.HAND_B, "blue"), doc.pages.first().blocks.last())
        assertEquals("auto", (doc.pages.last().blocks.first() as Para).number)
        assertEquals(Hand.HAND_A, doc.pages.last().blocks.last().hand)
    }

    @Test fun rowDiagnosticUsesOriginalTableLineAfterAnnotation() {
        val row = obj("kind" to text("row"), "cells" to array(text("1"), text(""), text("3"), text("4")))
        val input = read("block" to array(para, para, para, row), "annotation" to array(note)).paper()!!
        val issue = input.bind(templates).problemsOrEmpty().single()
        assertEquals("BIND_DOC_ROW_CELLS", issue.message)
        assertEquals(SourceRef("paper.toml", 17), issue.ref)
    }

    @Test fun legacyPagesKeepOldValidationAndCannotMixWithBlocks() {
        val pages = "pages" to array(text("a"))
        assertNull(read(pages).paper())
        assertNull(read(pages, "block" to array(para)).getOrNull())
        assertNull(read("pages" to array(number(1))).getOrNull())
    }

    @Test fun rejectCoercionMissingLocationsAndUnknownKeys() {
        val blocks = "block" to array(para)
        assertNull(read(blocks, "stub" to text("3")).getOrNull())
        assertNull(read(blocks, lines = emptyMap()).getOrNull())
        val same = positions + ("doc[0].annotation[0]" to 5)
        assertNull(read(blocks, "annotation" to array(note), lines = same).getOrNull())
        assertNull(read("block" to array(JsonObject(para + ("page" to number(3))))).getOrNull())
        assertNull(read("block" to array(JsonObject(para + ("cells" to array(text("x")))))).getOrNull())
        assertNull(read("block" to array(JsonObject(para + ("words" to array(number(1)))))).getOrNull())
        val unknown = read(blocks, "meta" to obj("other" to text(""))).paper()!!.bind(templates)
        assertEquals("BIND_DOC_META_KEY", unknown.problemsOrEmpty().single().message)
    }

    @Test fun blankFieldsAndCellsSurviveButUnattachedNotesDoNot() {
        val field = obj("kind" to text("field"), "label" to text("A"), "value" to text(""))
        val row = obj("kind" to text("row"), "cells" to array(text("1"), text(""), text("3")))
        val input = read("block" to array(field, row)).paper()!!
        assertEquals(listOf("A\t", "1\t\t3"), input.bind(templates).getOrNull()!!.indexedLines().map { it.text })
        val first = read("block" to array(field), "annotation" to array(note),
            lines = positions + ("doc[0].annotation[0]" to 3)).paper()!!
        assertEquals("BIND_DOC_ANNOTATION", first.bind(templates).problemsOrEmpty().single().message)
    }
}
