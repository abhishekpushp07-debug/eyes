package studio.apps.evidence

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.board.BoardState
import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.board.PinFilter
import studio.apps.evidence.drop.EvidenceDockTab
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BoardInteractionTest {
    @Test
    fun oneGrantComposesExactlyOneAdditionalCard() {
        val items = sampleInventory(PAIR)
        var inventory by mutableStateOf(BoardState(items.take(ONE)))
        val composed = mutableListOf<String>()
        // Match the installed board. Only the inventory changes when a grant arrives.
        val render: @Composable (HeldPin) -> Unit = { pin ->
            SideEffect { composed += pin.key }
            EvidenceTile(pin)
        }
        withShell({
            StudioTheme { BoardContent(inventory, tile = render) }
        }) { view ->
            assertEquals(listOf(items.first().key), composed)
            inventory = BoardState(items)
            view.settleShell()
            view.shellNodes()
            assertEquals(items.map { it.key }, composed)
        }
    }

    @Test
    fun filtersAndCompactDockRetainReadableInkAndFullTouchTargets() {
        val board = BoardState(sampleInventory(PAIR))
        for (dark in listOf(true, false)) {
            var visible by mutableStateOf(true)
            var opens = NONE
            withShell({
                StudioTheme(dark = dark) {
                    val colors = Studio.colors
                    checkContrast(if (dark) colors.onPaper else colors.onAccent, colors.pin)
                    checkContrast(colors.accent, colors.surface2)
                    checkContrast(colors.onSurfaceMedium, colors.surface0)
                    Box(Modifier.fillMaxSize()) {
                        BoardContent(board)
                        EvidenceDockTab(PAIR, visible, { opens++ }, tucked = true)
                    }
                }
            }) { view ->
                val actions = view.shellNodes().filter { it.config.contains(SemanticsActions.OnClick) }
                val tabs = actions.filter { it.config.getOrNull(SemanticsProperties.Role) == Role.Tab }
                assertEquals(TABS, tabs.size)
                assertEquals(ONE, tabs.count { it.config.getOrNull(SemanticsProperties.Selected) == true })
                val threshold = MIN_DP * view.resources.displayMetrics.density
                for (action in actions) {
                    assertTrue(action.size.width >= threshold && action.size.height >= threshold)
                }
                val dock = actions.single { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }
                assertTrue(assertNotNull(dock.config[SemanticsActions.OnClick].action)())
                assertEquals(ONE, opens)
                visible = false
                view.settleShell()
                assertTrue(view.shellNodes().none { it.config.getOrNull(SemanticsProperties.Role) == Role.Button })
            }
        }
    }

    @Test
    fun anotherTabOfTheBoardOpensAtItsTop() {
        val board = BoardState(sampleInventory(MANY))
        val source = board.newest.last().source
        val first = board.filter(PinFilter.Thread(checkNotNull(source.thread))).first()
        withShell({ StudioTheme { BoardContent(board, tile = { Text(it.key, Modifier.height(TILE.dp)) }) } }) { view ->
            fun shown() = view.shellNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
            val list = view.shellNodes().single { SemanticsActions.ScrollToIndex in it.config }
            assertTrue(assertNotNull(list.config[SemanticsActions.ScrollToIndex].action)(MANY - ONE))
            view.settleShell()
            assertTrue(shown().none { it.text == first.key }, "control: he is far down")
            val tab = view.shellNodes().single { node -> node.isTab(source.label) }
            assertTrue(assertNotNull(tab.config[SemanticsActions.OnClick].action)())
            view.settleShell()
            assertTrue(shown().any { it.text == first.key }, "${shown()}")
        }
    }

    private fun SemanticsNode.isTab(label: String): Boolean =
        config.getOrNull(SemanticsProperties.Role) == Role.Tab &&
            config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true

    private fun checkContrast(
        ink: Color,
        face: Color,
    ) {
        val light = maxOf(ink.luminance(), face.luminance())
        val shade = minOf(ink.luminance(), face.luminance())
        assertTrue((light + OFFSET) / (shade + OFFSET) >= AA_TEXT)
    }

    private companion object {
        const val TABS = 6
        const val MIN_DP = 48
        const val OFFSET = 0.05f
        const val AA_TEXT = 4.5f
        const val MANY = 60
        const val TILE = 96
    }
}

private const val NONE = 0
private const val PAIR = 2
private const val ONE = 1
