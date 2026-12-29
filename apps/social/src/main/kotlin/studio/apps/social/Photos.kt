package studio.apps.social

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import studio.kernel.AssetId
import studio.script.model.ir.AssetRef
import studio.ui.kit.Studio
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.PhotoSlot

/** Pictures of the feed out of the title's own store. Its place is measured first and stays quiet until the picture is there. */
internal fun photos(
    slot: PhotoSlot?,
    find: (AssetId) -> AssetRef?,
): PictureSlot =
    { id, modifier ->
        BoxWithConstraints(modifier.background(Studio.colors.surface2)) {
            val bounds = IntSize(constraints.maxWidth, constraints.maxHeight)
            val ref = remember(id) { find(id) }
            val size = remember(slot, bounds) { slot?.thumbnailSize(bounds) }
            if (slot != null && ref != null && size != null) {
                key(id) { Picture(slot, ref, size) }
            }
        }
    }

@Composable
private fun Picture(
    slot: PhotoSlot,
    ref: AssetRef,
    size: IntSize,
) = slot.Image(PhoneImage(ref), size, Modifier.fillMaxSize(), null)
