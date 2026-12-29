package studio.apps.evidence

import org.junit.Assert.*
import org.junit.Test
import studio.apps.evidence.pin.PaperPin
import studio.apps.evidence.pin.PaperPin.*
import studio.apps.evidence.pin.PaperPin.Target
import studio.apps.evidence.pin.StackPin
import studio.apps.evidence.pin.StackPin.*

internal fun stackBoard(anchor: Target = Target("b", 1, 2), render: () -> Art<String>? = {
    Art("fan", mapOf("a" to "A", "b" to "B", "c" to "C"))
}): PaperPin<Art<String>> {
    val documents = listOf("a", "b", "c").map {
        Document(it, "same", "typed", listOf(
            Page(1, listOf(Line(1, "X", "mono"), Line(2, "Y", "mono"))),
            Page(7, listOf(Line(11, "Z", "mono"))),
        ))
    }
    val pin = Pin("a", listOf(FileStart("c"), anchor, FileStart("a")))
    return PaperPin(documents, listOf(pin, Pin("s", listOf(FileStart("a")))), Size(10, 15)) { _, _ -> render() }
}

internal class StackPinTest {
    private val board = stackBoard()
    private val stack = StackPin(board, "a", "X")

    @Test fun threeSeparateExhibitsAndTwoDistinctKindsOfAttachment() {
        assertEquals(listOf(File("c"), File("b"), File("a")), stack.exhibits)
        val picker = stack.Picker(true, true)
        val sent = mutableListOf<Choice>()
        assertTrue(picker.choose(picker.whole!!, sent::add))
        assertTrue(picker.files.isEmpty())
        picker.expanded = true
        assertTrue(picker.choose(picker.files.last(), sent::add))
        assertEquals(listOf(Whole("a"), File("a")), sent)
    }

    @Test fun collapsedForeignAndIneligibleChoicesDoNotAttach() {
        val files = stack.Picker(false, true)
        files.expanded = true
        val shown = files.files.first()
        assertNull(files.whole)
        files.expanded = false
        assertFalse(files.choose(shown) { error("Collapsed") })
        files.expanded = true
        assertFalse(files.choose(shown) { error("Old opening") })
        assertFalse(files.choose(stack.exhibits.first()) { error("Tray") })
        val other = stack.Picker(false, true)
        other.expanded = true
        assertFalse(files.choose(other.files.first()) { error("Foreign") })
        val pins = stack.Picker(true, false)
        pins.expanded = true
        assertFalse(pins.expanded)
        assertFalse(pins.choose(files.files.first()) { error("Pin only") })
        assertFalse(files.choose(pins.whole!!) { error("Files only") })
        assertFalse(files.choose(files.files.first()) { false })
    }

    @Test fun detailOpensExactAnchorsAndCreatesOnlyOneNewPlayerPin() {
        val papers = stack.details()!!.map { it.first }
        val opened = mutableListOf<Target>()
        for (paper in papers) assertTrue(stack.open(paper) { opened.add(it) })
        assertEquals(listOf(Target("c", 1, 1), Target("b", 1, 2), Target("a", 1, 1)), opened)
        val created = mutableListOf<Pin>()
        assertFalse(stack.pin(papers[1].copy(), "p", created::add))
        assertFalse(stack.pin(papers[1], "a", created::add))
        assertTrue(stack.pin(papers[1], "p", created::add))
        assertEquals(Pin("p", listOf(opened[1]), Origin.LINE), created.single())
        assertEquals(papers, board.details("a"))
        assertEquals(3, stack.card()!!.stackSize)
    }

    @Test fun noSingleMissingOrIncompleteStackIsPresented() {
        for (id in listOf("s", "missing")) {
            assertThrows(IllegalArgumentException::class.java) { StackPin(board, id, "X") }
        }
        val broken = StackPin(stackBoard { Art("fan", mapOf("c" to "C")) }, "a", "X")
        assertNull(broken.card())
        assertNull(broken.details())
        assertFalse(stack.open(board.details("s").single()) { error("Wrong pin") })
    }

    @Test fun restoreReissuesActionsEvenOnACachedBoardAndUsesOnlyTheCurrentExactAnchor() {
        val old = stack.details()!![1].first
        val cached = StackPin(board, "a", "X")
        val current = cached.details()!![1].first
        assertEquals(old, current)
        assertFalse(cached.open(old) { error("old visit") })
        assertFalse(cached.pin(old, "p") { error("old visit") })
        assertTrue(cached.open(current) { assertEquals(Target("b", 1, 2), it) })

        val anchor = Target("b", 7, 11)
        val restored = StackPin(stackBoard(anchor), "a", "X")
        val shown = restored.details()!![1].first
        assertFalse(restored.open(current) { error("old line") })
        assertFalse(restored.pin(current, "p") { error("old line") })
        assertTrue(restored.open(shown) { assertEquals(anchor, it) })
        assertTrue(restored.pin(shown, "p") { it == Pin("p", listOf(anchor), Origin.LINE) })
    }

    @Test fun retainedPanelRejectsLateClosuresOnTheOriginalStackAndPicker() {
        val panel = Panel()
        val first = StackPin(board, "a", "X", panel)
        val old = first.details()!![1].first
        val picker = first.Picker(true, true) { error("stale lookup") }
        picker.expanded = true
        val restored = StackPin(board, "a", "X", panel)
        val current = restored.details()!![1].first
        assertEquals(old, current)
        assertNull(first.details())
        assertFalse(first.open(old) { error("stale file") })
        assertFalse(first.pin(old, "p") { error("stale line") })
        assertFalse(picker.choose(picker.whole!!) { error("stale pin") })
        assertFalse(picker.choose(picker.files.last()) { error("stale file") })
        assertTrue(restored.pin(current, "p") { it == Pin("p", listOf(Target("b", 1, 2)), Origin.LINE) })
        val live = restored.Picker(true, true)
        assertTrue(live.choose(live.whole!!) { it == Whole("a") })
        panel.clear()
        assertFalse(restored.open(current) { error("closed") })
        assertFalse(live.choose(live.whole) { error("closed") })
    }

    @Test fun questionReplacementAndDismissalRetireTheWholeChoiceEvenDuringEligibility() {
        lateinit var next: StackPin<String>.Picker
        val before = stack.Picker(true, true) {
            next = stack.Picker(true, true)
            true
        }
        assertFalse(before.choose(before.whole!!) { error("question changed") })
        before.dismiss()
        assertFalse(before.choose(before.whole) { error("retired") })
        assertTrue(next.choose(next.whole!!) { it == Whole("a") })
        next.dismiss()
        assertFalse(next.choose(next.whole!!) { error("closed") })
    }

    @Test fun liveChecksCannotReplayASelectionOrReopenTheSameFile() {
        lateinit var picker: StackPin<String>.Picker
        picker = stack.Picker(true, true) {
            assertFalse(picker.choose(it) { error("nested choice") })
            if (it is File) {
                picker.expanded = false
                picker.expanded = true
            }
            it is File
        }
        picker.expanded = true
        assertFalse(picker.choose(picker.files.last()) { error("old expansion") })
        assertFalse(picker.choose(picker.whole!!) { error("ineligible") })
    }

    @Test fun replacementDuringImageRenderingCannotPublishTheRetiredDetails() {
        val panel = Panel()
        val first = StackPin(stackBoard {
            panel.clear()
            Art("fan", mapOf("a" to "A", "b" to "B", "c" to "C"))
        }, "a", "X", panel)
        assertNull(first.details())
        assertNull(first.card())
    }

    @Test fun retryAfterMissingImageCachesFanAndMiniaturesTogether() {
        var renders = 0
        val images = mutableMapOf("a" to "A", "b" to "B", "c" to "C")
        val pin = StackPin(stackBoard { if (++renders == 1) null else Art("fan", images) }, "a", "X")
        assertNull(pin.card())
        val card = pin.card()
        images.clear()
        assertSame(card, pin.card())
        assertEquals(listOf("C", "B", "A"), pin.details()!!.map { it.second })
        assertEquals(2, renders)
    }
}
