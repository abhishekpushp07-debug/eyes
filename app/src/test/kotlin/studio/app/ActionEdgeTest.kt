package studio.app

import android.app.Application
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidedValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.LexKeys

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = Application::class, qualifiers = "w412dp-h915dp-mdpi")
internal class ActionEdgeTest {
    @Test
    fun customSourceAndNestedGesturesRemainDistinct() {
        checkTree(::checkEdges) {
            Box(
                Modifier.size(SIDE).semantics {
                    customActions = listOf(CustomAccessibilityAction("private label") { error("invoked") })
                },
            )
            Box(
                Modifier.size(SIDE).semantics(mergeDescendants = true) {
                    onClick { error("invoked") }
                    onLongClick { error("invoked") }
                },
            )
        }
        checkTree(::checkNested) {
            Box(
                Modifier.size(SIDE).semantics {
                    customActions = listOf(CustomAccessibilityAction(LexKeys.LIVE_REPLY_ACTION) { error("invoked") })
                },
            ) {
                Box(
                    Modifier.size(SIDE).semantics(mergeDescendants = true) {
                        onClick { error("invoked") }
                        onLongClick { error("invoked") }
                    },
                )
            }
        }
        ReplySource.entries.forEach(::checkReplyOwner)
        checkUnboundText()
        checkHeaderHistory(::checkTree)
    }

    // Install the real chat local only at the raw source, before any selection or reply has bound.
    private fun checkUnboundText() {
        val timeline = "studio.apps.chat.timeline"
        val registry = Class.forName("$timeline.PhotoRoutes").declaredConstructors.single { !it.isSynthetic }
        registry.isAccessible = true
        val rows = registry.newInstance("synthetic", { true })
        val create = Class.forName("$timeline.TextRoute").declaredConstructors.single { !it.isSynthetic }
        val route = create.newInstance(rows, FIRST, LexKeys.LIVE_REPLY_ACTION, { false })
        val local = Class.forName("$timeline.TextRouteKt").getMethod("getLocalTextRoute").invoke(null)
        val provided = local.javaClass.getMethod("provides", Any::class.java).invoke(local, route) as ProvidedValue<*>
        val label = "private action"

        fun verify(tree: SemanticsOwner) {
            val source = tree.getAllSemanticsNodes(false).single { SemanticsActions.CustomActions in it.config }
            val records = mutableListOf<String>()
            tree.reportEdges(FIRST, SCALE, STEP, { if (it == LexKeys.LIVE_REPLY_ACTION) label else it }, records::add)
            check(records.none { label in it })
            val edge = records.single { it.startsWith("accessEdge=") }
            check(
                edge == "accessEdge=${source.id} $KEY reply=1 proof=0 node=${source.id} placed=1 " +
                    "photo=0 photoOption=-1 text=1 selection=0 owner=-1 registered=0 short=0 header=0 " +
                    "token=-1 visible=-1 replyBound=0 labelBound=0 option=0 optionReply=-1",
            )
            val header = records.single { it.startsWith("headerEdge:") }
            check(header == "headerEdge:2 ${source.id} 0 1.3 55 1 0 -1 -1 -1 0 -1 -1 -1 0 -1 -1")
            val address = "${source.id} 0 1.3 55 1 0 ${source.id} 1"
            check(edge.compactEdge() == "accessEdge:1 $address 0 -1 1 0 -1 0 0 0 -1 -1 0 0 0 -1")
        }

        checkTree(::verify) {
            CompositionLocalProvider(provided) {
                Box(
                    Modifier.size(SIDE).semantics {
                        customActions = listOf(CustomAccessibilityAction(label) { error("invoked") })
                        onClick { error("invoked") }
                        onLongClick { error("invoked") }
                    },
                )
            }
        }
    }

    private enum class ReplySource { BOUND, ANCESTOR, MERGED_CHILD }

    private fun checkReplyOwner(source: ReplySource) {
        val other = CustomAccessibilityAction("other") { error("invoked") }
        val reply = CustomAccessibilityAction(LexKeys.LIVE_REPLY_ACTION) { false }
        lateinit var bound: LayoutCoordinates

        fun verify(tree: SemanticsOwner) {
            val photo = tree.getAllSemanticsNodes(true).single { SemanticsActions.OnClick in it.config }
            val (owner, callback) = photo.messageReply(reply.label)
            check(callback === reply.action)
            val raw =
                tree.getAllSemanticsNodes(false).single {
                    reply in it.config.getOrNull(SemanticsActions.CustomActions).orEmpty()
                }
            check((raw.id != owner.id) == (source == ReplySource.MERGED_CHILD))
            if (source != ReplySource.BOUND) {
                assertThrows(IllegalStateException::class.java) { photo.messageReply(reply.label, bound) }
            } else {
                check(!photo.messageReply(reply.label, bound).second())
            }
        }

        val box = Modifier.size(SIDE)
        checkTree(::verify) {
            Box(
                box.semantics(mergeDescendants = true) {
                    if (source == ReplySource.ANCESTOR) customActions = listOf(reply)
                },
            ) {
                Box(
                    box.onGloballyPositioned { bound = it }.semantics(mergeDescendants = true) {
                        customActions = if (source == ReplySource.BOUND) listOf(other, reply) else listOf(other)
                    },
                ) {
                    Box(
                        box.semantics(mergeDescendants = source != ReplySource.MERGED_CHILD) {
                            if (source == ReplySource.MERGED_CHILD) customActions = listOf(reply)
                        },
                    ) {
                        Box(box.semantics(mergeDescendants = true) { onClick { error("invoked") } })
                    }
                }
            }
        }
    }

    private fun checkNested(tree: SemanticsOwner) {
        val raw = tree.getAllSemanticsNodes(false)
        val source = raw.single { SemanticsActions.CustomActions in it.config }
        val child = raw.single { SemanticsActions.OnClick in it.config }
        check(child.parent?.id == source.id)
        val records = mutableListOf<String>()
        tree.reportEdges(FIRST, SCALE, STEP, { it }, records::add)
        val routes = records.filter { it.startsWith("routeEdge=${source.id} $KEY reply=1 proof=0 ") }
        check(routes.size == PAIR)
        check(routes.single { " node=${source.id} " in it }.contains("tap=0 hold=0"))
        val nested = routes.single { " node=${child.id} " in it }
        check("tap=1 hold=1 singleLabel=0 route=0" in nested)
        check("available=-1 replyShort=-1 photoShort=-1" in nested)
        check(nested.endsWith("canReply=0") || nested.endsWith("canReply=-1"))
        val access = records.single { it.startsWith("accessEdge=") }
        val owner = "accessEdge=${source.id} $KEY reply=1 proof=0 node=${source.id} placed=1"
        check(access == "$owner photo=0 photoOption=-1 text=0")
        val address = "${source.id} 0 1.3 55 1 0"
        check(access.compactEdge() == "accessEdge:1 $address ${source.id} 1 0 -1 0")
        val permission = nested.substringAfter("canReply=")
        check(nested.compactEdge() == "routeEdge:1 $address ${child.id} 1 1 1 0 0 -1 -1 -1 $permission")
        assertThrows(IllegalArgumentException::class.java) {
            nested.replace("tap=1 hold=1", "hold=1 tap=1").compactEdge()
        }
    }

    @Test
    fun retainedReplyRequiresBoundSource() = checkCachedOwner(::checkTree)

    @Test
    fun sharedCallbacksDoNotHideUniqueHold() {
        val tap: () -> Boolean = { error("invoked") }
        val custom: () -> Boolean = { error("invoked") }
        checkTree(::checkSharedCallbacks) {
            Box(
                Modifier.size(SIDE).semantics {
                    onClick(action = tap)
                    customActions = listOf(CustomAccessibilityAction("first", custom))
                },
            )
            Box(
                Modifier.size(SIDE).semantics {
                    onClick(action = tap)
                    onLongClick { error("invoked") }
                    customActions = listOf(CustomAccessibilityAction("second", custom))
                },
            )
        }
    }

    private fun checkTree(
        verify: (SemanticsOwner) -> Unit,
        content: @Composable () -> Unit,
    ) {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            val view = ComposeView(activity)
            view.setContent {
                Box(Modifier.semantics(mergeDescendants = true) {}) { content() }
            }
            activity.setContentView(view)
            val spec = View.MeasureSpec.makeMeasureSpec(SIZE, View.MeasureSpec.EXACTLY)
            view.measure(spec, spec)
            view.layout(FIRST, FIRST, SIZE, SIZE)
            val host = view.getChildAt(FIRST) as RootForTest
            host.measureAndLayoutForTest()
            verify(host.semanticsOwner)
        }
    }

    private fun checkEdges(tree: SemanticsOwner) {
        val raw = tree.getAllSemanticsNodes(false).associateBy { it.id }
        val source = raw.values.single { SemanticsActions.CustomActions in it.config }
        val merged = tree.getAllSemanticsNodes(true)
        val parent = merged.single { SemanticsActions.CustomActions in it.config }
        val child = merged.single { SemanticsActions.OnClick in it.config }
        check(source.parent?.id == parent.id && parent.id != source.id)
        val records = mutableListOf<String>()
        tree.reportEdges(FIRST, SCALE, STEP, { it }, records::add)
        val custom = records.single { it.startsWith("actionEdge=${parent.id} $KEY ") }
        val gestures = records.single { it.startsWith("actionEdge=${child.id} $KEY ") }
        check(custom.endsWith("tap=-1 hold=-1 custom=${source.id}"))
        check(gestures.startsWith("actionEdge=${child.id} $KEY merged=${parent.id} raw=${parent.id}"))
        check(gestures.endsWith("tap=${child.id} hold=${child.id} custom=-1"))
        check(records.none { "private label" in it })
        check(records.single { it.startsWith("routeEdge=") }.contains(" node=${source.id} "))
    }

    private fun checkSharedCallbacks(tree: SemanticsOwner) {
        val raw = tree.getAllSemanticsNodes(false).filter { SemanticsActions.OnClick in it.config }
        val first = raw.single { SemanticsActions.OnLongClick !in it.config }
        val second = raw.single { SemanticsActions.OnLongClick in it.config }
        val parent = tree.getAllSemanticsNodes(true).single { SemanticsActions.OnClick in it.config }
        check(first.parent?.id == parent.id && second.parent?.id == parent.id)
        val tap = checkNotNull(parent.config[SemanticsActions.OnClick].action)
        check(raw.all { it.config[SemanticsActions.OnClick].action === tap })
        val a = first.config[SemanticsActions.CustomActions].single()
        val b = second.config[SemanticsActions.CustomActions].single()
        check(a !== b && a.action === b.action)
        check(parent.config[SemanticsActions.CustomActions] == listOf(a, b))
        val records = mutableListOf<String>()
        // A secondary root reports all three action kinds outside the sampled bubbles.
        tree.reportEdges(SECOND, SCALE, STEP, { it }, records::add)
        val edge = records.single { it.startsWith("actionEdge=") }
        check(edge.startsWith("actionEdge=${parent.id} root=$SECOND scale=$SCALE observation=$STEP "))
        check(edge.endsWith("tap=-2 hold=${second.id} custom=-2,-2"))
        check(edge.compactEdge() == edge)
    }

    private companion object {
        const val PAIR = 2
        const val FIRST = 0
        const val SECOND = 1
        const val SIZE = 128
        const val SCALE = 1.3f
        const val STEP = 55
        const val KEY = "root=0 scale=1.3 observation=55"
        const val SIDE_DP = 48
        val SIDE = SIDE_DP.dp
    }
}
