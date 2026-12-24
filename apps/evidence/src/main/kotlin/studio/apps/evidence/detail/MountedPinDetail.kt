package studio.apps.evidence.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.card.PinThumbnail
import studio.kernel.PinId
import studio.script.model.ir.AssetRef
import studio.ui.phone.plugin.PhotoSlot

/** Install the resolver and entry together, scoped to the active phone. */
public class EvidenceModels(
    internal val lookup: (PinId) -> String?,
    internal val entry: @Composable (String) -> Unit,
)

public class EvidenceMedia(
    internal val models: EvidenceModels? = null,
    internal val image: (PinId) -> AssetRef? = { null },
)

@Composable
internal fun MountedPinDetail(
    pin: HeldPin,
    actions: DetailActions,
    links: EvidenceActions?,
    photos: PhotoSlot?,
) {
    val origin = links?.source?.invoke(pin.key)
    val media = links?.media
    val grant = if (pin.player) null else PinId(pin.key)
    val model = grant?.let { media?.models?.lookup?.invoke(it) }?.takeIf { it.isNotBlank() }
    val photo = grant?.let { media?.image?.invoke(it) }?.takeIf { it.kind == "image" }
    val image = if (photos != null && photo != null) PinThumbnail(photo, photos) else null
    val row = if (image == null) pin else pin.copy(source = pin.source.copy(thumbnail = image.asset.id))
    val savedAt = links?.savedAt?.invoke(pin.key)?.takeIf { it.isNotBlank() } ?: pin.source.episode
    val history = links?.shownTo?.invoke(pin.key).orEmpty()
    val detail = PinDetail(row, savedAt, history, model)
    val callbacks =
        actions.copy(
            showSource = if (origin == null) null else { _ -> origin() },
            model = media?.models?.entry,
        )
    key(pin.key) {
        PinDetailView(detail, callbacks, image) { links?.answers?.Answers(pin.key) }
    }
}
