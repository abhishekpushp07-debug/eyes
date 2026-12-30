package studio.script.compiler.check

import studio.kernel.AssetId
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import studio.script.model.story.names

/** Which lines of a season show a picture. It lies on the phone on the evening that sends it or has a `[[photo]]` for it. */
internal class Pictures(
    private val input: SeasonInput,
) {
    sealed interface Shown {
        /** In the gallery before the episode begins. */
        data object Always : Shown

        /** Somebody showed it, and at the question it is not there: how it [comes]. */
        class Missing(
            val comes: String,
        ) : Shown

        class At(
            val spots: Set<Spot>,
        ) : Shown
    }

    /** Null when nobody shows it, or something of this evening that is no message and no gallery. */
    fun of(
        question: Spot,
        asset: AssetId,
    ): Shown? {
        val episode = question.episode
        val (rows, over) = rows(question, asset)
        val sent = input.episodes.indices.flatMap { sent(it, asset.value) }
        // A film and a voice note stay in their old chat. Of a picture only its words do.
        val (near, far) = sent.partition { it.episode == episode || !isPicture(it) }
        val spots = near + rows.mapNotNull { row -> row.after?.let { Spot(episode, it) } }
        return when {
            rows.any { it.after == null } -> Shown.Always

            spots.isNotEmpty() -> Shown.At(spots.toSet())

            input.episodes[episode].pack.names(asset) -> null

            over.isNotEmpty() -> Shown.Missing(OVER)

            far.isNotEmpty() ||
                input.episodes.indices.any {
                    photos(
                        it,
                        asset,
                    ).isNotEmpty()
                }
            -> Shown.Missing(ELSEWHERE)

            else -> null
        }
    }

    /** The rows of the evening that asks, and those that the phone has forgotten when the question comes. */
    private fun rows(
        question: Spot,
        asset: AssetId,
    ): Pair<List<Photo>, List<Photo>> {
        val pack = input.episodes[question.episode].pack
        val now =
            pack.ops
                .take(question.pc)
                .lastOrNull { it.clock != null }
                ?.clock
        val table = PhotoTable.TABLE.of(pack)
        return photos(question.episode, asset).partition { table?.shelf(it, now) != PhotoTable.Shelf.Gone }
    }

    private fun photos(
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
        private const val ELSEWHERE = "only in another episode, write its [[photo]] in this one too"
        private const val OVER = "no more, its days among the deleted ones are over by then"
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
