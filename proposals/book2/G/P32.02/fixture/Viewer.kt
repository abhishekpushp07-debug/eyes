package studio.apps.chat.media

import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ir.AssetRef

class PhotoPage(val thread: ThreadId, val item: Item, val page: Int)
fun SessionState.allowsMedia() = allowed

class SessionPhotos(private val lookup: (ThreadId, Item) -> List<AssetRef>) {
    fun pages(thread: ThreadId, item: Item) = lookup(thread, item)
}
