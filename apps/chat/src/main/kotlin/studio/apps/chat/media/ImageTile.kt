package studio.apps.chat.media

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import studio.apps.chat.list.fitExcerpt
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons

private const val LINE = 1
private const val NO_ROOM = 0

internal enum class TileOverlay { NONE, COUNT }

/** Only album and gallery cells have neither a timestamp nor a video badge. */
internal val LocalImageTile = staticCompositionLocalOf<TileOverlay?> { null }

@Composable
internal fun imageTile(
    modifier: Modifier,
    counted: Boolean = false,
    content: @Composable () -> Unit,
) {
    val overlay = if (counted) TileOverlay.COUNT else TileOverlay.NONE
    Box(modifier, propagateMinConstraints = true) {
        CompositionLocalProvider(LocalImageTile provides overlay, content = content)
    }
}

/** Leave the center for the album count. An icon can stand in for a long placeholder badge. */
@Composable
internal fun BoxWithConstraintsScope.tileLabels(
    status: String,
    byline: String,
    sender: String? = null,
) {
    val measure = rememberTextMeasurer()
    val style = MediaTokens.label.copy(textAlign = TextAlign.Center)
    val inset = with(LocalDensity.current) { MediaTokens.small.roundToPx() }
    val width = (constraints.maxWidth - inset - inset).coerceAtLeast(NO_ROOM)
    val top = Modifier.align(Alignment.TopCenter).padding(MediaTokens.small)
    val bottom = Modifier.align(Alignment.BottomCenter).padding(MediaTokens.small)
    val badge = measure.fitExcerpt(status, style, width)
    if (sender != null && badge != status) {
        val icon = top.size(MediaTokens.icon).semantics { text = AnnotatedString(status) }
        Icon(Icons.Camera, null, icon, tint = LocalMediaPalette.current.ink)
    } else {
        mediaText(badge, top.fillMaxWidth().semantics { text = AnnotatedString(status) }, style, maxLines = LINE)
    }
    val visible = if (!sender.isNullOrBlank() && measure.measure(byline, style).size.width > width) sender else byline
    val label = measure.fitExcerpt(visible, style, width)
    mediaText(label, bottom.fillMaxWidth().semantics { text = AnnotatedString(byline) }, style, maxLines = LINE)
}
