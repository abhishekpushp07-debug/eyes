package studio.surfaces.paper

import android.view.View
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.unit.dp
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.surfaces.SpokenScreen
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Two typed pages for somebody who listens, through the tree that Android hands to a screen reader. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class MachineReaderTest {
    private lateinit var view: View

    @Before
    fun readerOn() = reader(true)

    @After
    fun readerOff() = reader(false)

    @Test
    fun eachPageIsOneStopWithItsTitleAndThenItsLines() =
        play {
            val lines = PaperSample.letter.filter(String::isNotEmpty)

            fun page(
                name: String,
                written: List<String>,
                count: String,
            ) = written.mapIndexed { at, line -> "${at.inc()}$count $line" }.joinToString("\n", "$name. ")
            val pages = listOf(page("Letter", lines, "."), page("Statement", lines.reversed(), ")"))
            assertEquals(pages, heard().filter { told -> lines.any { it in told } })
        }

    @Test
    fun aBoxNamesItsHabitAndSaysWhetherItIsKept() =
        play {
            fun box() = stops().single { it.told == "Keep: Left margin" }
            for (state in listOf("Not kept", "Kept", "Not kept")) {
                assertEquals(state, box().node?.stateDescription)
                assertTrue(box().does(AccessibilityAction.ACTION_CLICK))
            }
            assertEquals(emptyList(), heard().filter { it == "Keep" })
        }

    /** Past the last habit in sight a reader asks the list to move on, as he does in every list. */
    @Test
    fun whoGoesOnComesToEveryHabit() =
        play {
            val all =
                listOf(
                    "Left margin",
                    "Line gap",
                    "After a full stop",
                    "A low letter",
                    "A pale letter",
                    "Counting paragraphs",
                )
            val met = linkedSetOf<String>()

            fun meet() = met.addAll(all.filter { name -> heard().any { it.startsWith("$name.") } })
            meet()
            assertTrue(met.size < all.size, "$met")
            while (stops().last { it.node?.isScrollable == true }.does(AccessibilityAction.ACTION_SCROLL_FORWARD)) {
                advance(LONG)
                meet()
                assertTrue(heard().any { it == "Keep: ${met.last()}" }, "$met")
            }
            assertEquals(all, met.toList())
        }

    /** Where a reader stops, and what he is told there. */
    private inner class Stop(
        val id: Int,
        private val inside: List<Int>,
    ) {
        private val provider = assertNotNull(view.accessibilityNodeProvider)
        val node: AccessibilityNodeInfo? = provider.createAccessibilityNodeInfo(id)
        val told: String =
            node?.words() ?: inside.firstNotNullOfOrNull { provider.createAccessibilityNodeInfo(it)?.words() }.orEmpty()

        fun does(action: AccessibilityAction): Boolean =
            node?.actionList.orEmpty().any { it.id == action.id } && provider.performAction(id, action.id, null)

        private fun AccessibilityNodeInfo.words() = (contentDescription ?: text)?.toString()?.takeIf(String::isNotEmpty)
    }

    /** What lies outside of its list has no node. Words of a button stand in a node of their own inside it. */
    private fun SpokenScreen.stops(): List<Stop> {
        val here = nodes()
        val parts =
            (view as RootForTest)
                .semanticsOwner
                .getAllSemanticsNodes(
                    mergingEnabled = false,
                ).associateBy { it.id }
        return here
            .map { Stop(it.id, listOf(it.id + DESCRIBED) + parts.getValue(it.id).inner()) }
            .filter { it.node != null }
    }

    private fun SemanticsNode.inner(): List<Int> = children.flatMap { listOf(it.id) + it.inner() }

    private fun SpokenScreen.readAloud() = stops().filter { it.node?.isScreenReaderFocusable == true }.map { it.told }

    private fun play(game: SpokenScreen.() -> Unit) =
        spokenScreen(
            {
                view = LocalView.current
                CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                    Box(Modifier.wrapContentSize(Alignment.TopStart).size(WIDE.dp, HIGH.dp)) {
                        PaperSample.desk(PaperSample.machines).paperTool()
                    }
                }
            },
            game,
        )

    private fun reader(on: Boolean) {
        val manager = RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java)
        with(shadowOf(checkNotNull(manager))) {
            setEnabled(on)
            setTouchExplorationEnabled(on)
        }
    }

    private companion object {
        const val WIDE = 360
        const val HIGH = 560
        const val LONG = 600L

        /** Compose gives the description of a button to a child that it makes up, under this number past its own. */
        const val DESCRIBED = 2_000_000_000
    }
}
