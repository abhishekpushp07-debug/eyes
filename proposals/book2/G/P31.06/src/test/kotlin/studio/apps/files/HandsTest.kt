package studio.apps.files

import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test
import studio.apps.files.doc.*
import studio.script.model.ir.Annotation
import studio.script.model.ir.DocMeta
import studio.script.model.ir.Document
import studio.script.model.ir.Hand
import studio.script.model.ir.Page
import studio.script.model.ir.Para

class HandsTest {
    private val params = TemplateParams("letter", Margins(4, 3, 6, 2), FontRole.MONOSPACE, Numbering.BRACKET)
    private val slots = TemplateEngine(mapOf("note" to params), TextHeight { _, _ -> 10 }).measure(
        Document("f", "note", listOf(Page(listOf(
            Para(listOf("a"), hand = Hand.HAND_A, ink = "black"),
            Annotation(listOf("b", "c"), hand = Hand.HAND_B, ink = "blue"),
        ))), DocMeta()), 120, 1f,
    ).sheets.single().lines.flatMap { it.slots }

    @Test fun missingCursiveKeepsTwoHandsDistinct() {
        val hands = Hands { it == "casual" }
        val a = hands.style(slots.first())
        val b = hands.style(slots.last())
        assertEquals("serif", a.family)
        assertTrue(a.italic)
        assertEquals("casual", b.family)
        assertNotEquals(a, b)
    }

    @Test fun startupProbesEachFamilyOnceAcrossAllAvailabilityStates() {
        for (cursive in listOf(false, true)) for (casual in listOf(false, true)) {
            val probes = mutableListOf<String>()
            val hands = Hands {
                probes.add(it)
                if (it == "cursive") cursive else casual
            }
            repeat(5) {
                val a = hands.style(slots.first())
                val b = hands.style(slots.last())
                assertEquals(if (cursive) "cursive" else "serif", a.family)
                assertEquals(if (casual) "casual" else "serif", b.family)
                if (!cursive && !casual) {
                    assertTrue(a.italic && b.italic)
                    assertNotEquals(a.skewX, b.skewX)
                    assertNotEquals(a.spacingEm, b.spacingEm)
                }
            }
            assertEquals(listOf("cursive", "casual"), probes)
        }
    }

    @Test fun laterInkHasAStableBlockTransformAcrossReopenAndLineBreaks() {
        val hands = Hands { true }
        val note = hands.place(slots.first(), 41L)
        val annotation = hands.place(slots[1], 42L)
        assertEquals("black", note.ink)
        assertEquals("cursive", note.style.family)
        assertEquals(InkPlacement(note.style, "black"), note)
        assertEquals("blue", annotation.ink)
        assertEquals("casual", annotation.style.family)
        assertTrue(abs(annotation.rotationDegrees) in .5f..1.5f)
        assertTrue(annotation.dxDp in 1f..3f && abs(annotation.dyDp) <= .5f)
        assertEquals(annotation, Hands { true }.place(slots.last(), 42L))
        assertNotEquals(annotation, hands.place(slots.last(), 43L))
    }

    @Test fun typedRolesPreserveTheThemeInkAndCustomTokens() {
        val hands = Hands { false }
        for (ink in listOf(null, "blue", "black", "pencil", "accent-1")) {
            val typed = slots.first().copy(hand = Hand.TYPED, ink = ink)
            assertEquals(InkPlacement(HandStyle("monospace"), ink), hands.place(typed, 0L))
            assertEquals("serif", hands.style(typed.copy(face = FontRole.SERIF)).family)
            assertEquals("sans-serif", hands.style(typed.copy(face = FontRole.SANS_SERIF)).family)
        }
    }
}
