package studio.apps.chat.media

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View.MeasureSpec
import android.view.ViewConfiguration
import android.view.ViewGroup.LayoutParams
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import androidx.compose.ui.semantics.SemanticsActions as Actions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties as Props
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.time.Duration
import kotlinx.coroutines.android.asCoroutineDispatcher
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.apps.chat.answer.DetailsAnswer
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.MediaOrigin
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.PictureDetails
import studio.surfaces.tool.LoupeLayer
import studio.surfaces.tool.LoupeState

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], manifest = Config.NONE)
internal class PhotoControlsTest {
    private val words = PhotoTimes.Words("Taken", "Sent", "Device", "No data")
    private val pin = PinId("AX")
    private val thread = ThreadId("visible")
    private val sent = StoryInstant(1442)
    private val row = Item.PinDrop(3, StoryInstant(1439), pin)
    private val item = Item.Bubble(7, sent, Body.Media("photo", 2))
    private val photo = PhotoOccurrence(MediaOrigin(1, 9, "pack"), thread, 7, 1)
    private val session = TitleSession(TitleSession.State(SessionState({ row.takeIf { id -> id.pin == it } })))
    private var page = PhotoPage(thread, item, 1)
    private val blank = AssetRef(9, "image", PictureDetails(sent = StoryClock(55)))
    private val image = blank.copy(details = PictureDetails(StoryClock(1), StoryClock(33), "B"))
    private val photos = SessionPhotos { _, _ -> listOf(blank, image) }
    private val lexicon = Lexicon(mapOf(
        "chat.info.taken" to "{time} / {date} T",
        "chat.info.sent" to "S {date} / {time}",
        "chat.info.device" to "D {device}",
    ))

    private val attempt = DetailsAnswer.Attempt()
    private val previews = mutableListOf<PhotoTimes.Selection<PhotoOccurrence>>()
    private val confirms = mutableListOf<() -> PhotoTimes.Selection<PhotoOccurrence>?>()

    private fun open(source: PhotoSource = PhotoSource.BoundArt): PhotoDisplay {
        val panel = requireNotNull(session.photoTimes(photos, page, source, words, { page }))
        return PhotoDisplay(panel, attempt, { attempt }) { pick, confirm ->
            previews.add(pick)
            confirms.add(confirm)
        }
    }

    private var display by mutableStateOf<PhotoDisplay?>(open())
    private var info by mutableStateOf<Any?>(Any())
    private val bitmap by lazy { Bitmap.createBitmap(320, 320, Bitmap.Config.ARGB_8888) }
    private inner class Transform(rect: Rect, scale: Float) {
        val state = LoupeState(Size(320f, 320f), rect, scale, 40f, 8f)
        lateinit var lift: (Offset) -> Unit
        val attach: ((Offset) -> Unit) -> Modifier = {
            lift = it
            LoupeLayer(state, bitmap).attach(it)
        }
    }
    private var transform by mutableStateOf(Transform(Rect(-160f, -160f, 480f, 480f), 2f))
    private val main = shadowOf(Looper.getMainLooper())
    private var started = 0L
    private lateinit var view: ComposeView
    private lateinit var clock: BroadcastFrameClock
    private var nanos = 0L
    private val root get() = view.getChildAt(0) as RootForTest

    private fun mount(check: () -> Unit) {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { activity ->
            view = ComposeView(activity.get())
            // Robolectric replaces the main looper between tests. Keep frame delivery local to this mount.
            clock = BroadcastFrameClock()
            val dispatcher = Handler(Looper.getMainLooper()).asCoroutineDispatcher().immediate
            val recomposer = view.createLifecycleAwareWindowRecomposer(
                dispatcher + clock, activity.get().lifecycle,
            )
            view.setParentCompositionContext(recomposer)
            activity.get().setContentView(view, LayoutParams(320, 600))
            view.setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    Column {
                        val opening = info
                        val visible = remember(opening) { opening?.let { { info === it } } }
                        display?.PhotoControls({ transform.attach }, lexicon, visible, TextStyle.Default) {
                            Canvas(Modifier.requiredSize(320.dp).then(it)) {}
                        }
                    }
                }
            }
            frame()
            check()
        }
    }

    private fun frame() {
        // The first frame can attach the footer. Its content is applied on the next.
        repeat(2) {
            Snapshot.sendApplyNotifications()
            main.idleFor(Duration.ofMillis(16))
            nanos += 16_000_000
            clock.sendFrame(nanos)
            main.idle()
            view.measure(
                MeasureSpec.makeMeasureSpec(320, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(600, MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, 320, 600)
            root.measureAndLayoutForTest()
        }
    }

    private fun touch(action: Int, x: Int, y: Int = 80) {
        val now = SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) started = now
        val event = MotionEvent.obtain(started, now, action, x.toFloat(), y.toFloat(), 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        view.dispatchTouchEvent(event)
        event.recycle()
        frame()
    }

    private fun hold() {
        touch(MotionEvent.ACTION_DOWN, 80)
        main.idleFor(Duration.ofMillis(ViewConfiguration.getLongPressTimeout().toLong() + 64))
        frame()
    }

    private fun rows() = buildMap<String, (() -> Boolean)?> {
        fun visit(node: SemanticsNode) {
            val text = node.config.getOrNull(Props.ContentDescription)?.single()
                ?: node.config.getOrNull(Props.Text)?.single()?.text
            if (text != null) put(text, node.config.getOrNull(Actions.OnClick)?.action)
            node.children.forEach(::visit)
        }
        visit(root.semanticsOwner.rootSemanticsNode)
    }

    @Test fun zoomedLiftAndInfoActionsCompeteForOneConfirmation() = mount {
        val lines = rows()
        assertEquals(listOf("00:01 / 2 Jan 1970 T", "S 2 Jan 1970 / 00:02", "D B"), lines.keys.toList())
        assertNull(lines.getValue("D B"))
        touch(MotionEvent.ACTION_DOWN, 80, 340)
        touch(MotionEvent.ACTION_UP, 80, 340)
        hold()
        assertTrue(transform.state.visible)
        touch(MotionEvent.ACTION_MOVE, 160)
        assertEquals(listOf(PhotoTimes.Choice(photo, PhotoTimes.Field.TAKEN)), previews)
        touch(MotionEvent.ACTION_UP, 240, 80)
        assertFalse(transform.state.visible)
        assertEquals(PhotoTimes.Ring(photo, 0.625f, 0.375f), previews.last())
        assertTrue(requireNotNull(lines.values.elementAt(1))())
        val sentChoice = PhotoTimes.Choice(photo, PhotoTimes.Field.SENT)
        assertEquals(listOf(null, null, sentChoice), confirms.map { it() })
        assertNull(confirms.last()())
        assertEquals(0L, attempt.dispatches)
    }

    @Test fun changingTransformCancelsTheCrossAndRetiresQueuedLiftsOnly() = mount {
        assertTrue(requireNotNull(rows().values.first())())
        val old = transform
        hold()
        assertTrue(old.state.visible)
        transform = Transform(Rect(0f, 0f, 320f, 320f), 1f)
        old.lift(Offset.Zero)
        assertEquals(1, previews.size)
        frame()
        assertFalse(old.state.visible)
        touch(MotionEvent.ACTION_UP, 240)
        old.lift(Offset(0.625f, 0.375f))
        assertEquals(PhotoTimes.Choice(photo, PhotoTimes.Field.TAKEN), confirms.single()())
        touch(MotionEvent.ACTION_DOWN, 240)
        touch(MotionEvent.ACTION_UP, 240)
        assertEquals(PhotoTimes.Ring(photo, 0.75f, 0.25f), confirms.last()())
    }

    @Test fun sameFrameInfoReplacementCannotRebindRetainedActions() = mount {
        val first = requireNotNull(rows().values.first())
        assertTrue(first())
        info = null
        info = Any()
        assertFalse(first())
        assertNull(confirms.single()())
        frame()
        assertFalse(first())
        assertEquals(1, previews.size)
        assertTrue(requireNotNull(rows().values.first())())
        assertEquals(PhotoTimes.Choice(photo, PhotoTimes.Field.TAKEN), confirms.last()())
    }

    @Test fun hidingInfoRetiresItsRowsAndFreshPageRequiresFreshActions() = mount {
        val first = requireNotNull(rows().values.first())
        assertTrue(first())
        info = null
        frame()
        assertTrue(rows().isEmpty())
        assertNull(confirms.single()())
        hold()
        info = Any()
        frame()
        assertTrue(transform.state.visible)
        touch(MotionEvent.ACTION_UP, 80)
        assertFalse(first())
        assertEquals(PhotoTimes.Ring(photo, 0.375f, 0.375f), confirms.last()())
        val old = requireNotNull(rows().values.first())
        assertTrue(old())
        val lift = transform.lift
        hold()
        assertTrue(transform.state.visible)
        page = PhotoPage(thread, item, 0)
        display = open()
        frame()
        assertFalse(transform.state.visible)
        touch(MotionEvent.ACTION_UP, 80)
        assertFalse(old())
        lift(Offset.Zero)
        assertEquals(3, previews.size)
        assertNull(confirms.last()())
        val lines = rows()
        assertEquals(listOf("No data", "S 2 Jan 1970 / 00:02"), lines.keys.toList())
        assertNull(lines.getValue("No data"))
        assertTrue(requireNotNull(lines.values.last())())
        assertEquals(PhotoTimes.Choice(photo.copy(page = 0), PhotoTimes.Field.SENT), confirms.last()())
    }

    @Test fun departingDuringShareRetiresTheDisplayWithoutReleasingTheWriter() = mount {
        val old = requireNotNull(rows().values.first())
        val lift = transform.lift
        assertTrue(old())
        val capture = ShutterCapture(pin, row.seq, requireNotNull(row.at))
        var saved = ShutterGrants.Saved(listOf(capture))
        lateinit var writer: ShutterGrants
        writer = ShutterGrants(session, 1, saved) {
            display = null
            frame()
            assertFalse(old())
            lift(Offset.Zero)
            assertNull(confirms.single()())
            assertFalse(writer.share(pin, row.seq, page))
            saved = it
            true
        }
        assertTrue(writer.share(pin, row.seq, page, "A"))
        assertEquals(listOf(ShutterLink(photo, capture, "A")), saved.links)
        assertFalse(writer.share(pin, row.seq, page))
        page = PhotoPage(thread, item, 1)
        display = open(writer.source(pin))
        frame()
        assertFalse(old())
        lift(Offset.Zero)
        assertEquals(1, previews.size)
        assertTrue(requireNotNull(rows().getValue("23:59 / 1 Jan 1970 T"))())
        assertEquals(PhotoTimes.Choice(photo, PhotoTimes.Field.TAKEN), confirms.last()())
    }
}
