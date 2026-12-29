package studio.surfaces.place

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View.MeasureSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import org.robolectric.Shadows.shadowOf
import studio.engine.place.Places.Ask
import studio.render.scene3d.api.PlaceSight
import studio.render.scene3d.fake.FakePlace
import studio.render.scene3d.fake.FakeScene3d
import studio.script.model.Words
import studio.script.model.scene.PlaceRef
import studio.surfaces.StoreRoomPlace
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.plan.PlanLayout
import studio.ui.testkit.ViewFrames
import java.time.Duration

private const val WIDTH = 360
private const val HEIGHT = 640
private const val SETTLE_MS = 700L
private const val ONE_FRAME = 16L
private const val FRAMES = 5
private const val FIRST = 0
private const val HALF = 2f

/** The phone gives the words of the title. Here they are English. */
@Composable
internal fun InWords(page: @Composable () -> Unit) {
    CompositionLocalProvider(LocalStudioLexicon provides remember { Words.of("en") }, content = page)
}

/**
 * A picture is read when its page is there already, and a shot looks only once. So the page has its next frames first.
 * A looper that was cleared after another test has lost the message by which Compose hears of a change: it is told here.
 */
@Composable
internal fun Settled(page: @Composable () -> Unit) {
    val view = LocalView.current
    page()
    LaunchedEffect(view) {
        view.post {
            repeat(FRAMES) {
                Snapshot.sendApplyNotifications()
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ONE_FRAME))
            }
        }
    }
}

/** The plainest hand: it leaves every answer to the session, and remembers with which eyes the page has drawn. */
internal class TestHand(
    private val place: PlaceRef,
    state: PlaceState,
    private val ask: Ask? = null,
) : PlaceHand {
    private val session = PlaceSession(place)
    override var state by mutableStateOf(state)
    var misses = FIRST
        private set

    /** Through which eyes the picture was drawn last. */
    var sight: PlaceSight? = null
        private set

    /** Where each name was drawn last in the picture and on the plan, from the middle of it. */
    var picture: (String) -> Offset? = { null }
        private set
    var plan: (String) -> Offset? = { null }
        private set
    val reading get() = session.reading(state)

    override fun change(state: PlaceState) {
        this.state = state
    }

    override fun touch(names: List<String>) {
        session.touch(state, names, ask)?.let(::change) ?: misses++
    }

    override fun DrawScope.over(sight: PlaceSight) {
        val size = size
        this@TestHand.sight = sight
        picture = { name ->
            val at =
                StoreRoomPlace.scene.holds
                    .first { it.id == name }
                    .at
            sight
                .project(
                    at,
                )?.let { Offset(it.x.toFloat() * size.width, it.y.toFloat() * size.height).fromMiddle(size) }
        }
    }

    override fun DrawScope.over(layout: PlanLayout) {
        val points = place.things.spots.associate { it.id to it.at } + place.things.tape.associate { it.id to it.at }
        plan = { name -> points[name]?.let { layout.toPicture(it.at).fromMiddle(layout.size) } }
    }

    private fun Offset.fromMiddle(size: Size) = this - Offset(size.width / HALF, size.height / HALF)
}

/** One open page on a phone, played with fingers. */
internal class PlaceDesk(
    val hand: TestHand,
    private val view: ComposeView,
    private val frames: ViewFrames,
    private val scene: FakeScene3d?,
) {
    val model: FakePlace get() = checkNotNull(scene?.lastPlace)

    /** What is to be seen after this time. */
    fun pass(ms: Long = SETTLE_MS): Bitmap {
        frames.advance(ms)
        view.measure(
            MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
        )
        view.layout(FIRST, FIRST, WIDTH, HEIGHT)
        val seen = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(seen))
        frames.advance(ONE_FRAME)
        return seen
    }

    fun nodes(): List<SemanticsNode> {
        val root = view.getChildAt(FIRST) as RootForTest
        root.measureAndLayoutForTest()
        return root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
    }

    fun firstFrame() {
        val seen = nodes().first { !it.clickable && it.description.isNotEmpty() }.boundsInRoot
        model.attach(seen.width.toInt(), seen.height.toInt())
        model.firstFrame()
        pass()
    }

    fun press(said: String) {
        nodes().single { it.clickable && it.description == said }.activate()
        pass()
    }

    fun chosen(): List<String> =
        nodes().filter { it.config.getOrNull(SemanticsProperties.Selected) == true }.map { it.description }

    /** A finger on what is drawn [from] the middle of the picture that is called [on]. */
    fun touch(
        on: String,
        from: Offset?,
    ) {
        val at = nodes().last { !it.clickable && it.description == on }.boundsInRoot.center + checkNotNull(from)
        val start = SystemClock.uptimeMillis()
        for ((late, type) in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP).withIndex()) {
            val event = MotionEvent.obtain(start, start + late * ONE_FRAME, type, at.x, at.y, FIRST)
            view.dispatchTouchEvent(event)
            event.recycle()
        }
        pass()
    }

    companion object {
        @Suppress("LongParameterList") // Each test names the one thing that is different on its page.
        fun open(
            hand: TestHand,
            calm: Boolean = true,
            kept: SaveableStateRegistry = SaveableStateRegistry(null) { true },
            lost: String? = null,
            page: @Composable (PlaceMedia) -> Unit = { PlaceScreen(StoreRoomPlace.named, it, hand) {} },
            play: PlaceDesk.() -> Unit,
        ) {
            val scene = FakeScene3d()
            val media = PlaceMedia(scene) { id -> id.value.takeIf { it != lost }?.let(StoreRoomPlace::image) }
            val frames = ViewFrames()
            frames.mount { view ->
                view.setContent {
                    CompositionLocalProvider(LocalSaveableStateRegistry provides kept) {
                        InWords {
                            StudioTheme(reduceMotion = calm) { page(media) }
                        }
                    }
                }
                PlaceDesk(hand, view, frames, scene).apply { pass() }.play()
            }
        }
    }
}
