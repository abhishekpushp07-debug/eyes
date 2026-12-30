package studio.script.compiler.check

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.Rng
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

/** What the tests of the roads are drawn from: evenings with flat branches and every kind of question. */
internal object RoadDraws {
    val end: Op = Op.Lock("End", true)
    val FLAGS: List<FlagId> = listOf("A", "B", "C", "D").map(::FlagId)
    val PINS: List<PinId> = listOf("P1", "P2").map(::PinId)
    private const val YEAR = 2030
    private const val NONE = 0
    private const val FIRST = 1
    private const val PAIR = 2
    private const val PARTS = 5
    private const val LINES = 5

    val player: ContactId = ContactId("me")
    private val other = ContactId("one")

    class Dice(
        private var rng: Rng,
    ) {
        fun below(bound: Int): Int = rng.nextInt(bound).let { (value, next) -> value.also { rng = next } }

        fun <T> of(items: List<T>): T = items[below(items.size)]
    }

    fun pack(
        episode: Int,
        ops: List<Op>,
        questions: List<InteractionDef>,
        direction: Map<String, JsonObject> = emptyMap(),
        tables: Map<String, JsonObject> = emptyMap(),
    ) = EpisodePack(
        PackHeader(TitleId("small"), SeasonId("s1"), episode, "Small", StoryDate(YEAR, FIRST, FIRST), "Small"),
        ops,
        questions,
        direction = direction,
        tables = tables,
    )

    /** Two or three flat branches, one or two questions of every kind, pins that come or lie there, in no sensible order. */
    class Draw(
        private val dice: Dice,
        private val episode: Int,
    ) {
        private val ops = mutableListOf<Op>(Op.Enter(OpContext.InScene))
        private val questions = mutableListOf<InteractionDef>()
        private val direction = mutableMapOf<String, JsonObject>()

        fun season(): EpisodePack {
            repeat(PARTS) {
                if (dice.below(PAIR) == NONE) line() else branch()
            }
            ops.add(end)
            val closing =
                questions.map {
                    with(
                        it,
                    ) { InteractionDef(present, tool, resolve, prompt, anchor, options, until(it)) }
                }
            return pack(episode, ops.toList(), closing, direction)
        }

        private fun until(def: InteractionDef): Int? {
            if (def.resolve != Resolution.OPTIONAL && def.resolve != Resolution.PATIENCE) return null
            val at = ops.indexOfFirst { it is Op.Ask && questions[it.interaction] === def }
            return (at + FIRST + dice.below(ops.size - at)).takeIf { it < ops.size }
        }

        private fun branch() {
            val flags = FLAGS.filter { dice.below(PAIR) == NONE }.ifEmpty { FLAGS.take(FIRST) }.take(PAIR)
            val expr = FlagExpr(flags.map { FlagExpr.Term(it, dice.below(PAIR) == NONE) })
            val at = ops.size
            ops.add(Op.JumpUnless(expr, at))
            repeat(FIRST + dice.below(PAIR)) { line() }
            ops[at] = Op.JumpUnless(expr, ops.size)
        }

        private fun line() {
            when (dice.below(LINES)) {
                NONE -> ops.add(Op.Say(other, Body.Text("A line")))
                FIRST -> ops.add(Op.Say(player, Body.Text("His line")))
                PAIR -> grant()
                else -> ask()
            }
        }

        private fun grant() {
            val mode = dice.of(GrantMode.entries)
            if (mode == GrantMode.MANUAL && dice.below(PAIR) == NONE) {
                direction["pin.${ops.size}"] =
                    JsonObject(mapOf("until" to JsonPrimitive(ops.size + FIRST + dice.below(PARTS))))
            }
            ops.add(Op.Grant(dice.of(PINS), mode))
        }

        private fun ask() {
            if (questions.size == PAIR) return
            val present = dice.of(listOf(Presentation.CARD, Presentation.PROOF))
            val options =
                List(PAIR + dice.below(PAIR)) { number ->
                    val result = if (number == NONE) ChoiceResult.RIGHT else dice.of(ChoiceResult.entries)
                    val flags = FLAGS.filter { dice.below(FLAGS.size) == NONE }
                    OptionDef("Option $number", result = result, flags = flags)
                }
            ops.add(Op.Ask(questions.size))
            questions.add(InteractionDef(present, null, dice.of(Resolution.entries), "Question", null, options))
        }
    }
}
