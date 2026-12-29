package studio.apps.chat.media

import androidx.compose.runtime.Immutable
import studio.apps.chat.list.Receipt

@Immutable
internal data class PhotoBubble(
    val time: String,
    val outgoing: Boolean,
    val caption: String? = null,
    val forwarded: Boolean = false,
    val receipt: Receipt? = null,
)
