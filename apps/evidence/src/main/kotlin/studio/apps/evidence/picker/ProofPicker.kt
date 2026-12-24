package studio.apps.evidence.picker

import androidx.compose.runtime.Composable
import studio.apps.evidence.board.BoardState
import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.board.PinSource
import studio.apps.evidence.card.CardSize
import studio.apps.evidence.card.PinCard
import studio.apps.evidence.card.PinCardData

/** A revealed inventory entry. Handles are opaque, including player bookmarks. */
public data class ProofPin(
    val key: String,
    val title: String,
    val source: String,
    val description: String = "",
    val player: Boolean = false,
) {
    internal fun held(): HeldPin = HeldPin(key, title, description, PinSource(key, source, null, ""), player)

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
    current: () -> Boolean,
    submit: (String) -> Unit,
) {
    private val board = BoardState(newest.asReversed().map { it.held() })
    private val state = PickerState(board, shown, recent)
    private val owner = EvidencePicker(state, current, submit)

    public val keys: List<String> get() = state.results.map { it.key }

    public fun choose(key: String): Boolean = owner.select(key)

    @Composable
    public fun Layer(
        open: Boolean,
        dismiss: () -> Unit,
        quote: @Composable () -> Unit,
        content: @Composable () -> Unit,
    ) {
        PickerLayer(owner, open, dismiss, quote, content)
    }
}
