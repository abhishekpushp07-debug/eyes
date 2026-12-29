package studio.surfaces

import android.os.Handler
import android.os.Looper
import android.view.View.MeasureSpec
import android.view.ViewGroup.LayoutParams
import androidx.activity.ComponentActivity
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions as Actions
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties as Props
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.android.asCoroutineDispatcher
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.surfaces.clock.ClockLanes
import studio.surfaces.clock.ClockModel
import studio.surfaces.clock.ClockModel.Lane
import studio.surfaces.clock.ClockModel.Mark
import studio.surfaces.cross.GatherBoard
import studio.surfaces.lists.LinkerCarry
import studio.surfaces.lists.ListLinker
import studio.surfaces.lists.ListLinker.Column
import studio.surfaces.lists.ListLinker.Row
import studio.surfaces.tool.PictureRows.Span
import java.time.Duration

/** Synthetic questions. Every input comes from a mounted, merged Compose semantics node. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], manifest = Config.NONE)
internal class ForensicsScreenTest {
    private val spoken = mutableListOf<String>()
    private val words = ForensicsA11y.Lexicon(
        "From here", "To here", "Choose row", "Tie selected", "Untie", "Send", "Confirm", "Cannot be changed",
        time = { it.from.toString() },
        summary = { rows, locked ->
            rows.joinToString(", ", if (locked) "Locked " else "") { (source, text) -> "$source $text" }
        },
    )
    private val columns = listOf("A", "B").map { Column(it, listOf(Row("${it}0", "x"), Row("${it}1", "y"))) }
    private val answers = mutableListOf<GatherBoard.Answer<String>>()
    private lateinit var view: ComposeView
    private lateinit var clock: BroadcastFrameClock
    private var nanos = 0L
    private val root get() = view.getChildAt(0) as RootForTest

    private fun mount(content: @Composable () -> Unit, check: () -> Unit) {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { activity ->
            view = ComposeView(activity.get())
            // Robolectric replaces the main looper between tests. Keep frame delivery local to this mount.
            clock = BroadcastFrameClock()
            val main = Handler(Looper.getMainLooper()).asCoroutineDispatcher().immediate
            val recomposer = view.createLifecycleAwareWindowRecomposer(
                main + clock, activity.get().lifecycle,
            )
            view.setParentCompositionContext(recomposer)
            activity.get().setContentView(view, LayoutParams(800, 1600))
            view.setContent(content)
            frame()
            check()
        }
    }

    private fun frame() {
        // The first frame can attach the reader. Its published page is applied on the next.
        repeat(2) {
            Snapshot.sendApplyNotifications()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
            nanos += 16_000_000
            clock.sendFrame(nanos)
            shadowOf(Looper.getMainLooper()).idle()
            view.measure(
                MeasureSpec.makeMeasureSpec(800, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(1600, MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, 800, 1600)
            root.measureAndLayoutForTest()
        }
    }

    private fun nodes() = buildList {
        fun visit(node: SemanticsNode) {
            add(node.config)
            node.children.forEach(::visit)
        }
        visit(root.semanticsOwner.rootSemanticsNode)
    }

    private val SemanticsConfiguration.label get() = getOrNull(Props.ContentDescription)?.single()
    private fun row(name: String) = nodes().single { it.label == name }
    private fun click(name: String) = requireNotNull(row(name)[Actions.OnClick].action)
    private fun action(name: String, label: String) =
        row(name)[Actions.CustomActions].single { it.label == label }.action
    private fun radio(name: String, column: Int) =
        requireNotNull(nodes().filter { it.label == name }[column][Actions.OnClick].action)
    private fun press(activate: () -> Boolean) {
        assertTrue(activate())
        frame()
    }

    @Test fun clockMergesSourcesAndDropsDraftButKeepsAnIntervalOnRemount() {
        val reader = ForensicsA11y(words, true, spoken::add)
        val times = mutableListOf<ClockLanes.Answer<String>>()
        val model = ClockModel(listOf(
            Lane("A", listOf(Mark("Dot", Span(30), "a"))),
            Lane("B", listOf(Mark("Dot", Span(10), "b"))),
        ))
        val lanes = reader.Lanes(model, false, true, times::add)
        val first = "B\n10\nDot"
        val last = "A\n30\nDot"
        var generation by mutableStateOf(0L)
        mount({ ForensicsScreen(reader, generation, read = lanes::read) }) {
            assertEquals(listOf(first, last), nodes().mapNotNull { it.label })
            press(action(first, "From here"))
            val end = action(last, "To here")
            generation++
            frame()
            assertFalse(end())
            assertFalse(row(first)[Props.Selected])
            assertEquals(listOf("From here"), row(last)[Actions.CustomActions].map { it.label })
            press(action(first, "From here"))
            press(action(last, "To here"))
            press(click("Send"))
            val stale = click("Confirm")
            assertTrue(times.isEmpty())
            generation++
            frame()
            assertFalse(stale())
            assertTrue(row(last)[Props.Selected])
            press(click("Send"))
            assertTrue(times.isEmpty())
            reader.arrival("Staged")
            press(click("Confirm"))
            assertEquals(listOf("Cannot be changed", "Staged"), spoken)
            assertEquals(listOf(ClockLanes.Time(10, 30)), times)
            assertTrue(nodes().none { it.label != null })
        }
    }

    @Test fun bothListQuestionsUseColumnRadiosLockedSummaryUntieAndTwoPressCommit() {
        val first = ForensicsA11y(words, false, spoken::add)
        val list = first.Lists(ListLinker(columns), send = answers::add)
        mount({ ForensicsScreen(first, 0, read = list::read) }) {
            assertEquals(2, nodes().count { Props.SelectableGroup in it })
            assertEquals(4, nodes().count { it.getOrNull(Props.Role) == Role.RadioButton })
            press(radio("x", 0))
            assertTrue(nodes().first { it.label == "x" }[Props.Selected])
            press(radio("x", 1))
            press(click("Tie selected"))
            assertTrue(row("A x, B x")[Props.Selected])
            press(action("A x, B x", "Untie"))
            assertTrue(nodes().none { it.label == "Send" })
            repeat(2) { press(radio("x", it)) }
            press(click("Tie selected"))
            press(click("Send"))
        }
        assertEquals(GatherBoard.SetOf(setOf("A0", "B0")), answers.single())
        val carry = requireNotNull(LinkerCarry.open(columns, (answers.single() as GatherBoard.SetOf).items, true))
        val second = ForensicsA11y(words, true, spoken::add)
        val next = second.Lists(carry, answers::add)
        mount({ ForensicsScreen(second, 0, read = next::read) }) {
            val locked = row("Locked A x, B x")
            assertFalse(Actions.CustomActions in locked || Actions.OnClick in locked)
            assertEquals(2, nodes().count { it.label == "x" && Props.Disabled in it && Actions.OnClick !in it })
            repeat(2) { press(radio("y", it)) }
            press(click("Tie selected"))
            assertTrue(row("A y, B y")[Props.Selected])
            press(click("Send"))
            assertEquals(1, answers.size)
            press(click("Confirm"))
            assertEquals(2, answers.size)
            assertEquals(GatherBoard.SetOf(setOf("A1", "B1")), answers.last())
            assertEquals(listOf("Cannot be changed"), spoken)
        }
    }

    @Test fun disposalRetiresAQueuedTieAndRemountKeepsOnlyCompletedRows() {
        val reader = ForensicsA11y(words, true, spoken::add)
        val list = reader.Lists(ListLinker(columns, maxTies = 2), send = answers::add)
        var visible by mutableStateOf(true)
        mount({ if (visible) ForensicsScreen(reader, 0, read = list::read) }) {
            repeat(2) { press(radio("x", it)) }
            press(click("Tie selected"))
            repeat(2) { press(radio("y", it)) }
            val old = click("Tie selected")
            visible = false
            frame()
            assertFalse(old())
            visible = true
            frame()
            assertTrue(nodes().none { it.label == "Tie selected" })
            assertFalse(nodes().any { it.label == "y" && it[Props.Selected] })
            assertTrue(row("A x, B x")[Props.Selected])
            press(click("Send"))
            assertTrue(answers.isEmpty())
            press(click("Confirm"))
            assertEquals(GatherBoard.SetOf(setOf("A0", "B0")), answers.single())
        }
    }

    @Test fun pictureHasOnlyRegionActionsAndElsewhereAndRefreshesAfterRefusal() {
        val reader = ForensicsA11y(words, false, spoken::add)
        val sent = mutableListOf<Int>()
        var selected: Int? = null
        var revision = Any()
        fun read(): ForensicsA11y.Picture {
            val shown = selected
            return reader.picture("Earlier", "Later", listOf(1, 2, 0), { if (it == 0) "Elsewhere" else "Oval" },
                {
                    selected = it
                    revision = Any()
                }, { revision },
                shown?.let { target ->
                    {
                        sent.add(target)
                        sent.size > 1
                    }
                },
            )
        }
        mount({ ForensicsScreen(reader, 0, read = ::read) }) {
            assertEquals(listOf("Oval", "Oval", "Elsewhere"), nodes().mapNotNull { it.label })
            assertEquals(3, nodes().count { Actions.OnClick in it })
            val old = click("Elsewhere")
            press(requireNotNull(nodes().last { it.label == "Oval" }[Actions.OnClick].action))
            assertFalse(old())
            assertFalse(click("Send")())
            frame()
            assertEquals(listOf(2), sent)
            press(click("Elsewhere"))
            press(click("Send"))
            assertEquals(listOf(2, 0), sent)
        }
    }
}
