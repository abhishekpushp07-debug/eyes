package studio.apps.evidence.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import studio.apps.evidence.board.GroupOrigin
import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.board.PinSource
import studio.apps.evidence.card.PinThumbnail
import studio.apps.evidence.custody.mountedLabel
import studio.apps.evidence.picker.EvidenceRecents
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.kit.components.PrimaryButton
import studio.ui.phone.plugin.LocalArgumentLinks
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

private fun HeldPin.thumbnail(
    grant: PinId?,
    media: EvidenceMedia?,
    photos: PhotoSlot?,
): PinThumbnail? {
    if (photos == null) return null
    val photo = source.thumbnail ?: grant?.let { media?.image?.invoke(it) }?.takeIf { it.kind == "image" }
    return photo?.let { PinThumbnail(it, photos) }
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
    val image = pin.thumbnail(grant, media, photos)
    val detail = pin.details(links, model, image)
    val fallback: ((PinSource) -> Unit)? = if (origin == null) null else { _ -> origin() }
    key(pin.key) {
        GroupOrigin(pin, links?.bookmarks) { source, showing ->
            val routes = actions.copy(showSource = source ?: fallback, active = { actions.active() && showing() })
            PinDetailView(detail, routes, image) {
                detail.modelKey?.let { media?.models?.entry?.invoke(it) }
                grant?.let { LocalPinPage.current(it) }
                mountedLabel(links, grant)
                pinAnswers(grant, pin.key, pin.title, links?.answers)
            }
        }
    }
}

@Composable
private fun pinAnswers(
    grant: PinId?,
    key: String,
    title: String,
    answers: EvidenceAnswers?,
) {
    val offer = if (grant == null) null else LocalArgumentLinks.current?.offer(Target.Pin(grant))
    if (offer == null) {
        answers?.Answers(key, title)
    } else {
        PrimaryButton(Studio.lexicon.text(LexKeys.ARGUMENT_USE), { if (!offer()) return@PrimaryButton })
    }
}
