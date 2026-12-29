package studio.engine.query

import studio.engine.session.TitleSession
import studio.engine.vm.MediaOrigin
import studio.engine.world.Item
import studio.kernel.ThreadId

fun TitleSession.mediaOrigin(thread: ThreadId, item: Item): MediaOrigin? =
    if (thread.value == "visible" && item is Item.Bubble) MediaOrigin(1, 9, "pack") else null
