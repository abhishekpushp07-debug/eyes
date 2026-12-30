package studio.apps.chat.media

import androidx.compose.runtime.Immutable
import studio.apps.chat.list.Receipt
import studio.apps.chat.timeline.TimeMark

@Immutable
@Suppress("LongParameterList") // All of it is shown on one picture.
internal data class PhotoBubble(
    val time: String,
    val outgoing: Boolean,
    val caption: String? = null,
    val forwarded: Boolean = false,
    val receipt: Receipt? = null,
    val mark: TimeMark? = null,
)
