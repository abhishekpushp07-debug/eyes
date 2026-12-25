package studio.apps.chat.proof

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.engine.query.Pins
import studio.engine.vm.Input
import studio.kernel.ThreadId

internal val LocalSubmittedProofs = staticCompositionLocalOf<SubmittedProofs?> { null }

/** Session callbacks record addresses only. Look up the sender, text and card again on every display. */
@Stable
internal class SubmittedProofs {
    private data class Address(
        val thread: ThreadId,
        val after: Int,
    )

    private val rows = mutableStateMapOf<Address, PersistentList<SubmittedProof>>()

    operator fun get(
        thread: ThreadId,
        seq: Int,
    ): PersistentList<SubmittedProof>? = if (rows.isEmpty()) null else rows[Address(thread, seq)]

    fun accept(
        thread: ThreadId,
        after: Int,
        proof: SubmittedProof,
    ) {
        val address = Address(thread, after)
        Snapshot.withMutableSnapshot {
            val list = rows[address] ?: persistentListOf()
            rows[address] = list.adding(proof)
        }
    }

    fun shown(index: Int): Set<String> =
        buildSet {
            for (group in rows.values) {
                for (proof in group) if (proof.index == index) add(proof.pin)
            }
        }
}

@Stable
internal class SubmittedProof(
    val index: Int,
    val anchor: Int,
    val pin: String,
    private val sentAt: Long,
    origin: Rect?,
) {
    private var start = origin

    fun visible(
        inventory: Pins?,
        archived: Boolean,
    ): Boolean {
        if (archived || inventory == null) return false
        if (inventory.held.any { it.value == pin }) return true
        return inventory.saved.any { Input.Present(index, it).pin.value == pin }
    }

    /** Consume the measurement once, even for reduced motion. Never replay a flight after a later scroll. */
    fun launch(now: Long): Rect? {
        val bounds = start
        start = null
        return bounds?.takeIf { !it.isEmpty && now - sentAt in START..ProofFlow.SEND_MS }
    }

    private companion object {
        const val START = 0L
    }
}
