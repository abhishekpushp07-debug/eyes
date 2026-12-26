package studio.apps.chat.media

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import studio.apps.chat.list.fitExcerpt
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
private const val ONE_LINE = 1
private const val SIDES = 2
private const val NO_SPACE = 0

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
    Box(
        modifier
            .then(if (expanded) Modifier.fillMaxSize() else Modifier.fillMaxWidth().aspectRatio(card.ratio))
            .clip(MediaTokens.rounded)
            .background(shade),
    ) {
        hatch(palette.ink)
        if (expanded) {
            openedBrief(brief, palette.ink)
            return@Box
        }
        mediaText(
            "PLACEHOLDER",
            Modifier
                .align(Alignment.TopEnd)
                .padding(MediaTokens.gap)
                .background(palette.surface, MediaTokens.badge)
                .padding(MediaTokens.small),
            MediaTokens.label,
        )
        val byline = LocalMediaWords.current.mediaByline(card.sender, card.time)
        thumbnailLabel(byline, brief, palette.ink, Modifier.align(Alignment.CenterStart))
    }
}

/** Keep the heading and byline between the corner badges, even on a shallow photo. */
@Composable
private fun thumbnailLabel(
    byline: String,
    brief: String?,
    ink: Color,
    modifier: Modifier,
) {
    val title = MediaTokens.title
    val style = MediaTokens.detail
    val measure = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier.padding(horizontal = MediaTokens.inset)) {
        val limits = Constraints(maxWidth = constraints.maxWidth)
        val heading = measure.measure(PHOTO, title, constraints = limits).size
        val spare = (constraints.maxHeight - heading.height).coerceAtLeast(NO_SPACE)
        val edge = minOf(with(density) { thumbnailEdge(brief != null).roundToPx() }, spare / SIDES)
        val room = spare - SIDES * edge
        val full = measure.measure(byline, style, constraints = limits)
        val clipped = full.size.height > room && byline.isNotBlank()
        val compact =
            clipped && measure.measure(byline, style, maxLines = ONE_LINE, constraints = limits).size.height > room
        val gap = with(density) { MediaTokens.gap.roundToPx() }
        val width =
            if (compact) (limits.maxWidth - heading.width - gap).coerceAtLeast(NO_SPACE) else limits.maxWidth
        val label = if (clipped) measure.fitExcerpt(byline, style, width) else byline
        Column(Modifier.padding(vertical = with(density) { edge.toDp() })) {
            if (compact) {
                Row(Modifier.fillMaxHeight(), Arrangement.spacedBy(MediaTokens.gap), Alignment.CenterVertically) {
                    mediaText(PHOTO, style = title)
                    thumbnailByline(label, byline)
                }
            } else {
                mediaText(PHOTO, style = title)
                thumbnailByline(label, byline)
            }
            if (brief != null) briefPixels(brief, ink, Modifier.weight(FULL, fill = false))
        }
    }
}

@Composable
private fun thumbnailByline(
    label: String,
    byline: String,
) {
    if (label.isBlank()) return
    val spoken =
        if (label == byline) Modifier else Modifier.fillMaxWidth().semantics { text = AnnotatedString(byline) }
    mediaText(label, spoken, MediaTokens.detail)
}

/** A thumbnail note must clear the label and time badge, even when fonts are enlarged. */
@Composable
private fun thumbnailEdge(hasNote: Boolean): Dp {
    if (!hasNote) return MediaTokens.inset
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
            mediaText("PLACEHOLDER", style = MediaTokens.label)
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
private fun hatch(color: Color) {
    Canvas(Modifier.fillMaxSize()) {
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
