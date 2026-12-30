package studio.script.compiler.check

import studio.kernel.AssetId
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.story.PhotoTable
import studio.script.model.story.names

/** Which lines of a season show a picture. It lies on the phone on the evening that sends it or has a `[[photo]]` for it. */
internal class Pictures(
    private val input: SeasonInput,
) {
    sealed interface Shown {
        /** In the gallery before the episode begins. */
        data object Always : Shown

        /** Only another evening has it, and its gallery is not tonight's. */
        data object Elsewhere : Shown

        class At(
            val spots: Set<Spot>,
        ) : Shown
    }

    /** Null when nobody shows it, or something of this [episode] that is no message and no gallery. */
    fun of(
        episode: Int,
        asset: AssetId,
    ): Shown? {
        val rows = rows(episode, asset)
        val sent = input.episodes.indices.flatMap { sent(it, asset.value) }
        // A film and a voice note stay in their old chat. Of a picture only its words do.
        val (near, far) = sent.partition { it.episode == episode || !isPicture(it) }
        val spots = near + rows.mapNotNull { row -> row.after?.let { Spot(episode, it) } }
        return when {
            rows.any { it.after == null } -> Shown.Always
            spots.isNotEmpty() -> Shown.At(spots.toSet())
            input.episodes[episode].pack.names(asset) -> null
            far.isNotEmpty() || input.episodes.indices.any { rows(it, asset).isNotEmpty() } -> Shown.Elsewhere
            else -> null
        }
    }

    private fun rows(
        episode: Int,
        asset: AssetId,
    ) = PhotoTable.TABLE
        .of(input.episodes[episode].pack)
        ?.photos
        .orEmpty()
        .filter { it.asset == asset }

    private fun sent(
        index: Int,
        asset: String,
    ): Set<Spot> {
        val episode = input.episodes[index]
        val shown =
            input.tree.episodes
                .first { it.number == episode.pack.header.episode }
                .bindings.overrides
        return episode.spots(index) { pc, _ ->
            val ref = episode.sources.refs[pc]
            asset in shown.art[ref]?.assets.orEmpty() || shown.pins[ref]?.card == asset
        }
    }

    private fun isPicture(spot: Spot): Boolean {
        val body = (input.episodes[spot.episode].pack.ops[spot.pc] as? Op.Say)?.body as? Body.Media
        return body == null || body.kind in STILLS
    }

    companion object {
        const val ELSEWHERE = "only in another episode, write its [[photo]] in this one too"
        private val STILLS = setOf("photo", "screenshot", "scan")
    }
}

internal fun LoweredEpisode.spots(
    index: Int,
    brings: (Int, Op) -> Boolean,
): Set<Spot> =
    pack.ops.indices
        .filter { brings(it, pack.ops[it]) }
        .mapTo(mutableSetOf()) { Spot(index, it) }
