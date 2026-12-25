package studio.sim

import org.junit.Test
import studio.engine.query.interactionView
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.testkit.Fixtures
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A proof is an opportunity, not a wall: no piece of evidence is needed to see the end of an episode. */
internal class BareHandsTest {
    private val titles =
        Fixtures
            .repoRoot()
            .resolve("build/titles")
            .listDirectoryEntries()
            .filter { it.resolve("title.pack").isRegularFile() }
            .associate { it.name to checkNotNull(CompiledInputs.read(it).getOrNull()) }

    /** He keeps what the story gives him, saves nothing by hand and is wrong wherever he can be. */
    @Test
    fun aPlayerWhoSavesNothingAndIsAlwaysWrongReachesEveryEnd() {
        assertTrue(titles.size > SINGLE)
        assertEquals(emptyList(), routes { wrongFirst(it, leaves = true) })
    }

    /** The same player, who never leaves a proof as long as he can still show something. */
    @Test
    fun aPlayerWhoShowsEverythingBeforeHeLeavesReachesEveryEnd() {
        assertEquals(emptyList(), routes { wrongFirst(it, leaves = false) })
    }

    /** Whatever he answers and whenever he leaves, right or wrong. */
    @Test
    fun aPlayerWhoSavesNothingReachesEveryEndByAnyRoute() {
        val walls =
            List(ROUTES) { seed ->
                var random = Rng(seed.toLong())
                routes { moves ->
                    val (draw, next) = random.nextInt(moves.size)
                    random = next
                    moves[draw]
                }
            }
        assertEquals(emptyList(), walls.flatten().distinct())
    }

    private fun wrongFirst(
        moves: List<Move<Input>>,
        leaves: Boolean,
    ): Move<Input> {
        val wrong = moves.firstOrNull { it.right == false }
        val leave = moves.firstOrNull { it.kind == MoveKind.DISMISS }
        val first = if (leaves) leave ?: wrong else wrong
        return first ?: moves.firstOrNull { it.right == true } ?: leave ?: moves.first()
    }

    private fun routes(choose: (List<Move<Input>>) -> Move<Input>): List<String> =
        titles.flatMap { (name, data) ->
            var carry = Carry()
            data.episodes.flatMap { pack ->
                val fresh = BareHands(pack, choose).play(World.start(data.title, pack))
                val season = BareHands(pack, choose).play(World.start(data.title, pack, carry))
                season.world.result?.let { carry = it.carry }
                listOf("alone" to fresh, "in its season" to season)
                    .filter { it.second.block != Block.Ended }
                    .map { "$name ${pack.header.episode} ${it.first}: ${it.second.block}" }
            }
        }

    private class BareHands(
        private val pack: EpisodePack,
        private val choose: (List<Move<Input>>) -> Move<Input>,
    ) {
        private val made = mutableSetOf<Input>()

        fun play(start: World): Step {
            var step = Vm.run(pack, start)
            while (made.size < BUDGET) {
                step.checkProof()
                val input = next(step) ?: return step
                made.add(input)
                step = assertNotNull(Vm.apply(pack, step.world, input).getOrNull())
            }
            return step
        }

        /** Nobody could answer a proof, nor leave it, in a chat to which the phone does not lead him. */
        private fun Step.checkProof() {
            val index = (block as? Block.NeedsChoice)?.interaction ?: return
            val view = assertNotNull(world.interactionView(pack, index))
            if (view.present != Presentation.PROOF) return
            val line = assertNotNull(view.anchor, "Proof $index of ${pack.header.episode}")
            assertEquals(OpContext.InThread(line.thread), view.context)
        }

        private fun next(step: Step): Input? {
            val moves = VmMoves.valid(pack, step, Rng(SEED)).filter { it.kind != MoveKind.CLAIM && it.input !in made }
            if (moves.isNotEmpty()) return choose(moves).input
            return Input.Send.takeIf { step.block == Block.NeedsSend }
        }
    }

    private companion object {
        const val SINGLE = 1
        const val SEED = 7L
        const val BUDGET = 2000
        const val ROUTES = 200
    }
}
