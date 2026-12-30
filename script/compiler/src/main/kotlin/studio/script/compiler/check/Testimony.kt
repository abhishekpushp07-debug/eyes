package studio.script.compiler.check

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.asItStands
import studio.script.model.ir.words
import studio.script.model.story.RoomSpeech
import studio.script.model.story.RoomSpeeches
import studio.script.model.story.Sitting
import studio.script.model.story.place
import studio.script.model.story.places

/** What is said in a sitting, with the ears of the clerk of the engine. */
internal class Testimony(
    private val ground: SittingGround,
    private val sitting: Sitting,
) {
    private val pack = ground.pack
    private val speeches = RoomSpeeches(ground.cast)
    private val kept = pack.places(sitting)
    private val asked = sitting.moves.map { it.at.pc }

    /** What one line brings about, by itself or after an [option] of the question that stands there. */
    class Stretch(
        val pc: Int,
        val option: Int?,
        val ops: List<Op>,
    )

    class Heard {
        val said = mutableListOf<RoomSpeech>()
        val lost = mutableListOf<String>()
    }

    val stretches: List<Stretch> =
        (sitting.from.pc until sitting.until.pc).flatMap { pc ->
            val question = (pack.ops[pc] as? Op.Ask)?.let { pack.interactions[it.interaction] }
            question?.options?.mapIndexed { option, def -> Stretch(pc, option, def.outcome) }
                ?: listOf(Stretch(pc, null, listOf(pack.ops[pc])))
        }

    /** Within one answer a speech goes on from line to line. A message ends it. */
    fun hear(stretch: Stretch): Heard {
        val heard = Heard()
        speeches.startAnew()
        for (op in stretch.ops) {
            if (op is Op.Say) speeches.startAnew()
            beats(op).flatMapTo(heard.said) { speeches.hear(it, heard.lost::add) }
        }
        return heard
    }

    /** Where the record takes down a line with these words. Nothing else can carry a claim. */
    fun holding(quote: String): List<Stretch> {
        val words = quote.asItStands()
        return stretches.filter { stretch -> written(stretch).any { words in it.asItStands() } }
    }

    private fun written(stretch: Stretch): List<String> {
        if (pack.place(stretch.pc) !in kept) return emptyList()
        val seated = sitting.seats.map { it.who }
        // What he says in a move is entered as his answer. In any other question it is a message like all others.
        val own = stretch.option?.takeIf { stretch.pc !in asked }?.let { answer(stretch.pc, it) }
        return hear(stretch).said.filter { it.who in seated }.map { it.words } +
            stretch.ops.flatMap(::shown) + listOfNotNull(own)
    }

    private fun answer(
        pc: Int,
        option: Int,
    ): String? = pack.interactions[(pack.ops[pc] as Op.Ask).interaction].options[option].say

    /** A message as it stands in its chat, also after somebody changed it. What a voice note says stands nowhere. */
    private fun shown(op: Op): List<String> =
        when (op) {
            is Op.Say -> {
                val body = op.body
                listOf(if (body is Body.Media) Body.Media(body.kind, caption = body.caption).words() else body.words())
            }

            is Op.Sys -> {
                op.event.fields.values
                    .toList()
            }

            else -> {
                emptyList()
            }
        }

    private fun beats(op: Op): List<String> =
        when (op) {
            is Op.Narrate -> op.beats
            is Op.Scene -> op.beats
            else -> emptyList()
        }
}

/** The words that each claim of a question stands on, read as the engine reads them. */
internal fun EpisodePack.claims(ask: Int): Map<String, String> {
    val rows = direction["choice.$ask"]?.get("claim") as? JsonArray ?: return emptyMap()
    return rows
        .mapNotNull { row ->
            val fields = row as? JsonObject
            val id = (fields?.get("id") as? JsonPrimitive)?.content
            val from = (fields?.get("from") as? JsonPrimitive)?.content.orEmpty()
            id?.to(from.substringAfter('"', "").substringBeforeLast('"'))
        }.toMap()
}
