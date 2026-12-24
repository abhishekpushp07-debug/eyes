package studio.apps.evidence.picker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.apps.evidence.board.BoardState
import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.board.PinSource
import studio.apps.evidence.card.CardSize
import studio.apps.evidence.card.PinCard
import studio.apps.evidence.card.PinCardData
import studio.apps.evidence.card.PinThumbnail
import studio.script.model.ir.AssetRef
import studio.ui.phone.plugin.PhotoSlot

/** A revealed inventory entry. Handles are opaque, including player bookmarks. */
public data class ProofPin(
    val key: String,
    val title: String,
    val source: String,
    val description: String = "",
    val player: Boolean = false,
    val image: AssetRef? = null,
) {
    internal fun held(): HeldPin = HeldPin(key, title, description, PinSource(key, source, null, "", image?.id), player)

    @Composable
    public fun Row() {
        PinCard(PinCardData.from(held()), CardSize.Row)
    }
}

/** Keep one instance per revealed proof and inventory revision. The caller validates the current publication. */
public class ProofPicker(
    newest: List<ProofPin>,
    shown: Set<String>,
    recent: List<String>,
    private val current: () -> Boolean,
    photos: PhotoSlot? = null,
    private val submit: (String) -> Unit,
) {
    private val board = BoardState(newest.asReversed().map { it.held() })
    private val shown = shown.toSet()
    private val recent = recent.toList()
    private val images =
        if (photos == null) {
            emptyMap()
        } else {
            newest
                .mapNotNull { pin ->
                    pin.image?.let { pin.key to PinThumbnail(it, photos) }
                }.toMap()
        }
    private var owner by mutableStateOf(prepare())

    private fun prepare(): Picker =
        Picker(PickerState(board, shown, recent), current, submit) {
            images[it.key]
        }

    public val keys: List<String> get() = owner.keys

    public fun choose(key: String): Boolean = owner.select(key)

    @Composable
    public fun Layer(
        open: Boolean,
        dismiss: () -> Unit,
        quote: @Composable () -> Unit,
        onOpened: (() -> Unit)? = null,
        content: @Composable () -> Unit,
    ) {
        val active = owner
        // A non-anchor quote can consume a selection without changing the inventory or proof.
        // Prepare a new one-shot picker while hidden so its next open has no inherited search or tap.
        if (!open && active.used) SideEffect { if (owner === active) owner = prepare() }
        PickerLayer(active, open, dismiss, quote, onOpened = onOpened, content = content)
    }
}
