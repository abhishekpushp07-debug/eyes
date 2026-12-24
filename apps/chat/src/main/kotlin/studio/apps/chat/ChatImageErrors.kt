package studio.apps.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import studio.apps.chat.media.AssetFailures
import studio.apps.chat.media.AssetFault
import studio.apps.chat.media.AssetResult
import studio.apps.chat.media.LocalMediaWords
import studio.apps.chat.media.assetUnavailableView
import studio.kernel.AssetId
import studio.script.model.LexKeys
import studio.script.model.ir.AssetRef
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.PhotoSlot

/** Optional photo slot capability. Report failed loads on the UI dispatcher after leaving composition. */
public interface ChatImageErrors {
    public var onImageUnavailable: ((AssetRef) -> Unit)?
}

/** Keep the image reservation stable across thumbnail and viewer errors. Only the live binding can report. */
@Stable
internal class SessionImages(
    private val slot: PhotoSlot,
    private val failures: AssetFailures,
    private val accepts: (AssetRef) -> Boolean,
) : PhotoSlot by slot {
    private val unavailable = mutableStateMapOf<String, AssetFault>()
    private val observer = slot as? ChatImageErrors
    private val listener: (AssetRef) -> Unit = ::failed

    init {
        observer?.onImageUnavailable = listener
    }

    fun detach() {
        val current = observer ?: return
        if (current.onImageUnavailable === listener) current.onImageUnavailable = null
    }

    fun unavailable(asset: AssetRef): Boolean = asset.id in unavailable

    fun failed(asset: AssetRef) {
        if (observer != null && observer.onImageUnavailable !== listener) return
        if (asset.placeholder || !accepts(asset)) return
        val id = AssetId.of(asset.id).getOrNull() ?: return
        unavailable[asset.id] = failures.record(id, AssetFault.UNREADABLE)
    }

    override fun prefetch(
        asset: AssetRef,
        sizePx: IntSize,
    ) {
        if (asset.id !in unavailable) slot.prefetch(asset, sizePx)
    }

    override suspend fun prefetchViewer(
        asset: AssetRef,
        sizePx: IntSize,
    ) {
        if (asset.id !in unavailable) slot.prefetchViewer(asset, sizePx)
    }

    @Composable
    @Suppress("ktlint:standard:function-naming")
    override fun Image(
        asset: PhoneImage,
        sizePx: IntSize,
        modifier: Modifier,
        contentDescription: String?,
    ) {
        val fault = unavailable[asset.ref.id]
        if (fault == null) {
            slot.Image(asset, sizePx, modifier, contentDescription)
        } else {
            val size = with(LocalDensity.current) { DpSize(sizePx.width.toDp(), sizePx.height.toDp()) }
            val label = contentDescription ?: LocalMediaWords.current.text(LexKeys.CHAT_PHOTO)
            assetUnavailableView(AssetResult.Unavailable("photo", size, fault), label, modifier)
        }
    }
}
