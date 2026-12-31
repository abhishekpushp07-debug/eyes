package studio.ui.phone

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.apps.evidence.drop.Flight
import studio.apps.evidence.drop.PinDrop
import studio.apps.evidence.drop.Point
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.script.model.PlaceDef
import studio.ui.phone.scene.CameraShutter
import studio.ui.phone.scene.PlaceBackdrop
import studio.ui.phone.scene.PlaceCanvas
import studio.ui.phone.scene.PlaceSceneLayer
import studio.ui.phone.scene.SceneTransitions

internal class ShutterTest {
    private val backdrop = AssetId("wall")
    private val card = AssetId("card")
    private val pin = PinId("p1")
    private val room = PlaceDef(PlaceId("room"), "Room", backdrop)
    private val layer = PlaceSceneLayer(PlaceBackdrop(room, backdrop, intArrayOf(0)))
    private val visit = SceneTransitions(layer).apply { stage(true, null, null) }
    private val shutter = assertNotNull(CameraShutter.open(layer, visit, room.id, pin))

    @Test fun actAndTimeoutConsumeOneGrantWithIdenticalCardArt() {
        for (byHand in listOf(true, false)) {
            val control = assertNotNull(CameraShutter.open(layer, visit, room.id, pin))
            val tray = PinDrop(0, 0)
            val flight = Flight(Point(4f, 9f), Point(8f, 3f), 2f)
            val grants = mutableListOf<Pair<Long, CameraShutter.Shot>>()
            var now = 0L
            fun commit() = tray.accept(1, 1, flight) {
                assertEquals(flight.source, it?.position(0))
                assertEquals(flight.dock, it?.position(Flight.DURATION))
                grants += now to assertNotNull(control.grant(pin, card, noFlashes = true, reduced = false))
            }

            // Scripted director signals in virtual active time. No timer runs in the view.
            control.bind { assertTrue(commit()) }
            val press = assertNotNull(control.button)
            now += 10_000
            assertTrue(press.nudge())
            assertFalse(press.nudge())
            now += 19_999
            assertEquals(0, tray.count)
            if (byHand) {
                assertTrue(press.press())
            } else {
                now++
                assertTrue(commit())
            }
            assertFalse(press.press())
            assertFalse(commit())
            assertEquals(1, tray.count)
            assertEquals(if (byHand) 29_999L else 30_000L, grants.single().first)
            assertEquals(CameraShutter.Shot(pin, card, CameraShutter.Light.NONE, true), grants.single().second)
            assertNull(control.grant(pin, card, false, false))
            assertFalse(press.nudge())
        }
    }

    @Test fun aPressOnlyRequestsTheActAndCoverRevokesTheCapturedButton() {
        var requests = 0
        val hurry = layer.bind { error("advanced behind viewfinder") }
        shutter.bind { requests++ }
        hurry()
        val old = assertNotNull(shutter.button)
        shutter.bind(null)
        shutter.bind { requests++ }
        assertFalse(old.press())
        val fresh = assertNotNull(shutter.button)
        assertTrue(fresh.press())
        assertFalse(fresh.press())
        assertEquals(1, requests)
        shutter.bind(null)
        assertNull(shutter.grant(pin, card, false, false))
        shutter.bind { error("restored transient") }
        assertNull(shutter.button)
    }

    @Test fun foregroundCommitAfterActPlaysOneShotEvenWithTheButtonAlreadyGone() {
        var requested = false
        shutter.bind { requested = true }
        assertTrue(assertNotNull(shutter.button).press())
        assertTrue(requested)
        assertNull(shutter.button)
        val tray = PinDrop(0, 0)
        assertTrue(tray.accept(1, 1, null) {
            assertEquals(CameraShutter.Shot(pin, card, CameraShutter.Light.DIM, false),
                shutter.grant(pin, card, noFlashes = false, reduced = true))
        })
        assertNull(shutter.grant(pin, card, false, true))
    }

    @Test fun phoneAndAwayRoundTripsNeverReviveAButtonOrItsNudge() {
        for (away in listOf(false, true)) {
            val control = assertNotNull(CameraShutter.open(layer, visit, room.id, pin))
            control.bind { error("stale act") }
            val old = assertNotNull(control.button)
            if (away) visit.stage(false, null, null) else assertTrue(assertNotNull(visit.handle).press())
            control.bind { error("hidden") }
            assertNull(control.button)
            if (away) visit.stage(true, null, null) else assertTrue(assertNotNull(visit.handle).press())
            assertFalse(old.press())
            assertFalse(old.nudge())
            control.bind {}
            val first = assertNotNull(control.button)
            assertTrue(first.nudge())
            control.bind(null)
            control.bind {}
            assertFalse(first.press())
            assertFalse(assertNotNull(control.button).nudge())
        }
    }

    @Test fun interruptedActCannotRepeatOrPlayLateFeedbackEvenAfterReturn() {
        var requests = 0
        shutter.bind { requests++ }
        val press = assertNotNull(shutter.button)
        assertTrue(press.press())
        assertTrue(assertNotNull(visit.handle).press())
        assertTrue(assertNotNull(visit.handle).press())
        shutter.bind { requests++ }
        assertNull(shutter.button)
        assertEquals(1, requests)
        val tray = PinDrop(0, 0)
        assertTrue(tray.accept(1, 1, null) { assertNull(shutter.grant(pin, card, false, false)) })
        assertEquals(1, tray.count)
        press.rejected()
        shutter.bind { error("completed occurrence") }
        assertNull(shutter.button)
    }

    @Test fun rejectionIsScopedToOneRequestAndUnrelatedGrantsDoNotFinishIt() {
        shutter.bind {}
        val first = assertNotNull(shutter.button)
        assertTrue(first.press())
        shutter.bind(null)
        first.rejected()
        shutter.bind {}
        val retry = assertNotNull(shutter.button)
        assertTrue(retry.press())
        first.rejected()
        assertNull(shutter.grant(PinId("other"), null, false, false))
        shutter.bind { error("still pending") }
        assertNull(shutter.button)
        assertEquals(card, shutter.grant(pin, card, false, false)?.cardArt)
        assertNull(shutter.grant(pin, card, false, false))
    }

    @Test fun aNewVisitCannotArmThePreviousLayerEvenAtTheSamePlace() {
        visit.leave()
        val current = PlaceSceneLayer(layer.backdrop)
        val next = SceneTransitions(current).apply { stage(true, null, null) }
        var requests = 0
        val stale = CameraShutter.open(layer, next, room.id, pin)
        stale?.bind { requests++ }
        stale?.button?.press()
        assertEquals(0, requests)
        assertNull(stale)

        val fresh = assertNotNull(CameraShutter.open(current, next, room.id, pin))
        fresh.bind { requests++ }
        val button = assertNotNull(fresh.button)
        assertTrue(button.press())
        assertFalse(button.press())
        assertEquals(1, requests)
    }

    @Test fun leavingTheVisitRevokesTheShutterWithoutAnotherProjection() {
        shutter.bind { error("ended") }
        val press = assertNotNull(shutter.button)
        visit.leave()
        assertFalse(press.press())
        assertFalse(press.nudge())
        assertNull(shutter.grant(pin, card, false, false))
    }

    @Test fun flashPolicyAndMissingArtNeverUseBackdropPixels() {
        for (reduced in listOf(false, true)) for (off in listOf(false, true)) {
            val control = assertNotNull(CameraShutter.open(layer, visit, room.id, pin))
            control.bind {}
            val shot = assertNotNull(control.grant(pin, null, off, reduced))
            assertNull(shot.cardArt)
            assertEquals(!reduced, shot.fly)
            val expected = if (off) CameraShutter.Light.NONE else if (reduced) CameraShutter.Light.DIM
                else CameraShutter.Light.SAFE_PRESET
            assertEquals(expected, shot.light)
        }
    }

    @Test fun ordinaryGrantAndRestoredInventoryStayOutsideTheViewfinder() {
        assertNull(CameraShutter.open(layer, visit, null, pin))
        assertNull(CameraShutter.open(layer, visit, PlaceId("other"), pin))
        val tray = PinDrop(0, 0)
        assertTrue(tray.accept(1, 1, null) { assertNull(it) })
        val restored = PinDrop(1, tray.count)
        assertFalse(restored.accept(1, 1, null) { error("duplicate grant") })
        assertEquals(1, restored.count)
    }

    @Test fun viewfinderFollowsTheFlatBackdropAndDisposalRevokesInput() {
        val calls = mutableListOf<String>()
        val canvas = object : PlaceCanvas {
            override fun fillCrop(image: AssetId, depth: AssetId?): Boolean {
                assertEquals(backdrop, image)
                assertNull(depth)
                calls += "art"
                return true
            }
            override fun gradient(top: Int, bottom: Int, name: String) = error("unexpected fallback")
            override fun wash(argb: Int) { calls += "grade" }
            override fun vignette(clearFraction: Float, edgeAlpha: Float) { calls += "edge" }
            override fun narrationScrim(topFraction: Float, blackAlpha: Int) { calls += "scrim" }
        }
        shutter.bind { error("disposed") }
        val button = assertNotNull(shutter.button)
        shutter.draw(canvas) {
            assertTrue(button === it)
            calls += "frame"
        }
        assertEquals(listOf("art", "grade", "edge", "scrim", "frame"), calls)
        shutter.dispose()
        shutter.draw(canvas) { error("disposed") }
        assertFalse(button.press())
    }
}
