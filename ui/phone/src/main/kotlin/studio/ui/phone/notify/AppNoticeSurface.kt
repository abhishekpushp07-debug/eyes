package studio.ui.phone.notify

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import studio.script.model.ir.AssetRef
import studio.ui.phone.plugin.ImageSlot
import studio.ui.phone.plugin.PhoneImage

internal val LocalNoticeIcons = staticCompositionLocalOf<ImageSlot?> { null }

private const val ICON = 36
private const val CORNER = 11
private const val TINT = 0.12f

/** A declared icon needs both an installed image service and a digest from this title. */
@Composable
internal fun externalNoticeIcon(
    app: AppNotice,
    hash: String?,
    palette: NoticePalette,
) {
    val slot = LocalNoticeIcons.current
    val id = app.icon
    val shape = RoundedCornerShape(CORNER.dp)
    val icon = Modifier.size(ICON.dp)
    if (slot == null || id == null || hash.isNullOrBlank()) {
        val tint = palette.title.color.copy(alpha = TINT)
        Box(icon.background(tint, shape), contentAlignment = Alignment.Center) {
            BasicText(app.letter, style = palette.title)
        }
    } else {
        val asset = remember(id, hash) { PhoneImage(AssetRef(id.value, "image", false, hash = hash)) }
        val px = with(LocalDensity.current) { ICON.dp.roundToPx() }
        slot.Image(asset, IntSize(px, px), icon.clip(shape), null)
    }
}
