package studio.apps.evidence.board

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import studio.script.model.ir.AssetRef

/** A visible source can be a bubble, a file line, or an info row. No answer metadata crosses here. */
private data class Origin(
    val episode: String,
    val thread: String?,
    val key: String,
)

private fun PinSource.origin(): Origin = Origin(episode, thread, key)

/** AssetRef stores frozen picture metadata and waveform samples. All other source fields are strings. */
@Immutable
internal data class PinSource(
    val key: String,
    val label: String,
    val thread: String?,
    val episode: String,
    val thumbnail: AssetRef? = null,
)

@Immutable
internal data class HeldPin(
    val key: String,
    val title: String,
    val description: String,
    val source: PinSource,
    val player: Boolean,
)

@Immutable
internal sealed interface PinFilter {
    data object All : PinFilter

    data object Mine : PinFilter

    data class Episode(
        val key: String,
    ) : PinFilter

    data class Thread(
        val key: String,
    ) : PinFilter
}

/** Build once per selector emission. The selector supplies acquisition order, oldest first. */
@Immutable
internal class BoardState(
    acquired: List<HeldPin>,
) {
    val newest: ImmutableList<HeldPin> = acquired.visiblePins()
    private val index = newest.associateBy { it.key }.toPersistentMap()

    operator fun get(key: String): HeldPin? = index[key]

    fun filter(filter: PinFilter): ImmutableList<HeldPin> =
        when (filter) {
            PinFilter.All -> newest
            PinFilter.Mine -> newest.filter { it.player }.toPersistentList()
            is PinFilter.Episode -> newest.filter { it.source.episode == filter.key }.toPersistentList()
            is PinFilter.Thread -> newest.filter { it.source.thread == filter.key }.toPersistentList()
        }
}

private fun List<HeldPin>.visiblePins(): ImmutableList<HeldPin> {
    val storySources = filterNot { it.player }.mapTo(hashSetOf()) { it.source.origin() }
    return asReversed()
        .filterNot { it.player && it.source.origin() in storySources }
        .distinctBy { it.key }
        .toPersistentList()
}
