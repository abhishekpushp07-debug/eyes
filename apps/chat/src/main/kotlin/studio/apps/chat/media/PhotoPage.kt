package studio.apps.chat.media

import androidx.compose.runtime.Immutable
import studio.engine.world.Item
import studio.kernel.ThreadId

@Immutable
internal class PhotoPage(
    val thread: ThreadId,
    val item: Item,
    val page: Int,
)
