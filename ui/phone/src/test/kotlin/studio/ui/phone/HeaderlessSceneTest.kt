package studio.ui.phone

import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.director.SceneStarts
import studio.engine.vm.Vm
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.PlaceId
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.ui.phone.scene.sceneUi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class HeaderlessSceneTest {
    private val place = PlaceId("scene")

    @Test
    fun anOpeningEventAppearsOnTheUnlockedPhoneWithoutAnInventedHeading() {
        val event = Op.Sys(SysEvent("note", mapOf("text" to "A knock")))
        val ops = listOf(event, Op.Narrate(listOf("Footsteps")))
        NoticePlayback(ops, locked = true).use { playback ->
            val scene = checkNotNull(playback.state.sceneUi(playback.view) { it.value })
            assertEquals("", scene.heading)
            assertEquals(listOf("A knock", "Footsteps"), scene.beats.toList())
        }
    }

    @Test
    fun theFirstPartialLineDoesNotBorrowTheLastVisitOrRevealTheNextOne() {
        val ops =
            listOf(
                Op.Scene(place, listOf("Before")),
                Op.Enter(NoticePlayback.chat),
                Op.Narrate(listOf("Elsewhere")),
                Op.Enter(OpContext.InScene),
                Op.Narrate(listOf("One", "Two")),
                Op.Scene(place, listOf("After")),
            )
        val program = NoticeProgram(ops, follow = false)
        val world = Vm.run(program.episode, World.start(program.title, program.episode)).world
        val all = RevealedWorld(world, world.seq)
        val start =
            all
                .items(OpContext.InScene)
                .single { it is Item.Narration && it.beats.first() == "One" }
                .seq
        val visit = SceneStarts(place, start)
        val state = DirectorState(locked = false, scene = visit, revealed = start)
        val before = RevealedWorld(world, start.dec())
        val pending = state.copy(revealed = before.revealed)
        assertNull(pending.sceneUi(before) { it.value })
        val partial = pending.copy(scene = visit.copy(partialBeats = persistentListOf("One")))
        assertEquals(listOf("One"), partial.sceneUi(before) { it.value }?.beats?.toList())
        val visible = checkNotNull(state.sceneUi(RevealedWorld(world, start)) { "Outside" })
        assertEquals("Outside", visible.heading)
        assertEquals(listOf("One", "Two"), visible.beats.toList())
        assertNull(state.copy(revealed = all.revealed).sceneUi(all) { it.value })
    }
}
