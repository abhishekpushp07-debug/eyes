package studio.apps.evidence.card

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import studio.script.model.ir.AssetRef
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.PhotoSlot

/** Supplied by the current revealed projection. A card never searches a pack by id. */
@Stable
internal class PinThumbnail(
    val asset: AssetRef,
    val slot: PhotoSlot,
)

@Composable
internal fun PinCard(
    data: PinCardData,
    size: CardSize,
    modifier: Modifier = Modifier,
    thumbnail: PinThumbnail? = null,
    inPicker: Boolean = false,
) {
    val ink = if (Studio.dark) Studio.colors.onPaper else Studio.colors.onAccent
    val gap = Studio.dimens.space8
    val labelLines = if (inPicker) Int.MAX_VALUE else SINGLE_LINE
    // Picker buttons own clipping and the complete spoken label, including the disabled state.
    val surface =
        if (inPicker) {
            Modifier.background(Studio.colors.pin, Studio.shapes.card)
        } else {
            Modifier.semantics(mergeDescendants = true) {}.clip(Studio.shapes.card).background(Studio.colors.pin)
        }
    Row(
        modifier.fillMaxWidth().then(surface).padding(Studio.dimens.space12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        if (size == CardSize.Row) {
            pinGlyph(data.player, ink)
            Text(data.title, style = Studio.type.label, color = ink, maxLines = labelLines)
        } else {
            val full = size == CardSize.Full
            val image = thumbnail?.takeIf { it.asset.id == data.thumbnail }
            if (image != null) pinPhoto(image)
            Column(verticalArrangement = Arrangement.spacedBy(Studio.dimens.space4)) {
                Text(
                    data.title,
                    style = if (full) Studio.type.title else Studio.type.body,
                    color = ink,
                    maxLines = if (full || inPicker) Int.MAX_VALUE else TILE_LINES,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space4),
                ) {
                    pinGlyph(data.player, ink)
                    Text(data.source, style = Studio.type.label, color = ink, maxLines = labelLines)
                }
            }
        }
    }
}

@Composable
private fun pinGlyph(
    player: Boolean,
    ink: Color,
) {
    Icon(if (player) Icons.PinFilled else Icons.Pin, null, Modifier.size(Studio.dimens.space16), ink)
}

@Composable
private fun pinPhoto(image: PinThumbnail) {
    val edge = Studio.dimens.minTouchTarget
    val px = with(LocalDensity.current) { edge.roundToPx() }
    val bucket = remember(image.slot, px) { image.slot.thumbnailSize(IntSize(px, px)) } ?: return
    if (bucket.width <= NO_PIXELS || bucket.height <= NO_PIXELS) return
    key(image.slot, image.asset) {
        image.slot.Image(PhoneImage(image.asset), bucket, Modifier.size(edge).clip(Studio.shapes.card), null)
    }
}

private const val NO_PIXELS = 0
private const val SINGLE_LINE = 1
private const val TILE_LINES = 2
