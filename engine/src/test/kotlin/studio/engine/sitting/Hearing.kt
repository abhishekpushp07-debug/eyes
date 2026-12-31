package studio.engine.sitting

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import studio.kernel.ContactId
import studio.script.model.ir.ClaimId
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.story.Sitting
import studio.script.model.story.Sitting.MoveKind
import kotlin.test.assertNotNull

/** What every question here may be about. The last sentence is only said when an outcome says it. */
internal val closed = ClaimId("closed")
internal val nobody = ClaimId("nobody")
internal val home = ClaimId("home")
private val claims = mapOf(closed to "closed at six", nobody to "Nobody came", home to "at home")

internal fun move(kind: MoveKind): Sitting.Move = Sitting.Move(line(ANY), kind)

/** One question of the hearing, with the writer's notes for it. */
internal data class Round(
    val move: Sitting.Move,
    val options: List<OptionDef>,
    val note: Map<String, JsonPrimitive> = emptyMap(),
    val resolution: Resolution = Resolution.COMMIT,
    val next: Op.Say = says(chair, "Go on."),
) {
    private val tool =
        move.kind
            .takeIf { it == MoveKind.EXHIBIT || it == MoveKind.CHAIN }
            ?.name
            ?.lowercase()
    private val present = if (tool == null) Presentation.CARD else Presentation.TOOL

    fun ask(): InteractionDef = InteractionDef(present, tool, resolution, "Which?", null, options)
}

/** Nell has said two things. Then come the questions, and after each its next line. */
@Suppress("LongParameterList")
internal fun hearing(
    vararg rounds: Round,
    before: List<Op> = emptyList(),
    floor: ContactId? = null,
    /** Has the floor from the last line before the questions on. Its row stands first, as no writer has to keep an order. */
    later: ContactId? = null,
    showActions: Boolean = true,
    tables: Map<String, JsonObject> = emptyMap(),
    seat: (Sitting.Seat) -> Sitting.Seat = { it },
): Room {
    val opening =
        listOf(
            enter(desk),
            Op.Sys(SysEvent("event", mapOf("text" to "All rise")), at("10:00")),
            says(nell, "I closed at six.", "10:01"),
            says(nell, "Nobody came.", "10:02"),
        ) + before
    val ops =
        opening + rounds.withIndex().flatMap { (ask, round) -> listOf(Op.Ask(ask), round.next) } + Op.Lock("End", true)
    val moves = rounds.mapIndexed { ask, round -> round.move.copy(at = line(ops.indexOf(Op.Ask(ask)))) }
    val notes =
        rounds.withIndex().associate { (ask, round) ->
            "choice.${ops.indexOf(Op.Ask(ask))}" to
                JsonObject(claimNotes + round.note)
        }
    val plain = sitting(OPENING, ops.lastIndex, moves)
    val sitting =
        plain.copy(
            seats = plain.seats.map(seat),
            floors =
                listOfNotNull(
                    later?.let { Sitting.Floor(line(opening.lastIndex), it) },
                    floor?.let { Sitting.Floor(line(OPENING), it) },
                ),
        )
    val asked = rounds.map { it.ask() }
    return Room(ops, asked, notes + tables, sittings = mapOf("first" to sitting), showActions = showActions)
}

/** Every mark on the record, with its number. */
internal fun Room.marks(revealed: Int = world.seq): List<String> =
    assertNotNull(view(revealed))
        .record.lines
        .filter { it.mark != null }
        .map { "${it.mark}|${it.text}" }

/** The writer's notes under a question that asks about all three. */
internal val claimNotes: JsonObject =
    buildJsonObject {
        putJsonArray("claim") {
            for ((claim, words) in claims) {
                addJsonObject {
                    put("id", claim.value)
                    put("from", "message(nell, 10:01, \"$words\")")
                }
            }
        }
    }

private const val ANY = 0
private const val OPENING = 1
