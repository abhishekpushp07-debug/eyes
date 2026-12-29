package studio.apps.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import studio.apps.chat.list.RowStyle
import studio.apps.chat.list.ThreadLabel
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.AssetRef
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.ImageServices
import studio.ui.phone.plugin.PhoneImage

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
        ThreadKind.CHAT, ThreadKind.SMS, ThreadKind.ARCHIVE, ThreadKind.CALL -> Unit
        ThreadKind.GROUP, ThreadKind.UNKNOWN_NUMBER, ThreadKind.APP -> return null
    }
    val members = direct.members.map { member -> title.cast.contacts.singleOrNull { it.id == member } ?: return null }
    val peer = members.singleOrNull { it.kind != ContactKind.ME } ?: return null
    return peer.avatar?.takeIf { peer.kind == ContactKind.PERSON }
}

/** Reuse the title image service for both the row and the smaller header. */
internal fun ChatPlugin.sessionAvatarStyle(
    host: ChatHost,
    base: RowStyle,
): RowStyle {
    val images = (host.services as? ImageServices)?.images ?: return base
    val avatar: @Composable (ThreadLabel) -> Unit = { label ->
        key(host, label.id, label.kind, label.avatar) {
            val asset = remember(this) { avatarAsset(host.title, label)?.let(::PhoneImage) }
            if (asset == null) base.avatar(label) else chatAvatar(images, asset) { base.avatar(label) }
        }
    }
    return RowStyle(base.palette, avatar, base.typing, base.describe, base.shape)
}
