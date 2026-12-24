package studio.engine.query

import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.session.TitleSession
import studio.engine.vm.MediaOrigin
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.ir.Body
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
