package studio.ui.phone.notify

import androidx.compose.animation.core.Animatable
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
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf

private const val SHOWN = 1f
private const val HIDDEN = 0f
private const val GAP = 4
private const val INSET = 14
private const val CORNER = 18
private const val LINES = 2

@Composable
internal fun burstSurface(
    rows: PersistentList<BurstLine>,
    palette: NoticePalette,
    motion: BannerMotion,
) {
    var previous by remember { mutableStateOf(rows) }
    val progress = remember { Animatable(if (rows.isEmpty()) HIDDEN else SHOWN) }
    LaunchedEffect(rows) {
        if (rows.isNotEmpty()) {
            previous = rows
            progress.animateTo(SHOWN, motion.spec)
        } else if (previous.isNotEmpty()) {
            progress.animateTo(HIDDEN, motion.spec)
            previous = persistentListOf()
        }
    }
    if (rows.isNotEmpty() || previous.isNotEmpty()) {
        Column(
            Modifier.bannerPlacement(motion) { progress.value },
            verticalArrangement = Arrangement.spacedBy(GAP.dp),
        ) {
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
