package studio.sim

import org.junit.Test
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.kernel.PinId
import studio.kernel.Rng
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.Presentation
import studio.script.model.story.CallScript
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Somebody hears a call again, hangs one line of it on his board and shows it to the man who asks for a proof. */
internal class KeptLineTest {
    private val data = LocalSimulation.calls
    private val pack = data.episodes.first()
    private val line = ThreadId("call-orla")

    @Test
    fun aLineOfAKeptCallAnswersAQuestion() {
        assertTrue(CallScript.of(data.title.cast, pack).single { it.call.thread == line }.kept)
        val asked = proof()
        val index = (asked.block as Block.NeedsChoice).interaction
        val seq = asked.world.said("Then it has to be Wim")
        val hung = play(asked, Input.SavePin(line, seq))
        val shown = play(hung, Input.Present(index, PlayerPin(line, seq, pack.header.episode)))
        assertEquals(
            listOf(PinId("P01")),
            shown.world.pending
                .attempt(index)
                .pins,
        )
        assertNotEquals(asked.block, shown.block, "The story goes on")
    }

    @Test
    fun anotherLineOfTheSameCallDoesNot() {
        val asked = proof()
        val index = (asked.block as Block.NeedsChoice).interaction
        val seq = asked.world.said("Did you try")
        val shown =
            play(
                play(asked, Input.SavePin(line, seq)),
                Input.Present(index, PlayerPin(line, seq, pack.header.episode)),
            )
        assertEquals(asked.block, shown.block)
    }

    private fun proof(): Step {
        var found: Step? = null
        VmRun(pack) { step ->
            val index = (step.block as? Block.NeedsChoice)?.interaction
            if (index != null && pack.interactions[index].present == Presentation.PROOF && found == null) found = step
        }.play(World.start(data.title, pack), FirstRight(), Rng(SEED))
        return assertNotNull(found)
    }

    private fun play(
        step: Step,
        input: Input,
    ): Step = assertNotNull(Vm.apply(pack, step.world, input).getOrNull(), "$input")

    private fun World.said(text: String): Int =
        threads
            .getValue(line)
            .items
            .filterIsInstance<Item.Bubble>()
            .single { (it.body as? Body.Text)?.text?.startsWith(text) == true }
            .seq

    private companion object {
        const val SEED = 0L
    }
}
