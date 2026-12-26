package studio.apps.evidence

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.picker.ProofPicker
import studio.apps.evidence.picker.ProofPin
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PickerInteractionTest {
    @Test
    fun sixtyEntriesStayLazyAndAnOldTapCannotSubmitAfterSearchOrReplacement() {
        val sent = mutableListOf<String>()
        var current = true
        val picker = pickerFixture(setOf(DISABLED), { current }, sent::add)
        withShell({ PickerHost(picker) }) { view ->
            val visible = view.cards()
            assertTrue(visible.size in MIN_VISIBLE until PIN_COUNT)
            val disabled = visible.filter { it.description().contains(" $DISABLED,") }
            assertTrue(disabled.isNotEmpty())
            val marked = Lexicons.defaults.text(LexKeys.EVIDENCE_ALREADY_SHOWN)
            assertTrue(disabled.all { it.config.contains(SemanticsProperties.Disabled) && marked in it.description() })
            assertFalse(picker.select(DISABLED))
            val stale = view.clickFor("57")
            picker.search(FILTER)
            assertTrue(stale())
            assertTrue(sent.isEmpty())
            view.settleShell()
            assertTrue(view.cards().all { it.description().contains("map", true) || it.description().contains(" 59,") })
            assertTrue(
                view
                    .cards()
                    .first()
                    .description()
                    .contains(" 59,"),
            )
            assertFalse(picker.select("57"))
            val active = view.clickFor("59")
            current = false
            assertTrue(active())
            assertTrue(sent.isEmpty())
            current = true
            view.enter("")
            assertTrue(view.clickFor("59")())
            assertTrue(view.clickFor("57")())
            assertEquals(listOf("59"), sent)
        }
    }

    @Test
    fun recentAndGridCardsShowWholeLabelsBeforeAndAfterSearch() {
        val title = "Station entrance and its alternative route to the passenger platform 101"
        val pin = ProofPin("101", title, "Archived conversation")
        val other = ProofPin("102", "Ticket 102", "Gallery")
        val sent = mutableListOf<String>()
        val picker = ProofPicker(listOf(pin, other), emptySet(), listOf(pin.key, other.key), { true }, sent::add)
        withShell({
            StudioTheme(reduceMotion = true) { picker.Layer(true, {}, {}) {} }
        }) { view ->
            view.requireWholeLabels(title, title, pin.source, other.title, other.title)
            view.enter("passenger")
            view.requireWholeLabels(title, pin.source)
            assertTrue(view.clickFor(pin.key)())
            assertEquals(listOf(pin.key), sent)
        }
    }

    private fun ComposeView.requireWholeLabels(vararg expected: String) {
        val owner = getChildAt(ROOT) as RootForTest
        owner.measureAndLayoutForTest()
        val layouts = mutableListOf<TextLayoutResult>()
        for (node in owner.semanticsOwner.getAllSemanticsNodes(false)) {
            if (node.boundsInRoot.isEmpty) continue
            val read = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action ?: continue
            assertTrue(read(layouts))
        }
        val labels = layouts.filter { it.layoutInput.text.text in expected }
        assertEquals(expected.sorted(), labels.map { it.layoutInput.text.text }.sorted())
        for (layout in labels) {
            assertFalse(layout.didOverflowHeight)
            assertEquals(layout.layoutInput.text.length, layout.getLineEnd(layout.lineCount.dec()))
            repeat(layout.lineCount) { line ->
                assertFalse(layout.isLineEllipsized(line))
                val width = layout.getLineRight(line) - layout.getLineLeft(line)
                assertTrue(width <= layout.size.width + ONE_PIXEL)
            }
        }
    }

    @Test
    fun everyRecentCardFitsWhenAlignedOnANarrowPhoneAtDoubleText() {
        val pins = listOf("Gate", "Station", "Map").map { ProofPin(it, it, "Files") }
        val picker = ProofPicker(pins, emptySet(), pins.map { it.key }, { true }) { error("Unexpected choice") }
        withShell({
            CompositionLocalProvider(LocalDensity provides Density(MDPI, DOUBLE_TEXT)) {
                StudioTheme(reduceMotion = true) { picker.Layer(true, {}, {}) {} }
            }
        }) { view ->
            view.resizeShell(NARROW, SHORT)
            val row = view.shellNodes().single { it.config.contains(SemanticsProperties.HorizontalScrollAxisRange) }
            val range = row.config[SemanticsProperties.HorizontalScrollAxisRange]
            val scroll = assertNotNull(row.config[SemanticsActions.ScrollBy].action)
            for (pin in pins) {
                if (pin != pins.first()) {
                    val distance = if (pin == pins.last()) range.maxValue() else range.maxValue() / HALF
                    assertTrue(scroll(distance, START))
                    view.settleShell(SETTLE)
                }
                val card = view.cards().first { it.description().startsWith(pin.title) }
                assertEquals(row.boundsInRoot.top, card.boundsInRoot.top)
                assertEquals(card.size.width.toFloat(), card.boundsInRoot.width)
            }
        }
    }

    @Test
    fun aNewInteractionCannotInheritAQueryOrCommit() {
        val sent = mutableListOf<String>()
        var owner by mutableStateOf(pickerFixture(deliver = sent::add))
        withShell({ PickerHost(owner) }) { view ->
            view.enter("absent")
            assertTrue(view.cards().isEmpty())
            owner = pickerFixture(deliver = sent::add)
            view.settleShell()
            assertEquals("", owner.query)
            assertTrue(view.clickFor("57")())
            assertEquals(listOf("57"), sent)
        }
    }
}

private fun SemanticsNode.description(): String =
    config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString()

private fun ComposeView.cards(): List<SemanticsNode> = shellNodes().filter { it.description().contains(", ") }

private fun ComposeView.clickFor(id: String): () -> Boolean {
    val card = cards().first { it.description().contains(" $id,") }
    return assertNotNull(card.config[SemanticsActions.OnClick].action)
}

private fun ComposeView.enter(text: String) {
    val box = shellNodes().single { it.config.contains(SemanticsActions.SetText) }
    val set = assertNotNull(box.config[SemanticsActions.SetText].action)
    assertTrue(set(AnnotatedString(text)))
    settleShell()
}

private const val NARROW = 360
private const val SHORT = 640
private const val MDPI = 1f
private const val DOUBLE_TEXT = 2f
private const val START = 0f
private const val HALF = 2f
private const val SETTLE = 32
private const val ONE_PIXEL = 1f
private const val ROOT = 0
private const val MIN_VISIBLE = 4
