package studio.sim

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import studio.engine.director.RevealedWorld
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ContactId
import studio.script.model.ir.Body
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.ir.asItStands
import studio.script.model.story.RoomSpeeches
import studio.script.model.story.Sitting
import studio.script.model.story.Sittings
import studio.script.model.story.places
import studio.script.model.story.question

/**
 * The one table of a sitting that takes his papers now, and the sentences on the record that they can be laid against. These are
 * the rules of the room, `SittingReader.tender`: the machine alone would take a paper from him that he has no way to lay down.
 */
internal class RoomTable private constructor(
    val ask: Int,
    val voices: Int,
    val claims: List<ClaimId>,
) {
    companion object {
        /**
         * The question that waits comes before a table that lies open beside it, and that one is his while he has the floor or
         * is asked something. Null when he can lay nothing down.
         */
        fun open(
            pack: EpisodePack,
            world: World,
        ): RoomTable? {
            val sitting = pack.sitting(world) ?: return null
            val waits = world.pending.interaction
            val beside =
                world.pending.optional
                    .filter { waits == null || pack.isTool(it) }
                    .take(ONE)
            val moves = sitting.moves.associateBy(pack::question)
            val ask = (listOfNotNull(waits) + beside).firstOrNull { pack.isTool(it) && it in moves } ?: return null
            val move = moves.getValue(ask).takeIf { it.kind in PAPERS } ?: return null
            val floor =
                sitting.floors
                    .filter { it.from.pc <= world.cursor.pc }
                    .maxByOrNull { it.from.pc }
                    ?.who
            if (waits == null && floor != null && floor != world.player) return null
            return RoomTable(ask, move.voices, pack.claims(ask, pack.said(sitting, world)))
        }

        /**
         * What can be answered by touch to the question [ask]. Null is an answer in words: those stand under the question that he
         * is asked, and a table that lies open beside it has none.
         */
        fun permits(
            pack: EpisodePack,
            world: World,
            ask: Int,
        ): (Target?) -> Boolean {
            val sittings =
                Sittings.TABLE
                    .of(pack)
                    ?.values
                    .orEmpty()
            if (sittings.flatMap { it.papers(pack) }.none { it == ask }) return { true }
            val asked = ask == (world.pending.interaction ?: world.pending.optional.firstOrNull())
            val claims = open(pack, world)?.takeIf { it.ask == ask }?.claims
            return { answer ->
                when (answer) {
                    null, is Target.Pick -> asked
                    is Target.Against -> claims != null && answer.claim in claims
                    else -> claims != null
                }
            }
        }

        /** The sentences that can be laid against by now, at each table that is open or still to come: another road lacks them. */
        fun heard(
            pack: EpisodePack,
            world: World,
        ): Set<Pair<Int, ClaimId>> {
            val sitting = pack.sitting(world) ?: return emptySet()
            val open = with(world.pending) { optional + setOfNotNull(interaction) }
            val left = sitting.papers(pack).filter { it in open || pack.asked(it) >= world.cursor.pc }
            if (left.isEmpty()) return emptySet()
            val said = pack.said(sitting, world)
            return left.flatMapTo(mutableSetOf()) { ask -> pack.claims(ask, said).map { ask to it } }
        }

        private val PAPERS = setOf(Sitting.MoveKind.EXHIBIT, Sitting.MoveKind.CHAIN)
        private const val ONE = 1

        private fun Sitting.papers(pack: EpisodePack): List<Int> =
            moves.filter { it.kind in PAPERS }.mapNotNull(pack::question)

        private fun EpisodePack.asked(ask: Int) = ops.indexOfFirst { it is Op.Ask && it.interaction == ask }

        private fun EpisodePack.isTool(ask: Int) = interactions[ask].present == Presentation.TOOL

        private fun EpisodePack.sitting(world: World): Sitting? =
            Sittings.TABLE
                .of(this)
                ?.values
                ?.firstOrNull { world.cursor.pc in it.from.pc..it.until.pc }

        private fun EpisodePack.claims(
            ask: Int,
            said: List<String>,
        ): List<ClaimId> {
            val written = direction["choice.${asked(ask)}"]
            return (written?.get("claim") as? JsonArray).orEmpty().mapNotNull { row ->
                val words =
                    row
                        .text("from")
                        ?.substringAfter('"')
                        ?.substringBeforeLast('"')
                        ?.asItStands()
                row.text("id")?.takeIf { words == null || said.any { line -> words in line } }?.let(::ClaimId)
            }
        }

        private fun JsonElement.text(key: String): String? =
            ((this as? JsonObject)?.get(key) as? JsonPrimitive)?.contentOrNull

        /** What the clerk has taken down by now: the messages of the sitting, and whatever somebody with a seat has said. */
        private fun EpisodePack.said(
            sitting: Sitting,
            world: World,
        ): List<String> {
            val view = RevealedWorld(world, world.seq, this)
            val rows = places(sitting).flatMap { view.items(it) }.sortedBy { it.seq }
            val seats = sitting.seats.map { it.who }
            val speeches = RoomSpeeches(world.cast)
            return rows
                .dropWhile {
                    !it.isOf(
                        ops[sitting.from.pc],
                    )
                }.flatMap { it.words(speeches, seats) }
                .map { it.asItStands() }
        }

        private fun Item.words(
            speeches: RoomSpeeches,
            seats: List<ContactId>,
        ): List<String> =
            when (this) {
                is Item.Bubble -> listOfNotNull((body as? Body.Text)?.text ?: (body as? Body.Media)?.caption)
                is Item.Narration -> beats.flatMap(speeches::hear).filter { it.who in seats }.map { it.words }
                else -> emptyList()
            }

        private fun Item.isOf(line: Op): Boolean =
            when (line) {
                is Op.Say -> this is Item.Bubble && body == line.body
                is Op.Narrate -> this is Item.Narration && beats == line.beats
                is Op.Scene -> this is Item.Narration && beats == line.beats
                else -> true
            }
    }
}
