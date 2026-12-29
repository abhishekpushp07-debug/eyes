package studio.sim

import org.junit.Test
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.Fold
import studio.kernel.PinId
import studio.kernel.Rng
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Small made-up episodes with every shape a road can take, each compared with a search of all its states. */
internal class RoadSearchTest {
    private val title = LocalSimulation.mini.title
    private val base = LocalSimulation.mini.episodes.first()

    @Test
    fun findsTheFewestInputsToEveryInstructionAndAnswerOrNone() {
        var roads = NONE
        var dead = NONE
        for (seed in NONE until PACKS) {
            val pack = Draft(Rng(seed.toLong())).random()
            val start = Vm.run(pack, World.start(title, pack))
            val all = AllRoads(pack, null, start)
            for (pc in pack.ops.indices) {
                val road = RoadSearch(pack, null, RoadGoal(setOf(pc))).from(start)
                assertEquals(all.ops[pc], road?.size, "Pack $seed, instruction $pc")
                if (road == null) dead++ else roads++
            }
            for ((question, def) in pack.interactions.withIndex()) {
                val ask = setOf(pack.ops.indexOf(Op.Ask(question)))
                for (option in def.options.indices) {
                    val answer = OptionKey(question, option)
                    val road = RoadSearch(pack, null, RoadGoal(ask, answer)).from(start)
                    assertEquals(all.answers[answer], road?.size, "Pack $seed, answer $answer")
                }
            }
        }
        System.out.appendLine("Road search: $PACKS packs, $roads roads, $dead instructions without one")
        assertTrue(roads > PACKS && dead > PACKS)
    }

    @Test
    fun aWideEpisodeIsCrossedInTime() {
        for (paired in listOf(true, false)) {
            val pack = Draft(Rng(SEED)).wide(paired)
            val start = Vm.run(pack, World.start(title, pack))
            val begin = System.nanoTime()
            val road = assertNotNull(RoadSearch(pack, null, RoadGoal(setOf(pack.ops.lastIndex.dec()))).from(start))
            val millis = (System.nanoTime() - begin) / MILLION
            System.out.appendLine("Road search: ${pack.ops.size} instructions, ${road.size} inputs, $millis ms")
            assertEquals(WIDE + WIDE * ROUNDS, road.size)
            assertTrue(millis < LIMIT_MS, "$millis ms")
        }
    }

    private inner class Draft(
        private var rng: Rng,
    ) {
        private val me =
            title.cast.contacts
                .first { it.kind == ContactKind.ME }
                .id
        private val other =
            title.cast.contacts
                .first { it.kind != ContactKind.ME }
                .id
        private val enter = base.ops.first { it is Op.Enter && it.context is OpContext.InThread } as Op.Enter
        private val thread = (enter.context as OpContext.InThread).id
        private val pins = List(FEW) { PinDef(PinId("K0$it"), "Key $it", "A key") }
        private val ops = mutableListOf<Op>(enter)
        private val questions = mutableListOf<InteractionDef>()

        fun random(): EpisodePack {
            body(DEPTH)
            return finish()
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
                    { ops += Op.Grant(pins[draw(FEW)].id) },
                    { ask(answers(), if (coin()) Resolution.RETRY else Resolution.COMMIT) },
                    { ask(answers(), Resolution.OPTIONAL) },
                    { evidence() },
                    { branch(depth) },
                    { branch(depth) },
                )
            repeat(draw(LENGTH).inc()) { one[draw(one.size)]() }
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
                OptionDef("Answer", result = result, flags = flags)
            }

        private fun evidence() {
            val pin = Target.Pin(pins[draw(FEW)].id)
            val line = Target.Message(thread, Fold.normalize("line ${draw(ops.size)}."))
            val target = if (coin()) pin else line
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
            ops.add(Op.Say(from, Body.Text("line ${ops.size}.")))
        }

        private fun guard(
            raw: String,
            body: () -> Unit,
        ) {
            val at = ops.size
            ops.add(Op.Jump(at))
            body()
            ops[at] = Op.JumpUnless(checkNotNull(FlagExpr.parse(raw).getOrNull()), ops.size)
        }
    }

    private companion object {
        const val PACKS = 150
        const val DEPTH = 2
        const val LENGTH = 4
        const val NONE = 0
        const val HALF = 2
        const val SEED = 1L
        const val FEW = 3
        const val WIDE = 20
        const val ROUNDS = 5
        const val LIMIT_MS = 2_000L
        const val MILLION = 1_000_000L
    }
}
