package studio.apps.chat.media

import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.ThreadId

class PhotoPage(val thread: ThreadId, val item: Item, val page: Int)
fun SessionState.allowsMedia() = allowed
