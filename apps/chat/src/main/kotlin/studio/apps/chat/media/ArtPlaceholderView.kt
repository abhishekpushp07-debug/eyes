package studio.apps.chat.media

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.apps.chat.list.fitExcerpt
import studio.apps.chat.timeline.TickBounds
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons
import studio.ui.kit.layout.safeBottom
import studio.ui.kit.layout.safeTop

private const val NO_FLAGS = 0
private const val SATURATION = 0.34f
private const val LIGHTNESS = 0.48f
private const val TINT = 0.18f
private const val HAIRLINE_ALPHA = 0.06f
private const val TOP = 0f
private const val FULL = 1f
private const val BRIEF_LINES = 7
private const val PHOTO = "PHOTO"
private const val BADGE = "PLACEHOLDER"
private const val ONE_LINE = 1
private const val SIDES = 2
private const val NO_SPACE = 0

// Keep any spare pixel at the bottom, like the aspect-ratio layout inside a fixed thumbnail.
private val centerImage = Alignment.Vertical { size, space -> (space - size) / SIDES }

@Composable
internal fun artPlaceholderView(
    card: ArtPlaceholder,
    developmentPack: Boolean,
    modifier: Modifier = Modifier,
    readBrief: () -> String? = { null },
) {
    val context = LocalContext.current
    val debuggable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != NO_FLAGS
    val brief = card.displayBrief(developmentPack, debuggable, readBrief)
    val expanded = LocalPhotoViewer.current && brief != null
    val palette = LocalMediaPalette.current
    val shade = lerp(palette.surface, Color.hsl(card.hue, SATURATION, LIGHTNESS), TINT)
    val single = LocalPhotoTime.current != null && LocalImageTile.current == null
    val frame = if (single) modifier.wrapContentHeight(centerImage) else modifier
    Box(frame.clip(MediaTokens.rounded).background(shade)) {
        // A bucketed thumbnail can have a different aspect. Keep its labels inside the actual image bounds.
        val image = if (expanded) Modifier.fillMaxSize() else Modifier.fillMaxWidth().aspectRatio(card.ratio)
        hatch(palette.ink, image)
        if (expanded) {
            openedBrief(brief, palette.ink)
        } else if (LocalImageTile.current != null) {
            val byline = LocalMediaWords.current.mediaByline(card.sender, card.time)
            BoxWithConstraints(Modifier.matchParentSize().semantics { text = AnnotatedString(PHOTO) }) {
                tileLabels(BADGE, byline, card.sender)
            }
        } else {
            thumbnailLabel(card, brief, Modifier.matchParentSize())
        }
    }
}

/** Keep every label clear of the timestamp, including when a thumbnail has no visible brief. */
@Composable
private fun thumbnailLabel(
    card: ArtPlaceholder,
    brief: String?,
    modifier: Modifier,
) {
    val title = MediaTokens.title
    val style = MediaTokens.detail
    val measure = rememberTextMeasurer()
    val density = LocalDensity.current
    val byline = LocalMediaWords.current.mediaByline(card.sender, card.time)
    val inset = with(density) { MediaTokens.inset.roundToPx() }
    BoxWithConstraints(modifier, contentAlignment = Alignment.CenterStart) {
        val width = (constraints.maxWidth - SIDES * inset).coerceAtLeast(NO_SPACE)
        val limits = Constraints(maxWidth = width)
        val heading = measure.measure(PHOTO, title, constraints = limits).size
        val stamp = measure.measure(card.time, style).size
        val spare = (constraints.maxHeight - heading.height).coerceAtLeast(NO_SPACE)
        if (spare < SIDES * (stamp.height + inset)) {
            shallowPhoto(BADGE, card.sender, byline, stamp.width, measure)
            return@BoxWithConstraints
        }
        val edge = minOf(with(density) { thumbnailEdge().roundToPx() }, spare / SIDES)
        val room = spare - SIDES * edge
        val full = measure.measure(byline, style, constraints = limits)
        val clipped = full.size.height > room && byline.isNotBlank()
        val compact =
            clipped && measure.measure(byline, style, maxLines = ONE_LINE, constraints = limits).size.height > room
        val gap = with(density) { MediaTokens.gap.roundToPx() }
        val available =
            if (compact) (limits.maxWidth - heading.width - gap).coerceAtLeast(NO_SPACE) else limits.maxWidth
        val label = if (clipped) measure.fitExcerpt(byline, style, available) else byline
        val noteEdge = measure.briefEdge(brief, label, limits, spare, stamp.height + inset)
        photoDetails(byline, label, compact, minOf(edge, noteEdge ?: edge), brief.takeIf { noteEdge != null })
    }
}

/** Spend spare padding before cutting into the first line. The badge and clock keep their space. */
@Composable
private fun TextMeasurer.briefEdge(
    brief: String?,
    label: String,
    limits: Constraints,
    spare: Int,
    bottom: Int,
): Int? {
    if (brief == null) return null
    val style = MediaTokens.detail
    val line = measure(brief, style, maxLines = ONE_LINE, constraints = limits, skipCache = true).size.height
    val edge = (spare - measure(label, style, constraints = limits).size.height - line) / SIDES
    val badge = measure(BADGE, MediaTokens.label, constraints = limits).size.height
    val top = with(LocalDensity.current) { badge + MediaTokens.gap.roundToPx() + SIDES * MediaTokens.small.roundToPx() }
    return edge.takeIf { it >= maxOf(top, bottom) }
}

@Composable
private fun BoxScope.photoDetails(
    byline: String,
    label: String,
    compact: Boolean,
    edge: Int,
    brief: String?,
) {
    mediaText(
        BADGE,
        Modifier
            .align(Alignment.TopEnd)
            .padding(MediaTokens.gap)
            .background(LocalMediaPalette.current.surface, MediaTokens.badge)
            .padding(MediaTokens.small),
        MediaTokens.label,
    )
    Column(Modifier.padding(horizontal = MediaTokens.inset, vertical = with(LocalDensity.current) { edge.toDp() })) {
        if (compact) {
            Row(Modifier.fillMaxHeight(), Arrangement.spacedBy(MediaTokens.gap), Alignment.CenterVertically) {
                mediaText(PHOTO, style = MediaTokens.title)
                thumbnailByline(label, byline)
            }
        } else {
            mediaText(PHOTO, style = MediaTokens.title)
            thumbnailByline(label, byline)
        }
        if (brief != null) briefPixels(brief, LocalMediaPalette.current.ink, Modifier.weight(FULL, fill = false))
    }
}

/** The first row identifies the image. The second shares the available width with the clock and ticks. */
@Composable
internal fun BoxWithConstraintsScope.shallowPhoto(
    status: String,
    visible: String,
    byline: String,
    timeWidth: Int,
    measure: TextMeasurer,
) {
    val start = Modifier.padding(start = MediaTokens.gap)
    Row(start.align(Alignment.TopStart), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Camera, PHOTO, Modifier.size(MediaTokens.icon), tint = LocalMediaPalette.current.ink)
        mediaText(status, Modifier.padding(start = MediaTokens.small), MediaTokens.label)
    }
    val density = LocalDensity.current
    val occupied = TickBounds.WIDTH_DP.dp + MediaTokens.inset + MediaTokens.gap + MediaTokens.gap
    val room = constraints.maxWidth - timeWidth - with(density) { occupied.roundToPx() }
    val width = room.coerceAtLeast(NO_SPACE)
    val area = start.align(Alignment.BottomStart).padding(bottom = MediaTokens.small)
    Box(area.width(with(density) { width.toDp() })) {
        val label = measure.fitExcerpt(visible.ifBlank { byline }, MediaTokens.label, width)
        thumbnailByline(label, byline, MediaTokens.label)
    }
}

@Composable
private fun thumbnailByline(
    label: String,
    byline: String,
    style: TextStyle = MediaTokens.detail,
) {
    if (label.isBlank()) return
    val spoken =
        if (label == byline) Modifier else Modifier.fillMaxWidth().semantics { text = AnnotatedString(byline) }
    mediaText(label, spoken, style)
}

/** A thumbnail note must clear the label and time badge, even when fonts are enlarged. */
@Composable
private fun thumbnailEdge(): Dp {
    val line = MediaTokens.detail.lineHeight
    return with(LocalDensity.current) { line.toDp() } + MediaTokens.inset + MediaTokens.small
}

/** The toolbar already supplies the byline. Leave it room, and let a long note scroll in full. */
@Composable
private fun openedBrief(
    brief: String,
    color: Color,
) {
    val inset = MediaTokens.inset
    val header = MediaTokens.title.lineHeight
    val byline = with(LocalDensity.current) { header.toDp() } + inset + inset
    val top = byline + MediaTokens.touch + MediaTokens.touch
    val room =
        Modifier
            .fillMaxSize()
            .safeTop()
            .safeBottom()
            .padding(horizontal = inset)
    Box(room.padding(top = top, bottom = MediaTokens.touch), contentAlignment = Alignment.CenterStart) {
        Column {
            mediaText(BADGE, style = MediaTokens.label)
            BoxWithConstraints(Modifier.fillMaxWidth().padding(top = MediaTokens.gap)) {
                val measured =
                    rememberTextMeasurer().measure(
                        text = brief,
                        style = MediaTokens.detail.copy(color = color),
                        constraints = Constraints(maxWidth = constraints.maxWidth),
                    )
                val height = with(LocalDensity.current) { measured.size.height.toDp() }
                val panel = Modifier.verticalScroll(rememberScrollState(), enabled = height > maxHeight)
                Canvas(panel.fillMaxWidth().height(height)) { drawText(measured) }
            }
        }
    }
}

@Composable
private fun hatch(
    color: Color,
    modifier: Modifier,
) {
    Canvas(modifier) {
        val stride = MediaTokens.inset.toPx()
        var start = -size.height
        while (start < size.width) {
            drawLine(color.copy(alpha = HAIRLINE_ALPHA), Offset(start, size.height), Offset(start + size.height, TOP))
            start += stride
        }
    }
}

/** Draw developer guidance without creating a text, selection or accessibility node. */
@Composable
private fun briefPixels(
    brief: String,
    color: Color,
    modifier: Modifier,
) {
    val measure = rememberTextMeasurer()
    val textStyle = MediaTokens.detail.copy(color = color)
    val height = with(LocalDensity.current) { (textStyle.lineHeight * BRIEF_LINES).toDp() }
    Canvas(modifier.fillMaxWidth().height(height)) {
        drawText(
            textMeasurer = measure,
            text = brief,
            style = textStyle,
            maxLines = BRIEF_LINES,
            overflow = TextOverflow.Ellipsis,
            size = size,
        )
    }
}
