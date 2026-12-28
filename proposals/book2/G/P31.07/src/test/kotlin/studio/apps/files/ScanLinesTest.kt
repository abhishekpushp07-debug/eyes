package studio.apps.files

import org.junit.Assert.*
import org.junit.Test
import studio.apps.files.doc.*
import studio.apps.files.scan.*
import studio.script.model.ir.*

class ScanLinesTest {
    private val paper = Document("f", "plain", listOf(Page(listOf(Para(listOf("a", "b", "c", "d"))))), DocMeta())
    private val boxes = List(4) { Region(.1, it / 4.0, .9, (it + 1) / 4.0) }
    private val transcript = ScanLines(paper, 1, boxes)
    private val third = LineTarget("f", 3)
    private var question: LineTarget? = third
    private val submitted = mutableListOf<LineTarget>()
    private val actions = object : LineActions {
        override fun available(target: LineTarget) =
            if (target == question) setOf(LineAction.MARK_WORDS, LineAction.SAVE, LineAction.ANSWER)
            else setOf(LineAction.MARK_WORDS, LineAction.SAVE)

        override fun dispatch(target: LineTarget, action: LineAction): Boolean {
            if (action != LineAction.ANSWER || target != question) return false
            submitted.add(target)
            question = null
            return true
        }
    }
    private val page = ScanPage(transcript, "image", true, actions)
    private val template = TemplateEngine(mapOf(
        "plain" to TemplateParams("typed", Margins(1, 1, 1, 1), FontRole.MONOSPACE, Numbering.BRACKET)
    ), TextHeight { _, _ -> 12 })

    @Test fun tapSelectsTheThirdRegionAndSubmitsOnceWhenListed() {
        assertNull(page.outline)
        assertTrue(page.tap(.5, .6))
        assertEquals(third, page.selected)
        assertEquals(boxes[2], page.outline)
        assertTrue(page.tap(.6, .64))
        assertEquals(listOf(third), submitted)
        assertFalse(page.perform(LineAction.ANSWER))
        assertNull(page.fallback(template, 100, 1f))
    }

    @Test fun longPressOffersTheSameActionsAsTypedSelectionWithoutSubmitting() {
        assertTrue(page.longPress(.5, .5))
        val typed = ScanPage(transcript, null, true, actions)
        assertTrue(typed.select(third))
        assertEquals(typed.available(), page.available())
        assertTrue(LineAction.ANSWER in page.available())
        question = null
        assertFalse(page.perform(LineAction.ANSWER))
        assertTrue(page.tap(.3, .1))
        assertEquals(LineTarget("f", 1), page.selected)
        assertTrue(submitted.isEmpty())
    }

    @Test fun fallbackKeepsTheSameTextAndIndexesWithoutDrawingPictureRegions() {
        for (dev in listOf(true, false)) {
            val typed = ScanPage(transcript, null, dev, actions)
            val sheet = requireNotNull(typed.fallback(template, 100, 1.3f))
            assertEquals(transcript.lines.map { it.target.line }, sheet.lines.map { it.source })
            assertEquals(transcript.lines.map { it.words }, sheet.lines.map { it.slots.single().text })
            assertEquals(dev, typed.showPictureOwed)
            assertFalse(typed.tap(.5, .6))
            assertTrue(typed.openSearchHit(third))
            assertNull(typed.outline)
        }
    }

    @Test fun searchOutlinesOnlyAnExactHitWithoutSelectingOrActing() {
        assertFalse(page.openSearchHit(LineTarget("other", 3)))
        assertFalse(page.openSearchHit(LineTarget("f", 5)))
        assertNull(page.outline)
        assertTrue(page.openSearchHit(third))
        assertNull(page.selected)
        assertEquals(boxes[2], page.outline)
        assertTrue(page.available().isEmpty())
        page.clear()
        assertNull(page.outline)
        assertTrue(submitted.isEmpty())
    }

    @Test fun edgesGapsAndBadCoordinatesCannotSubmitTheWrongTarget() {
        assertEquals(third, transcript.hit(.1, .5)?.target)
        assertEquals(LineTarget("f", 4), transcript.hit(.2, 1.0)?.target)
        for (x in listOf(Double.NaN, Double.POSITIVE_INFINITY, -.1, .09, .9, 1.0)) {
            assertFalse(page.tap(x, .6))
        }
        assertFalse(page.tap(.2, Double.NaN))
        assertNull(page.selected)
        assertTrue(submitted.isEmpty())
    }

    @Test fun owedPartialOrInvalidRegionsUseTheFallbackWithoutMisroutingPresses() {
        val invalid = boxes.toMutableList().apply { set(1, get(1).copy(top = Double.NaN)) }
        for (regions in listOf(emptyList(), boxes.take(2), boxes.reversed(), invalid)) {
            val view = ScanPage(ScanLines(paper, 1, regions), "image", true, actions)
            assertNull(view.image)
            assertTrue(view.showPictureOwed)
            assertNotNull(view.fallback(template, 100, 1f))
            assertFalse(view.tap(.1, .55))
        }
    }

    @Test fun sideBySideRowsUseDecimalCentersAndDocumentWideAddresses() {
        val rows = Page(listOf(Row(listOf("a", "b")), Rule(), Row(listOf("c", "d"))))
        val second = paper.copy(pages = paper.pages + rows)
        val regions = listOf(Region(0.0, .2, .4, .4), Region(.5, .1, 1.0, .5))
        val scan = ScanLines(second, 2, regions)
        assertEquals(LineTarget("f", 5), scan.hit(.1, .3)?.target)
        assertEquals("c\td", scan.hit(1.0, .3)?.words)
        assertFalse(ScanLines(second, 2, regions.reversed()).mapped)
        val typed = ScanPage(scan, null, false, actions)
        assertEquals(listOf(5, 6), typed.fallback(template, 100, 1f)?.lines?.mapNotNull { it.source })
    }
}
