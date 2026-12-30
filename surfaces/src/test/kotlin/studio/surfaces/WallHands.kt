package studio.surfaces

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.findViewTreeLifecycleOwner
import studio.kernel.AssetId
import studio.media.video.api.VideoEngine
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.surfaces.film.FilmPictures
import studio.surfaces.film.LocalFilmPictures
import studio.surfaces.wall.WallAnswers
import studio.surfaces.wall.WallPage
import studio.surfaces.wall.WallState
import studio.surfaces.wall.rememberWallLook
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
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
        keep: ((Target) -> Unit)? = null,
        language: String = "en",
        letters: Float = 1f,
    ) {
        view.setContent {
            StudioTheme(dark = true, reduceMotion = reduced) {
                CompositionLocalProvider(
                    LocalStudioLexicon provides Words.of(language),
                    LocalDensity provides Density(LocalDensity.current.density, letters),
                    LocalFilmPictures provides FilmPictures(stills::get),
                    LocalHapticPlayer provides { tick() },
                ) {
                    WallPage(QUESTION, state, rememberWallLook(video), answers = WallAnswers(give, keep))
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

    /** Rests on [from] until it is felt, and slides on from there. */
    fun hold(
        from: Offset,
        dp: Int,
        halfway: () -> Unit = {},
    ) {
        touch(MotionEvent.ACTION_DOWN, from)
        pass(ViewConfiguration.getLongPressTimeout() + FRAME * 2)
        val way = if (dp < 0) -1 else 1
        for (at in 1..dp * way) {
            touch(MotionEvent.ACTION_MOVE, from + Offset((at * way).toFloat(), 0f))
            if (at == dp * way / 2) halfway()
        }
        touch(MotionEvent.ACTION_UP, from + Offset(dp.toFloat(), 0f))
        pass(SETTLED)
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

    fun tap(name: String) = tap(find(name).boundsInRoot.center)

    fun tap(at: Offset) {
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

        /** Until what has scrolled into view stands still: before that a touch only stops it. */
        const val SETTLED = 1_000L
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

/** What stood on the screen, one after the other, as one picture. */
internal fun sideBySide(
    name: String,
    pictures: List<Bitmap>,
) {
    val across = minOf(ACROSS, pictures.size)
    val rows = pictures.chunked(across)
    val size = ShotConfig.PhoneSmall.copy(WallHands.WIDE * across, WallHands.HIGH * rows.size, dark = true)
    Shot.capture(name, size) {
        Column { for (row in rows) Row { for (picture in row) Image(picture.asImageBitmap(), null) } }
    }
}

private const val ACROSS = 5

/** The name of every composable that runs while [play] does. */
@OptIn(InternalComposeTracingApi::class)
internal fun composed(play: () -> Unit): Set<String> {
    val names = Composed()
    Composer.setTracer(names)
    try {
        play()
    } finally {
        Composer.setTracer(null)
    }
    return names.names
}

@OptIn(InternalComposeTracingApi::class)
private class Composed : CompositionTracer {
    val names = mutableSetOf<String>()

    override fun isTraceInProgress() = true

    override fun traceEventStart(
        key: Int,
        dirty1: Int,
        dirty2: Int,
        info: String,
    ) {
        names += info
    }

    override fun traceEventEnd() = Unit
}
