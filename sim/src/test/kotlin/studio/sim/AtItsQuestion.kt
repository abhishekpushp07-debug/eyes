package studio.sim

import studio.engine.director.Pace
import studio.engine.query.gallery
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import kotlin.test.assertNotNull

/** A real session of an evening in Nell's conversation, with the hands of somebody who has come to its question. */
internal class AtItsQuestion(
    private val clock: SessionClock,
) {
    private val session = clock.session
    private val question = checkNotNull(session.state.value.interaction) { "he does not stand at a question" }.index

    val asks: Boolean get() =
        session.state.value.interaction
            ?.index == question

    /** Whether the picture lies in his gallery, also among those that he has deleted. */
    fun shows(picture: String): Boolean {
        val gallery = assertNotNull(session.gallery(session.state.value, clock.title))
        return (gallery.pictures + gallery.bin).any { taken -> taken.frames.any { it.asset.value == picture } }
    }

    fun answer(option: Int) {
        val laid =
            clock.pack.interactions[question]
                .options[option]
                .targets
                .single()
        session.intent(Intent.Play(Input.Submit(question, laid)))
        read(ONE)
    }

    fun read(minutes: Int) = clock.advance(minutes * MINUTE)

    companion object {
        const val ONE = 1
        const val MINUTE = 60_000L
    }
}

/** He opens [chats] one after the other. On two phones each of them lies on its own. */
internal fun <T> CompiledInputs.atItsQuestion(
    evening: Int,
    chats: List<ThreadId> = listOf(ThreadId("nell")),
    look: AtItsQuestion.() -> T,
): T {
    val carry =
        episodes.take(evening).fold(Carry()) { last, pack ->
            checkNotNull(Vm.run(pack, World.start(title, pack, last)).world.result).carry
        }
    return SessionClock(title, episodes[evening], carry, Pace.INSTANT).use { clock ->
        for (intent in chats.flatMap { listOf(Intent.Unlock(), Intent.Focus(OpContext.InThread(it))) }) {
            clock.session.intent(intent)
            clock.advance(AtItsQuestion.MINUTE)
        }
        AtItsQuestion(clock).look()
    }
}
