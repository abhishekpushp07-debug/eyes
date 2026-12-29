package studio.sim

import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.Fold
import studio.kernel.PinId
import studio.kernel.Rng
import studio.script.model.ContactKind
import studio.script.model.ir.Anchor
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Phrase
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target

/** Small made-up episodes: every shape a road can take, or one shape many times. */
internal class RoadDraft(
    private var rng: Rng,
    private val proofs: Boolean = false,
) {
    private val title = LocalSimulation.mini.title
    private val base = LocalSimulation.mini.episodes.first()
    private val me =
        title.cast.contacts
            .first { it.kind == ContactKind.ME }
            .id
    private val others =
        title.cast.contacts
            .filter { it.kind != ContactKind.ME }
            .map { it.id }
    private val other = others.first()
    private val enter = base.ops.first { it is Op.Enter && it.context is OpContext.InThread } as Op.Enter
    private val thread = (enter.context as OpContext.InThread).id
    private val pins = List(FEW) { PinDef(PinId("K0$it"), "Key $it", "A key") }
    private val ops = mutableListOf<Op>(enter)
    private val questions = mutableListOf<InteractionDef>()

    fun random(): EpisodePack {
        body(DEPTH)
        val asked = questions.indices.associateWith { ops.indexOf(Op.Ask(it)) }
        for ((index, pc) in asked) questions[index] = closing(questions[index], pc.inc())
        return finish()
    }

    /** What may wait closes somewhere behind it, or never. */
    private fun closing(
        question: InteractionDef,
        next: Int,
    ): InteractionDef {
        if (question.resolve !in setOf(Resolution.OPTIONAL, Resolution.PATIENCE) || coin()) return question
        val until = next + draw((ops.size - next).inc())
        return question.run { InteractionDef(present, tool, resolve, prompt, anchor, options, until) }
    }

    /** Many flags set first and all of them read late, before a line that needs half of them. */
    fun wide(paired: Boolean): EpisodePack {
        repeat(WIDE) { ask(listOf(OptionDef("Yes", flags = listOf(FlagId("F$it"))), OptionDef("No"))) }
        repeat(ROUNDS) {
            val set = List(WIDE) { "F$it" }
            val order = if (paired) set.flatMap { listOf(it, "-$it") } else set + set.map { "-$it" }
            order.forEach { guard(it) { say(me) } }
        }
        guard((NONE until WIDE step HALF).joinToString("+") { "F$it" }) { say(other) }
        return finish()
    }

    fun dead(count: Int): EpisodePack {
        repeat(count) { ask(yes("E$it")) }
        repeat(count) { guard("E$it") { ask(yes("F")) } }
        guard("F") { guard("-F") { say(other) } }
        return finish()
    }

    /** Who says yes meets a proof whose pin is nowhere. Before that, a line that asks for yes and no at once. */
    fun trap(): EpisodePack {
        ask(yes("E"))
        guard("E") { guard("-E") { say(other) } }
        ops += Op.Grant(pins.first().id)
        guard("E") { proof(LAST, Resolution.RETRY) }
        return finish()
    }

    fun twice(): EpisodePack {
        pins.forEach { ops += Op.Grant(it.id) }
        proof(LAST, Resolution.RETRY, listOf(FlagId("F")))
        guard("F") { repeat(FEW) { say(me) } }
        say(me)
        proof(LAST, Resolution.RETRY)
        return finish()
    }

    private fun yes(flag: String) = listOf(OptionDef("Yes", flags = listOf(FlagId(flag))), OptionDef("No"))

    /** The pin before the right one is the wrong one, and the third stands on no list. */
    private fun proof(
        right: Int,
        resolve: Resolution,
        flags: List<FlagId> = emptyList(),
        anchor: Anchor? = null,
    ) {
        val wrong = pins[(right + pins.lastIndex) % FEW].id
        val options =
            listOf(
                OptionDef("Right", pins = listOf(pins[right].id), flags = flags),
                OptionDef("Wrong", result = ChoiceResult.WRONG, pins = listOf(wrong)),
            )
        questions.add(InteractionDef(Presentation.PROOF, null, resolve, "Prove it", anchor, options))
        ops.add(Op.Ask(questions.lastIndex))
    }

    private fun finish(): EpisodePack {
        ops.add(Op.Lock("End", true))
        return EpisodePack(base.header, ops, questions, pins = pins)
    }

    private fun draw(bound: Int): Int {
        val (value, next) = rng.nextInt(bound)
        rng = next
        return value
    }

    private fun coin() = draw(HALF) == NONE

    private fun body(depth: Int) {
        val one =
            listOf<() -> Unit>(
                { say(me) },
                { say(other) },
                { say(others.last()) },
                { ops += Op.Grant(pins[draw(FEW)].id) },
                { ask(answers(), if (coin()) Resolution.RETRY else Resolution.COMMIT) },
                { ask(answers(), Resolution.OPTIONAL) },
                { evidence() },
                { branch(depth) },
                { branch(depth) },
            ) + if (proofs) List(FEW) { ::anyProof } else emptyList()
        repeat(draw(LENGTH).inc()) { one[draw(one.size)]() }
    }

    private fun anyProof() {
        val resolve = if (coin()) Resolution.RETRY else Resolution.PATIENCE
        val anchor = Anchor.ByText(thread, "line ${draw(ops.size)}.").takeIf { coin() }
        proof(draw(FEW), resolve, if (coin()) listOf(FlagId("F${draw(FEW)}")) else emptyList(), anchor)
    }

    private fun branch(depth: Int) {
        if (depth == NONE) return
        val flag = "F${draw(FEW)}"
        val other = "F${draw(FEW)}"
        val both = coin()
        guard(if (both || other == flag) flag else "$flag-$other") { body(depth.dec()) }
        if (both) guard("-$flag") { body(depth.dec()) }
    }

    private fun answers() =
        listOf(ChoiceResult.RIGHT, ChoiceResult.WRONG).map { result ->
            val flags = if (coin()) listOf(FlagId("F${draw(FEW)}")) else emptyList()
            OptionDef("Answer", result = result, flags = flags, outcome = if (coin()) listOf(line(draw(ops.size))) else emptyList())
        }

    private fun evidence() {
        val pin = Target.Pin(pins[draw(FEW)].id)
        val line = Target.Message(thread, Fold.normalize("line ${draw(ops.size)}."))
        val target = listOf(pin, line, Phrase(line, "line"), SetOf(setOf(pin, line)), SetOf(setOf(pin, line), 1))[draw(KINDS)]
        val show = OptionDef("Show it", targets = listOf(target), flags = listOf(FlagId("F${draw(FEW)}")))
        val present = Presentation.TOOL
        questions.add(
            InteractionDef(present, "cross", Resolution.COMMIT, "Show", null, listOf(show, OptionDef("Not now"))),
        )
        ops.add(Op.Ask(questions.lastIndex))
    }

    private fun ask(
        options: List<OptionDef>,
        resolve: Resolution = Resolution.COMMIT,
    ) {
        questions.add(InteractionDef(Presentation.CARD, null, resolve, "Ask", null, options))
        ops.add(Op.Ask(questions.lastIndex))
    }

    private fun say(from: ContactId) {
        ops.add(line(ops.size, from))
    }

    private fun line(
        number: Int,
        from: ContactId = others[draw(others.size)],
    ) = Op.Say(from, Body.Text("line $number."))

    private fun guard(
        raw: String,
        body: () -> Unit,
    ) {
        val at = ops.size
        ops.add(Op.Jump(at))
        body()
        ops[at] = Op.JumpUnless(checkNotNull(FlagExpr.parse(raw).getOrNull()), ops.size)
    }

    companion object {
        const val WIDE = 20
        const val ROUNDS = 5
        private const val DEPTH = 2
        private const val LENGTH = 4
        private const val NONE = 0
        private const val HALF = 2
        private const val FEW = 3
        private const val KINDS = 5

        /** The question that [twice] asks at the end. */
        const val LAST = 1
    }
}
