package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import studio.apps.chat.list.RowStyle
import studio.apps.chat.list.ThreadLabel
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.AssetRef
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.ImageServices
import studio.ui.phone.plugin.ImageSlot
import studio.ui.phone.plugin.SessionPhoneHost
import kotlin.math.roundToInt

private const val AVATAR_SCALE = 2
private const val LIMIT_PX = 4096
private const val EMPTY = 0

/** An image needs both the visible label's declaration and the corresponding title asset. */
internal fun ChatPlugin.avatarAsset(
    title: TitlePack,
    label: ThreadLabel,
): AssetRef? {
    val id = label.avatar ?: return null
    if (label.id !in threads || AssetId.of(id.value).getOrNull() != id) return null
    if (declaredAvatar(title, label) != id) return null
    val hash = title.assets[id.value] ?: return null
    val digest = runCatching { ContentHash(hash) }.getOrNull() ?: return null
    return AssetRef(id.value, "image", false, hash = digest.hex)
}

private fun ChatPlugin.declaredAvatar(
    title: TitlePack,
    label: ThreadLabel,
): AssetId? {
    val direct = title.cast.threads.singleOrNull { it.id == label.id } ?: return null
    if (direct.host != appId || direct.kind != label.kind) return null
    when (direct.kind) {
        ThreadKind.CHAT, ThreadKind.SMS, ThreadKind.ARCHIVE -> Unit
        ThreadKind.GROUP, ThreadKind.UNKNOWN_NUMBER, ThreadKind.APP -> return null
    }
    val members = direct.members.map { member -> title.cast.contacts.singleOrNull { it.id == member } ?: return null }
    val peer = members.singleOrNull { it.kind != ContactKind.ME } ?: return null
    return peer.avatar?.takeIf { peer.kind == ContactKind.PERSON }
}

/** Reuse the title image service for both the row and the smaller header. */
internal fun ChatPlugin.sessionAvatarStyle(
    host: SessionPhoneHost<*, *, *>,
    base: RowStyle,
): RowStyle {
    val images = (host.services as? ImageServices)?.images ?: return base
    val avatar: @Composable (ThreadLabel) -> Unit = { label ->
        key(host, label.id, label.kind, label.avatar) {
            val asset = remember(this) { avatarAsset(host.title, label) }
            if (asset == null) base.avatar(label) else avatarBox(images, asset) { base.avatar(label) }
        }
    }
    return RowStyle(base.palette, avatar, base.typing, base.describe, base.shape)
}

@Composable
private fun avatarBox(
    images: ImageSlot,
    asset: AssetRef,
    fallback: @Composable () -> Unit,
) {
    var bounds by remember { mutableStateOf(IntSize.Zero) }
    Box(Modifier.fillMaxSize().onSizeChanged { bounds = it }) {
        fallback()
        val side = with(LocalDensity.current) { minOf(bounds.width, bounds.height).toDp().value.roundToInt() }
        if (side > EMPTY) {
            val pixels = side.coerceAtMost(LIMIT_PX / AVATAR_SCALE) * AVATAR_SCALE
            images.Image(asset, IntSize(pixels, pixels), Modifier.matchParentSize(), null)
        }
    }
}
