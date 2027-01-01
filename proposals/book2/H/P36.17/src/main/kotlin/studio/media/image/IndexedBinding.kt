package studio.media.image

import java.io.IOException

/** On the serial host, install must only replace the slot used by the binding's display and failure callbacks. */
internal fun <I : Any> SizedDecode<I>.Binding.bindIndexed(
    previews: PreviewFirst<I>,
    index: PreviewFirst.Index,
    selected: PreviewFirst.Asset,
    picture: SizedDecode.Picture,
    box: SizedDecode.Size,
    resolve: (String) -> PreviewFirst.Asset?,
    shader: Boolean = false,
    install: (PreviewFirst.Slot<I>) -> Unit,
) {
    clear()
    val slot = previews.bindIndexed(selected, index)
    val matches = index.imageOrdinal(selected) >= 0 && selected.sha256 == picture.hash?.hex &&
        selected.width in 1..2048 && selected.height in 1..2048 &&
        selected.width == picture.source.width && selected.height == picture.source.height &&
        try {
            resolve(picture.uri) == selected
        } catch (_: IOException) {
            false
        }
    // Mark only the new slot. A missing preview alone still permits a verified full read.
    if (!matches) slot.complete(null, 0L)
    install(slot)
    if (matches) bind(picture, box, shader)
}
