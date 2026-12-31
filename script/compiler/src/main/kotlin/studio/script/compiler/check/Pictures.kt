package studio.script.compiler.check

import studio.kernel.AssetId
import studio.script.compiler.bind.assets
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Body
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable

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

    /** The picture or film [asset] of [target]. Null when it belongs to a room, a film or the question itself. */
    fun of(
        question: Spot,
        target: Target,
        asset: AssetId,
    ): Shown? {
        val episode = question.episode
        val (rows, over) = rows(question, asset)
        val sent = target.seen(asset)
        // A film and a voice note stay in their old chat. Of a picture only its words do.
        val (near, far) = sent.partition { it.episode == episode || !isPicture(it) }
        val spots = near + rows.mapNotNull { row -> row.after?.let { Spot(episode, it) } }
        return when {
            rows.any { it.after == null } -> Shown.Always

            spots.isNotEmpty() -> Shown.At(spots.toSet())

            target.declared(episode, asset) -> null

            over.isNotEmpty() -> Shown.Missing(OVER)

            far.isNotEmpty() || input.episodes.indices.any { hangs(it, asset) } -> Shown.Missing(ELSEWHERE)

            // What stands about a picture he hands in on its own page. A film and a room have none for their pictures.
            else -> Shown.Missing(NOWHERE).takeIf { target is DetailTarget }
        }
    }

    private fun hangs(
        episode: Int,
        asset: AssetId,
    ) = photos(episode, asset).isNotEmpty()

    /** Tonight's own file declares each place he can point at, and in a table each film that he sees. An answer only asks. */
    private fun Target.declared(
        episode: Int,
        asset: AssetId,
    ): Boolean {
        if (this is Target.Hotspot || this is DetailTarget) return this is Target.Hotspot
        val named = bound(episode).file?.assets().orEmpty()
        return named.any { it.id == asset.value && it.kind == FILM && !it.answer }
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

    /** The card of a clue shows its picture too, and has no page for what stands about it. */
    private fun Target.seen(asset: AssetId): List<Spot> {
        val sent = input.episodes.indices.flatMap { sent(it, asset.value) }
        return if (this is DetailTarget) sent.filter { op(it) is Op.Say } else sent
    }

    private fun sent(
        index: Int,
        asset: String,
    ): Set<Spot> {
        val episode = input.episodes[index]
        val shown = bound(index)
        return episode.spots(index) { pc, _ ->
            val ref = episode.sources.refs[pc]
            asset in shown.art[ref]?.assets.orEmpty() || shown.pins[ref]?.card == asset
        }
    }

    private fun bound(index: Int) =
        input.episodes[index].pack.header.episode.let { number ->
            input.tree.episodes
                .first { it.number == number }
                .bindings.overrides
        }

    private fun isPicture(spot: Spot): Boolean {
        val body = (op(spot) as? Op.Say)?.body as? Body.Media
        return body == null || body.kind in STILLS
    }

    private fun op(spot: Spot) = input.episodes[spot.episode].pack.ops[spot.pc]

    companion object {
        private const val ELSEWHERE = "only in another episode, write its [[photo]] in this one too"
        private const val NOWHERE = "on no page that he can open, write its [[photo]]"
        private const val FILM = "clip"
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
