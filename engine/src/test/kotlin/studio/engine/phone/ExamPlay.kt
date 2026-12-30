package studio.engine.phone

import kotlinx.coroutines.launch
import studio.engine.SaveRig
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** One player on the road of a test, with the real session and its save. */
@Suppress("MagicNumber") // A minute of waiting and the second evening.
internal class ExamPlay(
    private val rig: SaveRig,
    private val title: TitlePack,
) {
    val session: TitleSession = rig.open()

    init {
        session.intent(Intent.SetPace(Pace.INSTANT))
        settle()
    }

    val flags: Set<String> get() =
        session.state.value.view.raw.flags
            .mapTo(mutableSetOf()) { it.value }
    val asks: Int? get() =
        session.state.value.interaction
            ?.index
    val left: Int? get() = session.examination(session.state.value, title)?.left

    fun give(vararg inputs: Input) =
        inputs.forEach { input ->
            session.intent(Intent.Play(input))
            settle()
        }

    fun look(vararg things: Target) =
        things.forEach { thing ->
            session.intent(Intent.Look(session.state.value.playback, thing))
            settle()
        }

    fun pass() = rig.time.advance(60_000)

    /** The screen says so once the purse is empty, and not before. */
    fun over() {
        assertEquals(0, left)
        assertTrue(session.endExamination(session.state.value, title))
        settle()
    }

    fun next() {
        assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
        session.intent(Intent.StartEpisode(2))
        settle()
    }

    /** What the bag's list says next day: the minute after ten, and the thing. */
    fun list(): List<String> {
        var lines: List<Examination.Line>? = null
        rig.time.scope.launch { lines = session.pastCustody(session.state.value, title) }
        rig.time.advance(0)
        return assertNotNull(lines).map { "${it.at.clock.minuteOfDay - TEN} ${it.kind} ${it.name}" }
    }

    /** Follows the story: takes up the phone it lays there, sends what stands ready, opens what came. */
    private fun settle() {
        repeat(50) {
            rig.goOn(session)
            if (session.state.value.director.ready == null) return
            session.intent(Intent.Play(Input.Send))
        }
    }

    private companion object {
        const val TEN = 600
    }
}
