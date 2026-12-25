package studio.ui.phone

import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.DirectorState
import studio.engine.director.RevealLoop
import studio.engine.director.RevealedWorld
import studio.engine.director.SceneStarts
import studio.engine.vm.Vm
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.PlaceId
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.phone.scene.sceneUi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class HeaderlessSceneTest {
    private val place = PlaceId("scene")

    @Test
    fun anOpeningEventAppearsOnTheUnlockedPhoneWithoutAnInventedHeading() {
        val event = Op.Sys(SysEvent("note", mapOf("text" to "A knock")))
        val ops = listOf(event, Op.Narrate(listOf("Footsteps")))
        NoticePlayback(ops, locked = true).use { playback ->
            val scene = checkNotNull(playback.state.sceneUi(playback.view) { it.value })
            assertNull(scene.heading)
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
        val visible = checkNotNull(state.sceneUi(RevealedWorld(world, start)) { "Real place with the same ID" })
        assertNull(visible.heading)
        assertEquals(listOf("One", "Two"), visible.beats.toList())
        assertNull(state.copy(revealed = all.revealed).sceneUi(all) { it.value })
    }

    @Test
    fun episodeFourDisplaysTheOpeningEventBeforeTheNextPlace() {
        val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
        val path = "build/titles/$id"
        val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$path/title.pack")).getOrNull())
        val pack = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$path/s1/e04.pack")).getOrNull())
        val step = Vm.run(pack, World.start(title, pack))
        val items = RevealedWorld(step.world, step.world.seq).items(OpContext.InScene)
        val (opening, fields) = (items.first() as Item.Pill).let { it.seq to it.event.fields }
        VirtualDirector({ scope, clock -> RevealLoop(scope, title, pack, clock) }, { it.state }).use { time ->
            time.director.onStep(step)
            time.advanceUntilIdle()
            val frame = time.timeline().first { it.state.revealed == opening && it.state.scene != null }.state
            val scene = checkNotNull(frame.sceneUi(RevealedWorld(step.world, opening)) { title.places[it.value] })
            val event =
                "${fields.getValue("label")} ended · ${fields.getValue("who")} · " +
                    "${fields.getValue("dur")} · ${fields.getValue("note")}"
            assertNull(scene.heading)
            assertTrue(scene.beats.singleOrNull() == event, "Only the opening event should be visible")
        }
    }
}
