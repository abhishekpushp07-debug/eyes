package studio.apps.evidence.picker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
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
) {
    internal fun held(): HeldPin = HeldPin(key, title, description, PinSource(key, source, null, ""), player)

    @Composable
    public fun Row() {
        PinCard(PinCardData.from(held()), CardSize.Row)
    }
}

/** Optional preview lookup for the current inventory only. */
public class PickerInventory(
    internal val newest: List<ProofPin>,
    internal val recent: List<String>,
    internal val photos: PhotoSlot? = null,
    internal val image: (String) -> AssetRef? = { null },
)

/** Keep one instance per revealed proof and inventory revision. The caller validates the current publication. */
@Stable
public class ProofPicker(
    inventory: PickerInventory,
    shown: Set<String>,
    private val current: () -> Boolean,
    private val leave: (() -> Unit)? = null,
    private val submit: (String) -> Unit,
) {
    public constructor(
        newest: List<ProofPin>,
        shown: Set<String>,
        recent: List<String>,
        current: () -> Boolean,
        submit: (String) -> Unit,
    ) : this(PickerInventory(newest, recent), shown, current, submit = submit)

    private val shown = shown.toSet()
    private val recent = inventory.recent.toList()
    private val images =
        inventory.photos
            ?.let { slot ->
                inventory.newest
                    .mapNotNull { pin ->
                        inventory.image(pin.key)?.let { pin.key to PinThumbnail(it, slot) }
                    }.toMap()
            }.orEmpty()
    private val board =
        BoardState(
            inventory.newest.asReversed().map {
                val row = it.held()
                val image = images[row.key]
                if (image == null) row else row.copy(source = row.source.copy(thumbnail = image.asset))
            },
        )
    private var owner by mutableStateOf(prepare())
    private var presented = false

    private fun prepare(): Picker =
        Picker(PickerState(board, shown, recent), current, submit, leave) {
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
        // Rebuild while hidden even after an empty close. A previous card action must never become live again.
        SideEffect {
            if (owner === active) {
                if (!open && (presented || active.used)) owner = prepare()
                presented = open
            }
        }
        active.layerWithQuote(open, dismiss, quote, onOpened, content)
    }
}
