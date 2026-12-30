package studio.engine.session

import kotlinx.serialization.Serializable

/** Where a chat was left: the row at the top, and how far it had gone by. */
@Serializable
public data class ScrollAnchor(
    val seq: Int,
    val offset: Int,
)
