package studio.ui.phone.notify

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private const val GAP = 4
private const val INSET = 14
private const val CORNER = 18
private const val LINES = 2

@Composable
internal fun burstSurface(
    rows: List<BurstLine>,
    palette: NoticePalette,
    motion: BannerMotion,
) {
    var previous by remember { mutableStateOf(emptyList<BurstLine>()) }
    LaunchedEffect(rows) { if (rows.isNotEmpty()) previous = rows }
    val duration = motion.durationMs
    val enter = if (motion.reduceMotion) fadeIn(tween(duration)) else slideInVertically(tween(duration)) { -it }
    val exit = if (motion.reduceMotion) fadeOut(tween(duration)) else slideOutVertically(tween(duration)) { -it }
    AnimatedVisibility(visible = rows.isNotEmpty(), enter = enter, exit = exit) {
        Column(verticalArrangement = Arrangement.spacedBy(GAP.dp)) {
            for (row in rows.ifEmpty { previous }) {
                key(row.index) {
                    val item =
                        Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = row.scale
                                scaleY = row.scale
                            }.background(palette.surface, RoundedCornerShape(CORNER.dp))
                            .padding(INSET.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    BasicText(
                        row.text,
                        item,
                        style = palette.detail,
                        maxLines = LINES,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
