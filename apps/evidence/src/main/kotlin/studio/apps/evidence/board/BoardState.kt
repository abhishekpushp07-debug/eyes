package studio.apps.evidence.board

import studio.script.model.ir.AssetRef
import java.util.Collections

/** A visible source can be a bubble, a file line, or an info row. No answer metadata crosses here. */
private data class Origin(
    val episode: String,
    val thread: String?,
    val key: String,
)

private fun PinSource.origin(): Origin = Origin(episode, thread, key)

internal data class PinSource(
    val key: String,
    val label: String,
    val thread: String?,
    val episode: String,
    val thumbnail: AssetRef? = null,
)

internal data class HeldPin(
    val key: String,
    val title: String,
    val description: String,
    val source: PinSource,
    val player: Boolean,
)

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
internal class BoardState(
    acquired: List<HeldPin>,
) {
    private val storySources = acquired.filterNot { it.player }.mapTo(hashSetOf()) { it.source.origin() }
    val newest: List<HeldPin> =
        Collections.unmodifiableList(
            acquired
                .asReversed()
                .filterNot { it.player && it.source.origin() in storySources }
                .distinctBy { it.key },
        )
    private val index = newest.associateBy { it.key }

    operator fun get(key: String): HeldPin? = index[key]

    fun filter(filter: PinFilter): List<HeldPin> =
        when (filter) {
            PinFilter.All -> newest
            PinFilter.Mine -> newest.filter { it.player }
            is PinFilter.Episode -> newest.filter { it.source.episode == filter.key }
            is PinFilter.Thread -> newest.filter { it.source.thread == filter.key }
        }
}
