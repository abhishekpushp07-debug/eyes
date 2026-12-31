package studio.script.compiler.check

import studio.kernel.AssetId
import studio.kernel.PhoneId
import studio.script.compiler.bind.assets
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.bind.paper
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.resolve.Context
import studio.script.model.ir.Body
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable

/** Which lines of a season show a picture, and on which phone. It lies on the phone on the evening that sends it or has a `[[photo]]` for it. */
internal class Pictures(
    private val input: SeasonInput,
) {
    sealed interface Shown {
        /** In the gallery before the episode begins. */
        data object Always : Shown

        /** Somebody showed it, and at the question it is not there: how it [comes]. */
        open class Missing(
            val comes: String,
        ) : Shown

        /** It lies on the phones [there], and the question is asked while he holds [here]. */
        class Away(
            val there: Set<PhoneId>,
            val here: PhoneId,
        ) : Missing("only on '${there.joinToString("' and '")}', and he holds '$here'")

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
        val held = hand(question)
        val (rows, over) = rows(question, asset)
        // A film and a voice note stay in their old chat. Of a picture only its words do.
        val (near, far) = target.seen(asset).partition { it.episode == episode || !isPicture(it) }
        // Tonight he sees what the phone in his hand has. What lies on another phone is in nobody's hand.
        val spots = near.map { it to phone(it) } + rows.map { row -> row.after?.let { Spot(episode, it) } to row.phone }
        val (here, there) = spots.partition { (_, phone) -> isIn(held, phone) }
        return when {
            here.any { (spot, _) -> spot == null } -> Shown.Always
            here.isNotEmpty() -> Shown.At(here.mapNotNullTo(mutableSetOf()) { it.first })
            target.isOwnFilm(episode, asset) -> null
            held != null && there.isNotEmpty() -> Shown.Away(there.mapNotNullTo(mutableSetOf()) { it.second }, held)
            over.isNotEmpty() -> Shown.Missing(OVER)
            else -> target.nowhere(asset, far)
        }
    }

    /** What names no phone lies on every one. */
    private fun isIn(
        held: PhoneId?,
        phone: PhoneId?,
    ) = held == null || phone == null || phone == held

    /** Tonight's own file declares each place he can point at. What stands about a picture he hands in on its own page. */
    private fun Target.nowhere(
        asset: AssetId,
        far: List<Spot>,
    ): Shown? =
        when {
            this is Target.Hotspot -> null

            far.isNotEmpty() ||
                input.episodes.indices.any {
                    photos(
                        it,
                        asset,
                    ).isNotEmpty()
                }
            -> Shown.Missing(ELSEWHERE)

            else -> Shown.Missing(NOWHERE).takeIf { this is DetailTarget }
        }

    /** Null in a title that is one phone. */
    private fun hand(at: Spot): PhoneId? =
        input.source.phones
            ?.turnAt(tree(at.episode).story, line(at).line)
            ?.device
            ?.id

    /** The phone on which the message at this place comes. Null for what lies on every phone. */
    private fun phone(at: Spot): PhoneId? {
        val chat = (input.tree.resolved.contexts[line(at)] as? Context.InThread)?.id ?: return null
        val phones = input.source.phones ?: return null
        return phones.devices.map { it.id }.firstOrNull { chat in phones.conversations(it) }
    }

    private fun line(at: Spot) = input.episodes[at.episode].sources.refs[at.pc]

    /** The answer points at something in a picture that lies on another phone and in no file. */
    fun away(
        at: Spot,
        target: Target,
    ): Shown.Away? {
        val asset = target.picture()?.takeIf { paper(it) == null } ?: return null
        return of(at, target, asset) as? Shown.Away
    }

    val files by lazy {
        input.source
            .fileDeclarations()
            .getOrNull()
            ?.byId
            .orEmpty()
    }

    /** The file whose page is this picture. */
    fun paper(asset: AssetId): String? =
        files.values
            .firstOrNull { it.id == asset || (it.link.key == "image" && it.link.value == asset.value) }
            ?.id
            ?.value

    /** In a table tonight's own file declares each film that he sees. An answer only asks. */
    private fun Target.isOwnFilm(
        episode: Int,
        asset: AssetId,
    ): Boolean {
        if (this is Target.Hotspot || this is DetailTarget) return false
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

    /** The card of a clue shows its picture too, and a chat its film. Neither has a page for what stands about it. */
    private fun Target.seen(asset: AssetId): List<Spot> {
        val sent = input.episodes.indices.flatMap { sent(it, asset.value) }
        return if (this is DetailTarget) sent.filter { op(it) is Op.Say && isPicture(it) } else sent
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

    private fun bound(index: Int) = tree(index).bindings.overrides

    private fun tree(index: Int) =
        input.episodes[index]
            .pack.header.episode
            .let { number -> input.tree.episodes.first { it.number == number } }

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

/** The picture or film that is asked about itself. What lies in a file is found by its file. */
private fun Target.picture(): AssetId? =
    paper().takeIf {
        this !is Target.File && this !is Target.Line &&
            this !is LogRowTarget
    }

/** A comparison shows its own two pictures. */
internal fun InteractionDef.brings(target: Target) = tool == COMPARE && target is Target.Hotspot

private const val COMPARE = "compare"

internal fun LoweredEpisode.spots(
    index: Int,
    brings: (Int, Op) -> Boolean,
): Set<Spot> =
    pack.ops.indices
        .filter { brings(it, pack.ops[it]) }
        .mapTo(mutableSetOf()) { Spot(index, it) }
