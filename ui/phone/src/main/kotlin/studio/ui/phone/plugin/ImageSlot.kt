package studio.ui.phone.plugin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import studio.script.model.ir.AssetRef

/** The model freezes picture regions and waveform peaks on input and decode. */
@Immutable
public data class PhoneImage(
    public val ref: AssetRef,
)

/** A title-bound capability. The phone requests only already revealed assets at their reserved size. */
@Stable
public interface ImageSlot {
    @Composable
    @Suppress("ktlint:standard:function-naming") // Image is the public Compose slot contract.
    public fun Image(
        asset: PhoneImage,
        sizePx: IntSize,
        modifier: Modifier,
        contentDescription: String?,
    )

    public fun prefetch(
        asset: AssetRef,
        sizePx: IntSize,
    )
}

/** Hosts that support pictures include this capability in PhoneHost.services. */
public interface ImageServices {
    public val images: ImageSlot
}

/** The rounded target is shared by the cache request, on-screen reservation and actual decode. */
@Stable
public interface PhotoSlot : ImageSlot {
    public fun thumbnailSize(bounds: IntSize): IntSize?

    public fun viewerSize(
        window: IntSize,
        source: IntSize,
    ): IntSize?

    public suspend fun prefetchViewer(
        asset: AssetRef,
        sizePx: IntSize,
    )
}

public interface PhotoServices : ImageServices {
    override val images: PhotoSlot
}
