package studio.engine

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.query.decisionInfo
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.allows
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class DecisionInfoTest {
    @Test
    fun hintsAppearOnlyAfterEachAcceptedTapAndExpireWithTheQuestion() {
        val (title, episode) = sample()
        val prompt = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Pick", null, listOf(OptionDef("A")))
        val fields = Json.parseToJsonElement("""{"weight":"heavy","hints":["First","Second"]}""").jsonObject
        val pack =
            EpisodePack(
                episode.header,
                listOf(Op.Ask(ACTIVE_QUESTION), Op.Lock("End", true)),
                listOf(prompt),
                direction = mapOf("choice.$ACTIVE_QUESTION" to fields),
            )
        var world = Vm.run(pack, World.start(title, pack)).world
        val tap = Input.Hint(ACTIVE_QUESTION)
        val hints = listOf(null, "First", "Second")
        for ((taken, expected) in hints.withIndex()) {
            val screen = DirectorState(revealed = world.seq, locked = false, mode = DirectorMode.IDLE)
            val state = SessionState(RevealedWorld(world, world.seq, pack), screen, SessionStatus.PLAYING)
            val question = assertNotNull(state.interaction)
            val info = assertNotNull(state.decisionInfo(question))
            assertTrue(info.heavy)
            assertEquals(hints.lastIndex - taken, info.remaining)
            assertEquals(expected, info.revealed)
            assertNull(state.decisionInfo(question.copy(index = OTHER_QUESTION)))
            assertNull(state.copy(director = screen.copy(locked = true)).decisionInfo(question))
            assertFalse(state.allows(state, screen, Input.Hint(OTHER_QUESTION)))
            assertEquals(taken < hints.lastIndex, state.allows(state, screen, tap))
            if (taken != hints.lastIndex) world = assertNotNull(Vm.apply(pack, world, tap).getOrNull()).world
        }
    }

    private companion object {
        const val ACTIVE_QUESTION = 0
        const val OTHER_QUESTION = 1
    }
}
