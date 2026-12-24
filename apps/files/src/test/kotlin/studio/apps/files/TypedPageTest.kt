package studio.apps.files

import studio.apps.files.doc.DocTemplates
import studio.apps.files.doc.DocumentFace
import studio.apps.files.doc.PageMargins
import studio.apps.files.doc.ParagraphNumbering
import studio.apps.files.doc.TemplateAlias
import studio.apps.files.doc.TypedPage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TypedPageTest {
    @Test
    fun lineIdentityAndUnalteredTextAreIndependentOfTemplate() {
        val paragraphs = listOf("A\nB", "C", "D", "E", "F", "G")
        val plain = TypedPage(DocTemplates.resolve("plain"), paragraphs)
        val typed = TypedPage(DocTemplates.resolve("typewriter"), paragraphs)
        assertEquals(plain.lines.indices.toList(), typed.lines.map { it.index })
        assertEquals(paragraphs.flatMap { it.lines() }, typed.lines.map { it.text })
        assertEquals("1) ", typed.lines.first().prefix)
        assertEquals("", typed.lines[CONTINUATION].prefix)
        assertEquals("6) ", typed.lines.last().prefix)
        assertTrue(plain.lines.all { it.prefix.isEmpty() })
        assertTrue(typed.template.footerLine)
        assertTrue(typed.template.margins.left > plain.template.margins.left)
    }

    @Test
    fun aliasesCanOverrideNumberingAndHeaderWithoutInvalidMarginsEscaping() {
        val invalid = PageMargins(Float.NaN, Float.NaN, Float.NaN, Float.NaN)
        val alias = TemplateAlias("typewriter", invalid, ParagraphNumbering.PERIOD, "Sample")
        val template = DocTemplates.resolve("fixture", mapOf("fixture" to alias))
        assertEquals(DocumentFace.MONOSPACE, template.face)
        assertEquals("Sample", template.header)
        assertEquals("1. ", TypedPage(template, listOf("Text")).lines.single().prefix)
        assertTrue(template.margins.valid)
        assertEquals(DocumentFace.SERIF, DocTemplates.resolve("unknown").face)
    }

    @Test
    fun changingTheSourceOrAnAliasCannotChangeVisibleOrSpokenLines() {
        val input = mutableListOf("A\nB", "C")
        val aliases = mutableMapOf("note" to TemplateAlias("typewriter", header = "Original"))
        val page = TypedPage(DocTemplates.resolve("note", aliases), input)

        input.clear()
        aliases["note"] = TemplateAlias("plain", header = "Changed")
        page.lines.builder().clear()

        assertEquals("Original", page.template.header)
        assertEquals(listOf("A", "B", "C"), page.lines.map { it.text })
        assertEquals(listOf("1) ", "", "2) "), page.lines.map { it.prefix })
        assertEquals(page.lines.indices.toList(), page.lines.map { it.index })
    }

    private companion object {
        const val CONTINUATION = 1
    }
}
