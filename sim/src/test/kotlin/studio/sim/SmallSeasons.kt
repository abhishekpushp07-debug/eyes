package studio.sim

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
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack

/** Seasons of two short evenings, drawn in no sensible order: what no writer would write, the engine has to play too. */
internal object SmallSeasons {
    val FLAGS = listOf("A", "B", "C", "D").map(::FlagId)
    val PINS = listOf("P1", "P2").map(::PinId)
    val player = ContactId("me")
    private val other = ContactId("one")

    /** With these he answers a question that wants to see something. He has them from the start. */
    private val shown = List(MOST) { PinId("E$it") }
    private val end = Op.Lock("End", true)
    private val scene = Op.Enter(OpContext.InScene)
    private val manifest = TitleManifest(TitleId("small"), "Small", ONE, ONE, seasons = emptyList(), apps = emptyList())
    private val people = listOf(Contact(player, "Me", kind = ContactKind.ME), Contact(other, "One"))
    val title =
        TitlePack(
            manifest,
            Cast(people, emptyList()),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
        )

    /** The evening before: it lays into his hands what he can show. */
    val before = pack(ONE, listOf(scene) + shown.map { Op.Grant(it, GrantMode.AUTO) } + end)

    /** What such a season may have. [again]: a clue comes at several places. [proofs]: he is asked to show something. */
    data class Kind(
        val again: Boolean,
        val proofs: Boolean,
    )

    fun draw(
        rng: Rng,
        kind: Kind,
    ): List<EpisodePack> = Dice(rng).let { dice -> List(PAIR) { Draw(dice, kind, it.inc()).evening() } }

    private fun pack(
        episode: Int,
        ops: List<Op>,
        questions: List<InteractionDef> = emptyList(),
        direction: Map<String, JsonObject> = emptyMap(),
    ) = EpisodePack(
        PackHeader(manifest.id, SeasonId("s1"), episode, "Small", StoryDate(YEAR, ONE, ONE), "Small"),
        ops,
        questions,
        pins = (PINS + shown).map { PinDef(it, "T$it", "D$it") },
        direction = direction,
    )

    private class Dice(
        private var rng: Rng,
    ) {
        fun below(bound: Int): Int = rng.nextInt(bound).let { (value, next) -> value.also { rng = next } }

        fun <T> of(items: List<T>): T = items[below(items.size)]

        fun coin(): Boolean = below(PAIR) == NONE
    }

    /** Two or three flat branches, one or two questions of every kind, clues that come or lie there. */
    private class Draw(
        private val dice: Dice,
        private val kind: Kind,
        private val episode: Int,
    ) {
        private val ops = mutableListOf<Op>(scene)
        private val questions = mutableListOf<InteractionDef>()
        private val direction = mutableMapOf<String, JsonObject>()

        fun evening(): EpisodePack {
            repeat(PARTS) { if (dice.coin()) line() else branch() }
            ops += end
            return pack(episode, ops.toList(), questions.mapIndexed(::closing), direction)
        }

        /** Some that he may leave lying are gone at a later line. */
        private fun closing(
            index: Int,
            asked: InteractionDef,
        ): InteractionDef {
            if (asked.resolve != Resolution.OPTIONAL && asked.resolve != Resolution.PATIENCE) return asked
            val at = ops.indexOf(Op.Ask(index))
            val until = (at + ONE + dice.below(ops.size - at)).takeIf { it < ops.size }
            return asked.run { InteractionDef(present, tool, resolve, prompt, anchor, options, until) }
        }

        private fun branch() {
            val flags = FLAGS.filter { dice.coin() }.ifEmpty { FLAGS.take(ONE) }.take(PAIR)
            val only = FlagExpr(flags.map { FlagExpr.Term(it, dice.coin()) })
            val at = ops.size
            ops += Op.JumpUnless(only, at)
            repeat(ONE + dice.below(PAIR)) { line() }
            ops[at] = Op.JumpUnless(only, ops.size)
        }

        private fun line() {
            when (dice.below(PARTS)) {
                NONE -> ops += Op.Say(other, Body.Text("A line"))
                ONE -> ops += Op.Say(player, Body.Text("His line"))
                PAIR -> clue()
                else -> if (questions.size < PAIR) ask()
            }
        }

        private fun clue() {
            val free = PINS.filter { pin -> kind.again || ops.none { it is Op.Grant && it.pin == pin } }
            if (free.isEmpty()) return
            val mode = dice.of(GrantMode.entries)
            if (mode == GrantMode.MANUAL && dice.coin()) fields("pin", "until" to ops.size + ONE + dice.below(PARTS))
            ops += Op.Grant(dice.of(free), mode)
        }

        private fun ask() {
            val present = if (kind.proofs && dice.coin()) Presentation.PROOF else Presentation.CARD
            val options = List(PAIR + dice.below(PAIR)) { option(it, present) }
            if (dice.coin()) {
                val late = dice.below(MOST).takeIf { it != NONE }?.let { "onTimeout" to dice.below(options.size) }
                fields("choice", "deadline" to MINUTE, late)
            }
            ops += Op.Ask(questions.size)
            questions += InteractionDef(present, null, dice.of(Resolution.entries), "Which?", null, options)
        }

        private fun option(
            number: Int,
            present: Presentation,
        ): OptionDef {
            val result = if (number == NONE) ChoiceResult.RIGHT else dice.of(ChoiceResult.entries)
            val flags = FLAGS.filter { dice.below(FLAGS.size) == NONE }
            val pins = if (present == Presentation.PROOF) listOf(shown[number]) else emptyList()
            return OptionDef("Option $number", result = result, flags = flags, pins = pins)
        }

        private fun fields(
            about: String,
            vararg says: Pair<String, Int>?,
        ) {
            direction["$about.${ops.size}"] =
                JsonObject(says.filterNotNull().associate { it.first to JsonPrimitive(it.second) })
        }
    }
}

private const val YEAR = 2030
private const val NONE = 0
private const val ONE = 1
private const val PAIR = 2
private const val MOST = 3
private const val PARTS = 5
private const val MINUTE = 60
