package studio.engine.query

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.director.RevealedWorld.DocumentPreview
import studio.engine.session.TitleSession
import studio.engine.vm.MediaOrigin
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack

/** Source name for the preview shared by list rows and notifications. */
public typealias MediaPreview = Selectors.MediaPreview

/** Only an exact member of this thread prefix can authorize a rich preview. A notice cannot. */
public fun RevealedWorld.mediaPreview(
    thread: ThreadId,
    item: Item,
    words: Lexicon,
): MediaPreview? {
    val key = MediaItemKey(raw.episode, thread, item)
    val preview = MediaProjection(words).revealedItem(this, key) ?: return null
    return preview.copy(text = preview.text.previewLine())
}

/** Use the familiar list ordering, badge and sender rules with an explicit rich-media formatter. */
internal fun RevealedWorld.mediaThreadRows(
    title: TitlePack,
    state: DirectorState,
    readThrough: Map<ThreadId, Long>,
    words: Lexicon,
): List<ThreadRowData> {
    val projection = MediaProjection(words)
    return threadRows(title, state, readThrough) { thread, item ->
        if (item is Item.Bubble && item.body is Body.Text) {
            null
        } else {
            projection.revealedItem(this, MediaItemKey(raw.episode, thread, item))
        }
    }
}

/** Returns the VM's exact media address for this visible item in the active playback only. */
public fun TitleSession.mediaOrigin(
    thread: ThreadId,
    item: Item,
): MediaOrigin? = mediaOrigins.visible(this, thread, item)

private const val DOCUMENT_LINES = 2

public fun RevealedWorld.documentPreview(
    thread: ThreadId,
    item: Item.Bubble,
): DocumentPreview? {
    val episode = pack ?: return null
    val header = episode.header
    if (raw.episode != EpisodeKey(header.title, header.season, header.episode)) return null
    val asset = (item.body as? Body.Doc)?.asset ?: return null
    val prefix = items(OpContext.InThread(thread))
    if (prefix.getOrNull(prefix.binarySearchBy(item.seq) { it.seq }) !== item) return null
    val document = episode.direction["doc.${asset.value}"] ?: return null
    if (document["id"].documentText() != asset.value || !canPreview(document)) return null
    return document.preview()
}

private fun RevealedWorld.canPreview(document: JsonObject): Boolean {
    val value = document["pin"] ?: return true
    val pin = value.documentText()?.let { PinId.of(it).getOrNull() } ?: return false
    val grant = raw.inventory.pins[pin] ?: return false
    return grant.grantedSeq <= revealed
}

private fun JsonElement?.documentText(): String? =
    (this as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }

private fun JsonObject.preview(): DocumentPreview? {
    val template = this["template"].documentText() ?: return null
    val pages = this["pages"] as? JsonArray ?: return null
    if (pages.any { it.documentText() == null }) return null
    val first = pages.firstOrNull().documentText() ?: return null
    val lines = first.lineSequence().take(DOCUMENT_LINES).joinToString("\n")
    return DocumentPreview(template, pages.size, lines).takeIf { lines.isNotBlank() }
}
