package studio.surfaces

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.findViewTreeLifecycleOwner
import studio.kernel.AssetId
import studio.media.video.api.VideoEngine
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.surfaces.film.FilmPictures
import studio.surfaces.film.LocalFilmPictures
import studio.surfaces.wall.WallPage
import studio.surfaces.wall.WallState
import studio.surfaces.wall.rememberWallLook
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.testkit.ViewFrames

/** A wall on a phone of 360 by 640 with somebody's finger on it, and time that passes only when a test says so. */
@Suppress("MagicNumber") // One child, one finger.
internal class WallHands(
    private val frames: ViewFrames,
    private val view: ComposeView,
) {
    @Suppress("LongParameterList") // What a test does not name stands still.
    fun show(
        state: WallState,
        stills: Map<AssetId, ImageBitmap> = emptyMap(),
        reduced: Boolean = true,
        tick: () -> Unit = {},
        video: VideoEngine? = null,
        give: ((Target) -> Unit)? = null,
    ) {
        view.setContent {
            StudioTheme(dark = true, reduceMotion = reduced) {
                CompositionLocalProvider(
                    LocalStudioLexicon provides Words.of("en"),
                    LocalFilmPictures provides FilmPictures(stills::get),
                    LocalHapticPlayer provides { tick() },
                ) {
                    WallPage(QUESTION, state, rememberWallLook(video), give = give)
                }
            }
        }
        paint()
    }

    fun nodes(): List<SemanticsNode> {
        pass(FRAME)
        val root = view.getChildAt(0) as RootForTest
        root.measureAndLayoutForTest()
        return root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
    }

    fun find(name: String): SemanticsNode {
        val all = nodes()
        return checkNotNull(all.singleOrNull { it.said == name }) { "$name is not one of ${all.map { it.said }}" }
    }

    /** Puts the finger down on [from], drags it over [dp] and lifts it. What it takes until a drag begins comes on top. */
    fun sweep(
        from: Offset,
        dp: Int,
    ) {
        val slop = ViewConfiguration.get(view.context).scaledTouchSlop
        touch(MotionEvent.ACTION_DOWN, from)
        for (at in 1..slop + dp) touch(MotionEvent.ACTION_MOVE, from + Offset(at.toFloat(), 0f))
        touch(MotionEvent.ACTION_UP, from + Offset((slop + dp).toFloat(), 0f))
        pass(FRAME)
    }

    /** The lane of a camera, not its name on the large picture. */
    fun lane(name: String): SemanticsNode =
        nodes().single { it.config.getOrNull(SemanticsProperties.Selected) != null && name in it.said }

    fun tap(name: String) {
        val at = find(name).boundsInRoot.center
        touch(MotionEvent.ACTION_DOWN, at)
        touch(MotionEvent.ACTION_UP, at)
        pass(FRAME)
    }

    fun touch(
        action: Int,
        at: Offset,
    ) {
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(now, now, action, at.x, at.y, 0)
        view.dispatchTouchEvent(event)
        event.recycle()
    }

    fun pass(ms: Long) = frames.advance(ms)

    /** Something else lies over the game: a call, the lock screen. */
    fun leaves() {
        val owner = view.findViewTreeLifecycleOwner() ?: error("no screen")
        (owner.lifecycle as LifecycleRegistry).currentState = Lifecycle.State.STARTED
        pass(FRAME)
    }

    fun paint(): Bitmap {
        pass(FRAME)
        val paper = Bitmap.createBitmap(WIDE, HIGH, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(paper))
        return paper
    }

    companion object {
        const val QUESTION = "Where did he go after the yard?"
        const val FRAME = 16L
        const val WIDE = 360
        const val HIGH = 640
    }
}

/** What a screen reader says of it. */
internal val SemanticsNode.said: String
    get() = config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString() ?: label

internal fun hands(play: WallHands.() -> Unit) {
    val frames = ViewFrames()
    frames.mount { WallHands(frames, it).play() }
}
