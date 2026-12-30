package studio.app.walk

import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.robolectric.annotation.Config
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.PinId
import studio.kernel.TitleId
import studio.script.model.ir.CommentTarget
import studio.script.model.ir.PostTarget
import studio.script.model.ir.Target
import studio.sim.walk.Road
import studio.sim.walk.WalkPlan
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/**
 * Decision 138: whatever a writer may write as an answer, a hand can give. The first evening of the small title asks for a
 * post and for a comment, and somebody hands them in where they stand, on the mounted phone.
 */
@Config(application = PostAnswerWalkTest.App::class)
internal class PostAnswerWalkTest : WalkCase() {
    @Test fun `a post and a comment are handed in from the feed`() =
        stage { it.play(listOf(it.evening(post("hook"), comment("which")))) }

    @Test fun `a wrong post is answered as the writer wrote it and the question waits`() =
        stage { it.play(listOf(it.evening(post("tomorrow"), post("hook"), post("tomorrow"), comment("which")))) }

    @Test fun `somebody who only hears the phone hands them in too`() =
        stage(HeldPhone("read aloud", spoken = true)) { it.play(listOf(it.evening(post("hook"), comment("which")))) }

    /** He puts up his words, points at the [things], shows what he was given, and says good night. He keeps nothing. */
    private fun WalkStage.evening(vararg things: Deed): WalkPlan {
        val pack = title.season().first().pack
        val deeds = listOf(send) + things + listOf(show("P05"), show("P08"), send)
        val answers = mutableListOf<Input>()
        var world = World.start(title.pack, pack, Carry())
        for (deed in deeds) {
            val step = Vm.run(pack, world)
            val input = deed((step.block as? Block.NeedsChoice)?.interaction)
            answers += input
            world =
                assertNotNull(Vm.apply(pack, step.world, input).getOrNull(), "The engine does not take $input").world
        }
        return WalkPlan.of(title.pack, pack, Road.Given(answers.toPersistentList()))
    }

    internal class App : WalkApp(TitleId("p63"))
}

/** What he does when the story waits, once it is known which question that is. */
private typealias Deed = (Int?) -> Input

private val send: Deed = { Input.Send }

private fun show(pin: String): Deed = { Input.Present(assertIs(it), PinId(pin)) }

private fun post(id: String): Deed = point(PostTarget(id))

private fun comment(id: String): Deed = point(CommentTarget(id))

private fun point(at: Target): Deed = { Input.Submit(assertIs(it), at) }
