package studio.apps.chat.media

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow

private const val NO_FLAGS = 0
private const val SATURATION = 0.34f
private const val LIGHTNESS = 0.48f
private const val TINT = 0.18f
private const val HAIRLINE_ALPHA = 0.06f
private const val TOP = 0f
private const val FULL = 1f
private const val BRIEF_LINES = 7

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
    val palette = LocalMediaPalette.current
    val shade = lerp(palette.surface, Color.hsl(card.hue, SATURATION, LIGHTNESS), TINT)
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(card.ratio)
            .clip(MediaTokens.rounded)
            .background(shade),
    ) {
        hatch(palette.ink)
        mediaText(
            "PLACEHOLDER",
            Modifier
                .align(Alignment.TopEnd)
                .padding(MediaTokens.gap)
                .background(palette.surface, MediaTokens.badge)
                .padding(MediaTokens.small),
            MediaTokens.label,
        )
        Column(Modifier.align(Alignment.CenterStart).padding(MediaTokens.inset)) {
            mediaText("PHOTO", style = MediaTokens.title)
            val byline = LocalMediaWords.current.mediaByline(card.sender, card.time)
            if (byline.isNotBlank()) mediaText(byline, style = MediaTokens.detail)
            if (brief != null) briefPixels(brief, palette.ink, Modifier.weight(FULL, fill = false))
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
