package studio.apps.chat.media

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path

private const val TILE_RATIO = 2f
private const val BLOCK_ALPHA = 0.16f
private const val ROAD_ALPHA = 0.35f
private const val PIN_CORE = 0.4f

@Composable
internal fun locationCardView(
    label: String,
    tile: LocationTile,
    modifier: Modifier = Modifier,
    image: @Composable (String) -> Unit,
) {
    val palette = LocalMediaPalette.current
    Column(modifier.clip(MediaTokens.rounded).background(palette.surface)) {
        Box(Modifier.fillMaxWidth().aspectRatio(TILE_RATIO), propagateMinConstraints = true) {
            if (tile is LocationTile.Supplied) image(tile.assetId)
            if (tile is LocationTile.Abstract) mapBlocks(tile)
            Canvas(Modifier.fillMaxSize()) {
                val radius = MediaTokens.inset.toPx()
                val head = center - Offset.Zero.copy(y = radius)
                val tail =
                    Path().apply {
                        moveTo(head.x - radius, head.y)
                        lineTo(head.x + radius, head.y)
                        lineTo(center.x, center.y + radius)
                        close()
                    }
                drawPath(tail, palette.accent)
                drawCircle(palette.accent, radius, head)
                drawCircle(palette.surface, radius * PIN_CORE, head)
            }
        }
        mediaText(label, Modifier.padding(MediaTokens.inset), MediaTokens.body)
    }
}

@Composable
private fun mapBlocks(tile: LocationTile.Abstract) {
    val palette = LocalMediaPalette.current
    Canvas(Modifier.fillMaxSize()) {
        for (block in tile.blocks) {
            drawRect(
                palette.muted.copy(alpha = BLOCK_ALPHA),
                Offset(size.width * block.left, size.height * block.top),
                Size(size.width * block.width, size.height * block.height),
            )
        }
        for (road in tile.roads) {
            drawLine(
                palette.muted.copy(alpha = ROAD_ALPHA),
                Offset(size.width * road.start.x, size.height * road.start.y),
                Offset(size.width * road.end.x, size.height * road.end.y),
                MediaTokens.small.toPx(),
            )
        }
    }
}
