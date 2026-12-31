package studio.engine

import studio.engine.CallStory.Companion.atHome
import studio.engine.CallStory.Companion.ended
import studio.engine.CallStory.Companion.event
import studio.engine.CallStory.Companion.inChat
import studio.engine.CallStory.Companion.maa
import studio.engine.CallStory.Companion.onTheLine
import studio.engine.CallStory.Companion.ravi
import studio.engine.CallStory.Companion.says
import studio.engine.director.DirectorState
import studio.engine.session.CallState
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals

/** A call lies over the whole phone, and the beats of a scene do not stay: none begins before the call has gone (decision 142). */
internal class SceneAfterCallTest {
    private val scene =
        listOf(Op.Enter(OpContext.InScene)) +
            listOf("Rain.", "Somebody waits under the lamp.").map { Op.Narrate(listOf(it)) }
    private val home = listOf(atHome, maa.says("Dinner?"))

    @Test
    fun noBeatBeginsWhileTheClosedCallStandsInFrontOfIt() {
        val call = listOf(event("incoming"), onTheLine, ravi.says("Look out of the window."), ended())
        assertEquals(CallState.Idle, beforeTheScene(call).call)
    }

    @Test
    fun noBeatBeginsBehindARingThatNobodyHasTaken() {
        assertEquals(CallState.Idle, beforeTheScene(listOf(event("incoming"), event("missed"))).call)
    }

    /** The first moment in which anything of the scene stands there. */
    private fun beforeTheScene(call: List<Op>): DirectorState =
        CallLoop(CallStory(listOf(inChat) + call + scene + home)).use { v ->
            v.until { this.call is CallState.Ringing }
            if (onTheLine in call) v.answer()
            v.until { this.scene != null }
            v.seen.first { it.state.scene != null }.state
        }
}
