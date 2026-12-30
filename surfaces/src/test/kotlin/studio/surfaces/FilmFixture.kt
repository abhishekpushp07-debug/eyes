package studio.surfaces

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View.MeasureSpec
import android.view.ViewGroup.LayoutParams
import androidx.activity.ComponentActivity
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getAllSemanticsNodes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.script.model.Words
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmSize
import studio.script.model.story.FilmStills
import studio.script.model.story.FilmStrip
import studio.script.model.story.FilmWords
import studio.script.model.story.HeardLine
import studio.script.model.story.MomentMark
import studio.surfaces.film.FilmPictures
import studio.surfaces.film.LocalFilmPictures
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import java.time.Duration

/** Ten seconds of a yard: twenty stills of twelve frames, two moments the story knows and four lines that are heard. */
@Suppress("MagicNumber") // A made-up film.
internal object Yard {
    val poster = AssetId("yard-poster")
    val sheet = AssetId("yard-strip")
    val close = AssetId("yard-close")
    val film =
        FilmDef(
            AssetId("yard"),
            FilmSize(240, 24, 1_920, 1_080),
            FilmStills(poster, FilmStrip(sheet, 5, 4)),
            FilmWords(
                seen =
                    listOf(
                        MomentMark(60, 80, "A van stands at the gate"),
                        MomentMark(150, 170, "Two people", close),
                    ),
                heard =
                    listOf(
                        HeardLine(12, 30, "The gate is open. Leave it like that, nobody comes at this hour.", "Guard"),
                        HeardLine(48, 60, "A door slams"),
                        HeardLine(
                            90,
                            130,
                            "I told you to wait at the corner until the light goes out in the second window.",
                            "Driver",
                        ),
                        HeardLine(180, 200, "Go.", "Guard"),
                    ),
            ),
        )
    val clip = ClipRef(film.id, hasSmall = true, hasLarge = true, frameCount = film.size.frames, fps = film.size.fps)

    private val again = AssetId("yard-two-strip")

    /** The same yard once more, by a camera twice as quick. The box stands a little further on. */
    val second =
        FilmDef(
            AssetId("yard-two"),
            FilmSize(480, 48, 1_920, 1_080),
            FilmStills(poster, FilmStrip(again, 5, 4)),
            FilmWords(seen = listOf(MomentMark(0, 479, "The yard once more"))),
        )

    /** Every still has a colour of its own, the poster and the close picture have others. */
    fun color(still: Int): Int = Color.HSVToColor(floatArrayOf(still * 18f, 0.45f, 0.8f))

    val pictures: FilmPictures by lazy {
        val all =
            mapOf(
                poster to flat(Color.WHITE),
                close to flat(Color.BLUE),
                sheet to sheet(),
                again to sheet(moved = 12f),
            )
        FilmPictures(all::get)
    }

    private fun flat(color: Int) =
        Bitmap.createBitmap(32, 18, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }.asImageBitmap()

    private fun sheet(moved: Float = 0f) =
        Bitmap
            .createBitmap(5 * WIDE, 4 * HIGH, Bitmap.Config.ARGB_8888)
            .apply {
                val canvas = Canvas(this)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 34f }
                for (still in 0 until 20) {
                    val left = still % 5 * WIDE.toFloat()
                    val top = still / 5 * HIGH.toFloat()
                    paint.color = color(still)
                    canvas.drawRect(left, top, left + WIDE, top + HIGH, paint)
                    paint.color = Color.DKGRAY
                    canvas.drawText("$still", left + 8, top + 36, paint)
                    val box = left + still * 6f + moved
                    canvas.drawRect(box, top + 60, box + 14, top + 82, paint)
                }
            }.asImageBitmap()

    private const val WIDE = 160
    private const val HIGH = 90
}

/** A small phone, one pixel to a dp, whose clock and finger the test holds. */
@Suppress("MagicNumber") // Sizes and times of a made-up phone.
internal fun filmPhone(
    font: Float = 1f,
    dark: Boolean = true,
    content: @Composable () -> Unit,
    high: Int = FilmPhone.HIGH,
    play: FilmPhone.() -> Unit,
) {
    val before = RuntimeEnvironment.getFontScale()
    RuntimeEnvironment.setQualifiers("w360dp-h${high}dp-mdpi")
    RuntimeEnvironment.setFontScale(font)
    Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
        val screen = ComposeView(owner.get())
        val clock = BroadcastFrameClock()
        val scope = CoroutineScope(Dispatchers.Main.immediate + clock)
        val recomposer = Recomposer(scope.coroutineContext)
        scope.launch { recomposer.runRecomposeAndApplyChanges() }
        try {
            screen.setParentCompositionContext(recomposer)
            owner.get().setContentView(screen, LayoutParams(FilmPhone.WIDE, high))
            screen.setContent {
                StudioTheme(dark = dark) {
                    CompositionLocalProvider(
                        LocalFilmPictures provides Yard.pictures,
                        LocalStudioLexicon provides Words.of("en"),
                        content = content,
                    )
                }
            }
            FilmPhone(screen, clock, recomposer, high).play()
        } finally {
            screen.disposeComposition()
            recomposer.cancel()
            scope.cancel()
            RuntimeEnvironment.setFontScale(before)
        }
    }
}

@Suppress("MagicNumber") // Sizes and times of a made-up phone.
internal class FilmPhone(
    private val screen: ComposeView,
    private val clock: BroadcastFrameClock,
    private val recomposer: Recomposer,
    private val high: Int = HIGH,
) {
    private var nanos = 0L
    private var down = 0L

    /** How often anything was composed again. */
    val composed: Long get() = recomposer.changeCount

    init {
        draw()
        turn(3)
    }

    /** So many turns of the screen. */
    fun turn(times: Int = 1): Unit =
        repeat(times) {
            Snapshot.sendApplyNotifications()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(TURN))
            nanos += TURN * 1_000_000
            clock.sendFrame(nanos)
            shadowOf(Looper.getMainLooper()).idle()
        }

    fun touch(
        action: Int,
        x: Float,
        y: Float,
    ) {
        val now = SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) down = now
        val event = MotionEvent.obtain(down, now, action, x, y, 0)
        screen.dispatchTouchEvent(event)
        event.recycle()
    }

    fun tap(at: Offset) {
        touch(MotionEvent.ACTION_DOWN, at.x, at.y)
        turn()
        touch(MotionEvent.ACTION_UP, at.x, at.y)
        turn()
    }

    fun draw(): Bitmap {
        val exact = { size: Int -> MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY) }
        screen.measure(exact(WIDE), exact(high))
        screen.layout(0, 0, WIDE, high)
        return Bitmap.createBitmap(WIDE, high, Bitmap.Config.ARGB_8888).also { screen.draw(Canvas(it)) }
    }

    fun nodes(merged: Boolean = true): List<SemanticsNode> {
        draw()
        val root = screen.getChildAt(0) as RootForTest
        root.measureAndLayoutForTest()
        return root.semanticsOwner.getAllSemanticsNodes(merged)
    }

    companion object {
        const val WIDE = 360
        const val HIGH = 640
        const val TURN = 16L
    }
}
