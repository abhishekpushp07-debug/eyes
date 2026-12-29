package studio.surfaces.wall

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import studio.media.video.api.VideoEngine
import studio.script.model.story.FeedPicture
import studio.script.model.story.FilmDef
import studio.script.model.story.WallClock
import studio.script.model.story.WallFeed
import studio.surfaces.film.FilmPictures
import studio.surfaces.film.LocalFilmPictures
import studio.surfaces.film.part
import studio.ui.kit.Studio
import kotlin.math.roundToInt

/**
 * What the pictures of a wall are drawn with. A still that is missing leaves its camera black, never a fault. Without a
 * [video] engine the large picture shows stills as the small ones always do.
 */
@Immutable
internal class WallLook(
    val pictures: FilmPictures,
    val video: VideoEngine?,
    private val text: TextMeasurer,
    large: TextStyle,
    private val name: TextStyle,
) {
    val large = ClockFace(text, large)
    val small = ClockFace(text, large.copy(fontSize = name.fontSize, lineHeight = name.lineHeight))

    /** Whether every one of these names stands in one row with a time. One that does not moves the times of all. */
    fun besideTime(
        names: List<String>,
        wide: Float,
    ): Boolean = names.maxOf { text.measure(it, name).size.width } + small.size.width <= wide
}

@Composable
internal fun rememberWallLook(video: VideoEngine? = null): WallLook {
    val pictures = LocalFilmPictures.current
    val text = rememberTextMeasurer()
    val large = Studio.type.mono
    val name = Studio.type.meta
    return remember(pictures, video, text, large, name) { WallLook(pictures, video, text, large, name) }
}

/** What one camera shows at [place], filling [at]. */
internal fun DrawScope.camera(
    look: WallLook,
    clock: WallClock,
    feed: WallFeed,
    place: Long,
    at: Rect,
) {
    drawRect(Color.Black, at.topLeft, at.size)
    when (val now = clock.picture(feed, place)) {
        is FeedPicture.Film -> {
            clock.films[now.film]?.let { still(look, it, now.frame, at) }
        }

        FeedPicture.Quiet -> {
            val sheet = look.pictures.of(feed.camera.quiet) ?: return
            fill(sheet, IntRect(IntOffset.Zero, sheet.size()), at)
        }

        is FeedPicture.Dark, FeedPicture.Outside -> {
            return
        }
    }
}

private fun DrawScope.still(
    look: WallLook,
    film: FilmDef,
    frame: Int,
    at: Rect,
) {
    val strip = film.stills.strip
    val sheet = look.pictures.of(strip.sheet) ?: return
    fill(sheet, strip.part(strip.stillAt(frame, film.size.frames), sheet), at)
}

/** Covers [at] without bending the picture. What stands out on two sides is left away. */
private fun DrawScope.fill(
    sheet: ImageBitmap,
    cell: IntRect,
    at: Rect,
) {
    if (at.isEmpty || cell.isEmpty) return
    val scale = maxOf(at.width / cell.width, at.height / cell.height)
    val part = IntSize((at.width / scale).roundToInt(), (at.height / scale).roundToInt())
    drawImage(
        sheet,
        srcOffset = cell.topLeft + IntOffset((cell.width - part.width) / HALF, (cell.height - part.height) / HALF),
        srcSize = part,
        dstOffset = IntOffset(at.left.roundToInt(), at.top.roundToInt()),
        dstSize = IntSize(at.width.roundToInt(), at.height.roundToInt()),
    )
}

private fun ImageBitmap.size() = IntSize(width, height)

/** The second of the day that a camera prints here. */
internal fun WallClock.secondOfDay(
    feed: WallFeed,
    place: Long,
): Int = (wall.span.starts.epochMinute * MINUTE + printed(feed, place).floorDiv(SECOND)).mod(DAY).toInt()

/** The time a camera prints. Its digits are measured once, so a running clock measures and composes nothing. */
internal class ClockFace(
    text: TextMeasurer,
    style: TextStyle,
) {
    private val digits = List(TEN) { text.measure(it.toString(), style) }
    private val colon = text.measure(":", style)
    private val digit = digits.maxOf { it.size.width }.toFloat()

    /** As large as the time is, whatever it says. */
    val size = Size(digit * SIX + colon.size.width * HALF, colon.size.height.toFloat())

    /** On a picture the time has a ground of its own, dark enough for every film. */
    fun DrawScope.stamp(
        seconds: Int,
        inset: Float,
        hurrying: Boolean,
    ) {
        val edge = colon.size.width / HALF.toFloat()
        val high = this@ClockFace.size.height
        val wide = this@ClockFace.size.width + edge * HALF
        val ground = Size(if (hurrying) wide + high + edge else wide, high)
        drawRoundRect(Color.Black, Offset(inset, inset), ground, CornerRadius(edge), alpha = SHADE)
        translate(inset + edge, inset) { print(seconds, Color.White) }
        if (hurrying) forward(Offset(inset + wide, inset), high)
    }

    fun DrawScope.print(
        seconds: Int,
        color: Color,
    ) {
        var x = EMPTY
        for (part in intArrayOf(seconds / HOUR, seconds / MINUTE % MINUTE, seconds % MINUTE)) {
            if (x > EMPTY) {
                drawText(colon, color, Offset(x, EMPTY))
                x += colon.size.width
            }
            drawText(digits[part / TEN], color, Offset(x, EMPTY))
            drawText(digits[part % TEN], color, Offset(x + digit, EMPTY))
            x += digit * HALF
        }
    }

    /** Two arrows after the time: the clock runs fast, and it is meant to. */
    private fun DrawScope.forward(
        at: Offset,
        high: Float,
    ) {
        val wide = high * ARROW
        for (from in listOf(at.x, at.x + wide)) {
            val tip = Offset(from + wide, at.y + high / HALF)
            for (end in listOf(at.y + high * TOP, at.y + high * (WHOLE - TOP))) {
                drawLine(Color.White, Offset(from, end), tip, high * LINE, StrokeCap.Round)
            }
        }
    }

    private companion object {
        const val TEN = 10
        const val SIX = 6
        const val HOUR = 3_600
        const val SHADE = 0.6f
        const val ARROW = 0.4f
        const val TOP = 0.28f
        const val WHOLE = 1f
        const val EMPTY = 0f
        const val LINE = 0.1f
    }
}

private const val HALF = 2
private const val SECOND = 1_000L
private const val MINUTE = 60
private const val DAY = 86_400L
