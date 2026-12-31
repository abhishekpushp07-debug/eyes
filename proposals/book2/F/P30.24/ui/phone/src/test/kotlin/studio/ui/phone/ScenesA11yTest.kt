package studio.ui.phone

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.script.model.PlaceDef
import studio.ui.phone.scene.AwayScene
import studio.ui.phone.scene.CameraShutter
import studio.ui.phone.scene.PlaceBackdrop
import studio.ui.phone.scene.PlaceSceneLayer
import studio.ui.phone.scene.SceneTransitions
import studio.ui.phone.scene.ScenesA11y
import studio.ui.phone.scene.ScenesA11y.Button
import studio.ui.phone.scene.SpokenLine

internal class ScenesA11yTest {
    private val image = AssetId("art")
    private val depth = AssetId("depth")
    private val room = PlaceDef(PlaceId("room"), "Room", image, depth)
    private val layer = PlaceSceneLayer(PlaceBackdrop(room, image, intArrayOf(0)))
    private val visit = SceneTransitions(layer)
    private val speech = AwayScene.Beat.speech(
        SpokenLine.heard(SpokenLine.Surface.SCENE, ContactId("id"), "A", "B") { "Speaker" },
    )

    @Test fun awayVisitAnnouncesModeAndRevealedOffsetsOnceWithoutReadingTheBackdrop() {
        var reads = 0
        val semantics = ScenesA11y(room.name, "Away", "No arrivals", false) {
            reads++
            "Image description"
        }
        val away = AwayScene()
        away.enter(1, visit, "Away")
        fun read() = semantics.polite(assertNotNull(away.memory).beats)
        assertEquals(listOf("Room Away No arrivals"), read())
        assertTrue(read().isEmpty())
        val next = Button("Next") { away.reveal(1, 0, speech) }
        assertTrue(next.press())
        assertFalse(next.press())
        assertTrue(Button("Next") { away.reveal(1, 1, speech) }.press())
        assertEquals(listOf("Speaker A B", "Speaker A B"), read())
        assertTrue(read().isEmpty())
        assertEquals(0, reads)
        assertEquals("Image description", semantics.describeBackdrop())
        assertEquals(1, reads)
        val exit = assertNotNull(away.leave(1, false))
        assertTrue(Button("Return") { away.resume(exit) }.press())
        assertFalse(away.resume(exit))
    }

    @Test fun handVisitCompletesAListAndShutterThroughButtonsWithoutMotion() {
        val semantics = ScenesA11y(room.name, "In hand", null, true) { null }
        visit.stage(true, null, null)
        assertEquals(listOf("Room In hand", "Speaker A B"), semantics.polite(listOf(speech)))
        assertNull(semantics.describeBackdrop())
        val submitted = mutableListOf<Int>()
        val actions = listOf(2 to "Left", 0 to "Right", 1 to "Middle").map { (id, name) ->
            Button(name) { submitted.add(id) }
        }
        val list = ScenesA11y.PointList("Points", actions, Button("Elsewhere") { error("miss") }, "Confirm")
        assertEquals(listOf("Left", "Right", "Middle", "Elsewhere"), list.entries.map { it.label })
        assertTrue(list.entries.first().press())
        val stale = assertNotNull(list.confirmation)
        assertTrue(list.entries[1].press())
        assertTrue(submitted.isEmpty())
        assertFalse(stale.press())
        val submit = assertNotNull(list.confirmation)
        assertEquals("Confirm Right", submit.label)
        assertTrue(submit.press())
        assertEquals(listOf(0), submitted)
        assertTrue(semantics.polite(listOf(speech)).isEmpty())
        checkShutter(semantics)
        visit.leave()
    }

    private fun checkShutter(semantics: ScenesA11y) {
        val pin = PinId("p1")
        val shutter = assertNotNull(CameraShutter.open(layer, visit, room.id, pin))
        var requests = 0
        shutter.bind { requests++ }
        val button = Button("Shutter", assertNotNull(shutter.button)::press)
        assertTrue(button.press())
        assertFalse(button.press())
        assertEquals(1, requests)
        assertNull(shutter.grant(PinId("p2"), null, noFlashes = false, reduced = semantics.reducedMotion))
        val shot = assertNotNull(shutter.grant(pin, null, noFlashes = false, reduced = semantics.reducedMotion))
        assertEquals(pin, shot.pin)
        assertEquals(CameraShutter.Light.DIM, shot.light)
        assertFalse(shot.fly)
    }

    @Test fun reducedMotionCutsToThePlaceAndKeepsTheSameAnnouncementCursor() {
        val semantics = ScenesA11y(room.name, "In hand", null, false) { null }
        visit.stage(true, null, null)
        assertEquals(1, semantics.polite(emptyList()).size)
        assertEquals(depth, layer.backdrop.depthMap(depth, semantics.depthAllowed(true)))
        assertFalse(semantics.depthAllowed(false))
        semantics.reducedMotion = true
        assertNull(layer.backdrop.depthMap(depth, semantics.depthAllowed(true)))
        visit.transform(0.25f, semantics.reducedMotion, phone = false) { alpha, scale, shift ->
            assertEquals(listOf(1f, 1f, 0f), listOf(alpha, scale, shift))
        }
        assertTrue(semantics.polite(emptyList()).isEmpty())
    }

    @Test fun elsewhereUsesItsOwnConfirmedMissAndDisposalRevokesAQueuedAction() {
        var misses = 0
        val miss = Button("Elsewhere") { ++misses == 1 }
        fun rows() = ScenesA11y.PointList("Points", listOf(Button("Zero") { error("option") }), miss, "OK")
        val stale = rows()
        assertTrue(stale.entries.last().press())
        val previous = assertNotNull(stale.confirmation)
        stale.dispose()
        assertFalse(previous.press())
        val live = rows()
        assertTrue(live.entries.last().press())
        assertEquals(0, misses)
        val confirm = assertNotNull(live.confirmation)
        assertTrue(confirm.press())
        assertFalse(confirm.press())
        assertFalse(live.entries.first().press())
        assertEquals(1, misses)
    }
}
