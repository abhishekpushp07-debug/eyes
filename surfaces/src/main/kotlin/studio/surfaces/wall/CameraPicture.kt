package studio.surfaces.wall

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import studio.kernel.AssetId
import studio.script.model.story.FeedPicture
import studio.script.model.story.FilmDef
import studio.script.model.story.WallClock
import studio.script.model.story.WallFeed
import studio.ui.kit.Studio
import kotlin.math.roundToInt

/** What the pictures of a wall are drawn with. A still that is missing leaves its camera black, never a fault. */
internal class WallLook(
    val stills: Map<AssetId, ImageBitmap>,
    val large: ClockFace,
    val small: ClockFace,
)

@Composable
internal fun rememberWallLook(stills: Map<AssetId, ImageBitmap>): WallLook {
    val text = rememberTextMeasurer()
    val style = Studio.type.mono.copy(color = Color.White)
    // The picture of a lane has one size, so the time on it does not grow with the letters. In front it does.
    val small = with(LocalDensity.current) { SMALL.dp.toSp() }
    return remember(stills, text, style, small) {
        WallLook(stills, ClockFace(text, style), ClockFace(text, style.copy(fontSize = small, lineHeight = small)))
    }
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
        is FeedPicture.Film -> clock.films[now.film]?.let { still(look, it, now.frame, at) }
        FeedPicture.Quiet -> look.stills[feed.camera.quiet]?.let { fill(it, IntRect(IntOffset.Zero, it.size()), at) }
        is FeedPicture.Dark, FeedPicture.Outside -> Unit
    }
}

private fun DrawScope.still(
    look: WallLook,
    film: FilmDef,
    frame: Int,
    at: Rect,
) {
    val strip = film.stills.strip
    val sheet = look.stills[strip.sheet] ?: return
    val still = strip.stillAt(frame, film.size.frames)
    val cell = IntSize(sheet.width / strip.columns, sheet.height / strip.rows)
    val corner = IntOffset(still % strip.columns * cell.width, still / strip.columns * cell.height)
    fill(sheet, IntRect(corner, cell), at)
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

/** The time a camera prints on its picture. Its digits are measured once, so a running clock measures and composes nothing. */
internal class ClockFace(
    text: TextMeasurer,
    style: TextStyle,
) {
    private val digits = List(TEN) { text.measure(it.toString(), style) }
    private val colon = text.measure(":", style)
    private val digit = digits.maxOf { it.size.width }.toFloat()

    fun DrawScope.print(
        clock: WallClock,
        feed: WallFeed,
        place: Long,
        inset: Float,
        hurrying: Boolean = false,
    ) {
        val day = clock.wall.span.starts.epochMinute * MINUTE + clock.printed(feed, place).floorDiv(SECOND)
        val seconds = day.mod(DAY).toInt()
        val edge = colon.size.width / HALF.toFloat()
        val high = colon.size.height.toFloat()
        val time = digit * SIX + colon.size.width * HALF + edge * HALF
        val size = Size(if (hurrying) time + high + edge else time, high)
        drawRoundRect(Color.Black, Offset(inset, inset), size, CornerRadius(edge), alpha = SHADE)
        var x = inset + edge
        for (part in intArrayOf(seconds / HOUR, seconds / MINUTE % MINUTE, seconds % MINUTE)) {
            drawText(digits[part / TEN], topLeft = Offset(x, inset))
            drawText(digits[part % TEN], topLeft = Offset(x + digit, inset))
            x += digit * HALF
            if (x < time) drawText(colon, topLeft = Offset(x, inset))
            x += colon.size.width
        }
        if (hurrying) forward(Offset(inset + time, inset), high)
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
        const val SECOND = 1_000L
        const val MINUTE = 60
        const val HOUR = 3_600
        const val DAY = 86_400L
        const val SHADE = 0.6f
        const val ARROW = 0.4f
        const val TOP = 0.28f
        const val WHOLE = 1f
        const val LINE = 0.1f
    }
}

private const val HALF = 2
private const val SMALL = 9
