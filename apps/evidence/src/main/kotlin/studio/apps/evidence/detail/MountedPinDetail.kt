package studio.apps.evidence.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.card.PinThumbnail
import studio.apps.evidence.picker.EvidenceRecents
import studio.kernel.PinId
import studio.kernel.ThreadId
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
    internal val openMessage: ((ThreadId, Int) -> Unit)? = null,
    internal val recent: EvidenceRecents? = null,
)

private fun HeldPin.messageJump(media: EvidenceMedia?): (() -> Unit)? {
    val open = media?.openMessage ?: return null
    val thread = source.thread?.let { ThreadId.of(it).getOrNull() } ?: return null
    val seq = source.key.toIntOrNull() ?: return null
    return { open(thread, seq) }
}

private fun HeldPin.details(
    links: EvidenceActions?,
    model: String?,
    image: PinThumbnail?,
): PinDetail {
    val row = if (image == null) this else copy(source = source.copy(thumbnail = image.asset))
    val history = links?.history?.invoke(key)
    val time = history?.savedAt?.takeIf { it.isNotBlank() } ?: source.episode
    return PinDetail(row, time, history?.shownTo.orEmpty(), model)
}

@Composable
internal fun MountedPinDetail(
    pin: HeldPin,
    actions: DetailActions,
    links: EvidenceActions?,
    photos: PhotoSlot?,
) {
    val origin = links?.source?.invoke(pin.key) ?: pin.messageJump(links?.media)
    val media = links?.media
    val recent = media?.recent
    if (recent != null) LaunchedEffect(pin.key, recent) { recent.viewed(pin.key) }
    val grant = if (pin.player) null else PinId(pin.key)
    val model = grant?.let { media?.models?.lookup?.invoke(it) }?.takeIf { it.isNotBlank() }
    val photo = pin.source.thumbnail ?: grant?.let { media?.image?.invoke(it) }?.takeIf { it.kind == "image" }
    val image = if (photos != null && photo != null) PinThumbnail(photo, photos) else null
    val detail = pin.details(links, model, image)
    val callbacks =
        actions.copy(
            showSource = if (origin == null) null else { _ -> origin() },
            model = media?.models?.entry,
        )
    key(pin.key) {
        PinDetailView(detail, callbacks, image) { links?.answers?.Answers(pin.key) }
    }
}
