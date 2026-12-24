package studio.apps.evidence.card

import androidx.compose.runtime.Immutable
import studio.apps.evidence.board.HeldPin

internal enum class CardSize {
    Row,
    Tile,
    Full,
}

@Immutable
internal data class PinCardData(
    val id: String,
    val title: String,
    val source: String,
    val thumbnail: String?,
    val player: Boolean,
) {
    companion object {
        fun from(pin: HeldPin): PinCardData =
            PinCardData(pin.key, pin.title, pin.source.label, pin.source.thumbnail?.id, pin.player)
    }
}
