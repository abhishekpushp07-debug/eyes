package studio.app.book3

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Picture
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.Runnable
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import studio.app.AppGraph
import studio.app.FrameApp
import studio.app.RootState
import studio.app.SlicePlayer
import studio.app.TestGraph
import studio.app.action
import studio.app.labels
import studio.app.select
import studio.kernel.TitleId
import studio.kernel.WallClock
import studio.render.scene3d.api.PlaceScene
import studio.render.scene3d.api.PlaceViewer
import studio.render.scene3d.fake.FakePlace
import studio.render.scene3d.fake.FakeScene3d
import studio.render.scene3d.filament.FilamentScene3d
import studio.script.model.pack.PackReader
import studio.testkit.Fixtures
import java.io.File
import java.util.concurrent.Executors
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext

private const val TITLE = "p68"
private const val FRAME_MS = 16L
private const val A_LOOK = 20
private const val NO_KEYS = 0

/** Runs what [turn] hands out on a thread of its own and waits for it: files are read off the main thread, in order. */
@OptIn(InternalCoroutinesApi::class)
private class Aside(
    private val turn: CoroutineDispatcher,
) : CoroutineDispatcher(),
    Delay by turn as Delay {
    private val desk = Executors.newSingleThreadExecutor { Thread(it, "aside").apply { isDaemon = true } }

    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) = turn.dispatch(context) { desk.submit(block).get() }
}

/** The app with the title of phase 68 beside its own, as a phone has it after a download. */
@OptIn(ExperimentalCoroutinesApi::class)
internal open class WalkApp : FrameApp() {
    /** The files that this phone has lost. Only a file that is gone is refused on every way that leads to it. */
    protected open fun lost(asset: String): Boolean = false

    override fun createGraph(): AppGraph {
        val home = File(filesDir, "titles/$TITLE")
        Fixtures
            .repoRoot()
            .resolve("build/titles/$TITLE")
            .toFile()
            .copyRecursively(home, overwrite = true)
        val pack = PackReader.readTitle(home.resolve("title.pack").readBytes(), TitleId(TITLE)).getOrNull()
        for (file in checkNotNull(pack).assets.filterKeys(::lost).values) check(home.resolve("assets/$file").delete())
        val turn = checkNotNull(tasks.dispatchers.default[ContinuationInterceptor]) as CoroutineDispatcher
        val time =
            object : WallClock {
                override fun monotonicMs(): Long = tasks.scheduler.currentTime

                override fun epochMs(): Long = tasks.scheduler.currentTime
            }
        return TestGraph(tasks.dispatchers.copy(default = Aside(turn)), source(), time).graph
    }
}

/** A phone on which no round can be read. */
internal class RoundlessApp : WalkApp() {
    override fun lost(asset: String): Boolean = asset.endsWith("-round")
}

/** A phone on which nothing of the room can be read, neither its model nor a picture. */
internal class BareApp : WalkApp() {
    override fun lost(asset: String): Boolean = asset.startsWith("storeroom")
}

/** No graphics card here. The camera is the real one, but nothing is drawn. */
@Implements(FilamentScene3d::class)
internal class DrawnModel {
    @Implementation
    fun openPlace(place: PlaceScene): PlaceViewer = scene.openPlace(place).also { room = place }

    companion object {
        private val scene = FakeScene3d()
        private var room: PlaceScene? = null
        val model: FakePlace get() = checkNotNull(scene.lastPlace) { "No model was opened" }

        /** The stand through whose eyes the model is seen now. */
        fun stand(): String? = room?.stands?.find { it.eye == model.sight.value.eye }?.id
    }
}

/** How a phone shows the room. */
internal enum class WalkTier(
    val phone: String,
) {
    FULL("HIGH"),
    ROUND("LOW"),
    STILL("LOW"),
    DRAWING("LOW"),
}

/** The steps that every way through the episode is made of. */
internal class PlaceWalker(
    val phone: SlicePlayer,
    val tier: WalkTier,
) {
    /** From the library to the first question. */
    fun start() {
        phone.host.forceTier(tier.phone)
        phone.advanceUntil("catalog") { phone.host.startup.value != null }
        phone.advanceUntil("library") { phone.nodes().any { it.action() != null } }
        phone.select("library", "The Crate")
        phone.tap("title", "Play")
        phone.advanceUntil("player") { phone.host.state.value is RootState.InTitle && phone.host.title.value != null }
        nextQuestion()
    }

    fun rest() = phone.settle(REST)

    fun nextQuestion() {
        phone.reachDecision()
        rest()
    }

    /** Into the room. The model gets its first frame from us, since nothing draws here. */
    fun enter(door: String = LOOK) {
        phone.tap("door", door)
        rest()
        if (tier != WalkTier.FULL) return
        with(phone.picture()) { DrawnModel.model.attach(width.toInt(), height.toInt()) }
        DrawnModel.model.firstFrame()
        rest()
    }

    /** From another page of the phone: the bar of the open question first, then its door. */
    fun backToTheQuestion() {
        phone.press("bar", phone.nodes().first { node -> node.labels().any { it.startsWith("$LOOK · ") } })
        rest()
        enter()
    }

    fun go(stand: String) {
        phone.tap("stand", stand)
        rest()
    }

    fun finger(spot: Spot) =
        with(phone.picture()) {
            val from =
                if (tier == WalkTier.DRAWING) {
                    Offset(spot.east - ROOM_WIDTH / 2, ROOM_DEPTH / 2 - spot.north) * (width * DRAWN / ROOM_WIDTH)
                } else {
                    Offset(spot.across - MIDDLE, (spot.down - MIDDLE) / STILL_SHAPE) *
                        minOf(width, height * STILL_SHAPE)
                }
            phone.finger(center + from)
        }

    fun confirm() = phone.tap("answer", CONFIRM)

    companion object {
        const val CONFIRM = "Confirm"
        private const val LOOK = "LOOK"
        private const val REST = 40
        private const val STILL_SHAPE = 0.75f
        private const val MIDDLE = 0.5f

        /** What the drawing takes of the width, and the room in centimetres. */
        private const val DRAWN = 0.88f
        private const val ROOM_WIDTH = 520f
        private const val ROOM_DEPTH = 380f
    }
}

/** What stands on the screen now. A dialog counts, because it lies on top. */
internal fun SlicePlayer.photograph(): Bitmap {
    val seen = root
    val picture =
        object : Picture() {
            override fun getWidth() = seen.width

            override fun getHeight() = seen.height

            override fun requiresHardwareAcceleration() = true

            override fun draw(canvas: Canvas) = seen.draw(canvas)
        }
    return Bitmap.createBitmap(picture, seen.width, seen.height, Bitmap.Config.ARGB_8888)
}

internal fun SlicePlayer.reads(text: String): Boolean = nodes().any { node -> node.labels().any { text in it } }

/** Where the picture of the room lies. Nothing else on its page takes the whole width and is no button. */
internal fun SlicePlayer.picture(): Rect =
    nodes()
        .filter { it.action() == null && it.labels().isNotEmpty() }
        .map { it.boundsInRoot }
        .first { it.width.toInt() == root.width }

/**
 * Something in the store room, read off the screen: where the still has it, in shares of its width and its height, and
 * where it stands on the drawing, in centimetres from the lower left corner. Every tier shows the whole still in the middle.
 */
@Suppress("MagicNumber")
internal enum class Spot(
    val across: Float,
    val down: Float,
    val east: Int,
    val north: Int,
) {
    // From stand A.
    FLOOR(0.1f, 0.93f, 250, 170),
    SQUARE(0.33f, 0.77f, 90, 205),
    SQUARE_LEFT(0.14f, 0.7f, 40, 165),
    SQUARE_FRONT(0.325f, 0.814f, 140, 165),
    SQUARE_RIGHT(0.53f, 0.71f, 140, 245),
    WINDOW(0.71f, 0.443f, 130, 380),

    // From stand B.
    CRATE_A(0.58f, 0.478f, 425, 112),
    CRATE_B(0.82f, 0.487f, 425, 12),

    // From stand D.
    HATCH_C(0.395f, 0.661f, 400, 320),
    HATCH_B(0.485f, 0.754f, 400, 250),
}

/** A finger on the glass. */
private fun SlicePlayer.finger(at: Offset) {
    val on: View = root
    val start = SystemClock.uptimeMillis()
    for (type in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
        val event = MotionEvent.obtain(start, start + type * FRAME_MS, type, at.x, at.y, NO_KEYS)
        on.dispatchTouchEvent(event)
        event.recycle()
        settle()
    }
    settle(A_LOOK)
}
