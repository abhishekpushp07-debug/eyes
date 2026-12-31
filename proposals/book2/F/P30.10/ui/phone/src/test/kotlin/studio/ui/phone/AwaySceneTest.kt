package studio.ui.phone

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PlaceId
import studio.script.model.PlaceDef
import studio.ui.phone.scene.AwayScene
import studio.ui.phone.scene.AwayScene.Action
import studio.ui.phone.scene.AwayScene.Beat
import studio.ui.phone.scene.AwayScene.Haptic
import studio.ui.phone.scene.AwayScene.Node
import studio.ui.phone.scene.PlaceBackdrop
import studio.ui.phone.scene.PlaceCanvas
import studio.ui.phone.scene.PlaceSceneLayer
import studio.ui.phone.scene.SceneTransitions
import studio.ui.phone.scene.SpokenLine
import studio.ui.phone.scene.SpokenLine.Part
import studio.ui.phone.scene.SpokenLine.Role
import studio.ui.phone.scene.SpokenLine.Surface

internal class AwaySceneTest {
    private val layer = PlaceSceneLayer(PlaceBackdrop(PlaceDef(PlaceId("hall"), "Hall")))
    private val visit = SceneTransitions(layer)
    private val shell = AwayScene()

    @Test fun retiredVisitCannotClaimTheNextDeparture() {
        assertEquals(Haptic.SET_DOWN, shell.enter(1, visit, "first"))
        assertTrue(shell.resume(assertNotNull(shell.leave(1, joinedInHand = false))))
        assertFalse(visit.showPlace)

        val current = SceneTransitions(layer)
        current.stage(true, null, null)
        val handle = assertNotNull(current.handle)
        val prior = shell.frame
        assertNull(shell.enter(2, visit, "stale"))
        assertNull(shell.memory)
        assertTrue(shell.dispatch(prior, Action.SEARCH) {})
        assertTrue(handle.press())
        assertFalse(current.showPlace)

        assertEquals(Haptic.SET_DOWN, shell.enter(2, current, "second"))
        assertTrue(current.showPlace)
        assertNull(current.handle)
        assertEquals("second", assertNotNull(shell.memory).smallTopMark)
        assertFalse(shell.dispatch(prior, Action.SEARCH) { error("stale gesture") })
        assertTrue(shell.reveal(2, 0, Beat.narration("next")))
        val exit = assertNotNull(shell.leave(2, joinedInHand = true))
        assertEquals(listOf("next"), exit.searchNarration)
        assertTrue(shell.resume(exit))
        assertNotNull(current.handle)
        assertNull(visit.handle)
    }

    @Test fun noNodesOrGesturesUntilTheRightReturnAndOnlyFreshGesturesAfterIt() {
        visit.stage(true, null, null)
        val handle = assertNotNull(visit.handle)
        val prior = shell.frame
        val nodes = Node.entries.toSet()
        assertEquals(nodes, prior.nodes(nodes))
        assertEquals(Haptic.SET_DOWN, shell.enter(1, visit, "mark"))
        assertNull(shell.enter(1, visit, "mark"))
        assertNull(visit.handle)
        assertFalse(handle.press())
        val away = shell.frame
        assertTrue(away.nodes(nodes).isEmpty())
        fun blocked() {
            for (frame in listOf(prior, away)) for (action in Action.entries) {
                assertFalse(shell.dispatch(frame, action) { error("stale gesture") })
            }
        }
        blocked()
        assertNull(shell.leave(2, true))
        val exit = assertNotNull(shell.leave(1, true))
        assertEquals(Haptic.PICK_UP, exit.haptic)
        assertNull(visit.handle)
        assertNull(shell.leave(1, true))
        assertNull(shell.enter(2, visit, "mark"))
        assertTrue(shell.frame.nodes(nodes).isEmpty())
        blocked()
        assertTrue(shell.resume(exit))
        assertFalse(shell.resume(exit))
        assertNotNull(visit.handle)
        assertEquals(nodes, shell.frame.nodes(nodes))
        assertEquals(setOf(Node.CLOCK), shell.frame.nodes(setOf(Node.CLOCK)))
        blocked()
        val actions = mutableListOf<Action>()
        for (action in Action.entries) assertTrue(shell.dispatch(shell.frame, action) { actions.add(it) })
        assertEquals(Action.entries.toList(), actions)
        assertNull(shell.enter(1, visit, "mark"))
    }

    @Test fun threeRevealsKeepTheirTypeAndOnlyExitYieldsNarration() {
        shell.enter(4, visit, "lexicon")
        val first = assertNotNull(shell.memory)
        val a = Beat.narration("a")
        val b = Beat.speech(SpokenLine.player("label", " b ", "tail"))
        assertFalse(shell.reveal(4, 1, b))
        assertFalse(shell.reveal(3, 0, b))
        listOf(a, b, a).forEachIndexed { i, beat -> assertTrue(shell.reveal(4, i, beat)) }
        assertFalse(shell.reveal(4, 2, a))
        assertTrue(first.beats.isEmpty())
        val memory = assertNotNull(shell.memory)
        assertEquals("lexicon", memory.smallTopMark)
        assertTrue(memory.widerSpacing)
        assertEquals(
            listOf(Role.SERIF_ITALIC, Role.SPEAKER_LABEL, Role.UPRIGHT_BODY, Role.SERIF_ITALIC, Role.SERIF_ITALIC),
            memory.beats.flatMap { it.parts }.map { it.role },
        )
        val exit = assertNotNull(shell.leave(4, false))
        assertEquals(listOf("a", " b tail", "a"), exit.searchNarration)
        assertNull(shell.memory)
        assertFalse(visit.showPlace)
        assertFalse(shell.reveal(4, 3, b))
        assertTrue(shell.resume(exit))
        shell.enter(5, SceneTransitions(layer), " ")
        assertNull(assertNotNull(shell.memory).smallTopMark)
        assertTrue(shell.reveal(5, 0, Beat.speech(SpokenLine.player("you", "hi", "aside"))))
        assertTrue(shell.reveal(5, 1, Beat.speech(SpokenLine.player("you", "hi", "  aside"))))
        val next = assertNotNull(shell.leave(5, false))
        assertEquals(listOf("hi aside", "hi  aside"), next.searchNarration)
        assertFalse(shell.resume(exit))
        assertTrue(shell.resume(next))
    }

    @Test fun threadCardCannotClaimTheAwayOffsetWhenTheSpeakerIsMissing() {
        fun heard(surface: Surface, words: String) = Beat.speech(
            SpokenLine.heardFromCast(
                surface, ContactId("guest"), words, " aside", listOf(ContactId("self")), { it },
            ) { error("Absent speaker") },
        )

        visit.stage(true, null, null)
        assertTrue(assertNotNull(visit.handle).press())
        val card = heard(Surface.NARRATION_CARD, "thread")
        assertEquals(Haptic.SET_DOWN, shell.enter(7, visit, "mark"))
        assertTrue(visit.showPlace)
        assertNull(visit.handle)
        assertFalse(shell.reveal(7, 0, card))
        assertTrue(shell.reveal(7, 0, heard(Surface.SCENE, "scene")))
        assertEquals(
            listOf(Part(Role.UPRIGHT_BODY, "scene"), Part(Role.SERIF_ITALIC, " aside")),
            assertNotNull(shell.memory).beats.single().parts,
        )
        val exit = assertNotNull(shell.leave(7, true))
        assertEquals(listOf("scene aside"), exit.searchNarration)
        assertTrue(shell.resume(exit))
    }

    @Test fun staticFallbackGetsOneExtraDarkWash() {
        shell.enter(6, visit, "mark")
        val washes = mutableListOf<Int>()
        var gradients = 0
        assertNotNull(shell.memory).draw(layer, object : PlaceCanvas {
            override fun fillCrop(image: AssetId, depth: AssetId?) = error("missing art")
            override fun wash(argb: Int) { washes.add(argb) }
            override fun gradient(top: Int, bottom: Int, name: String) { gradients++ }
            override fun vignette(clearFraction: Float, edgeAlpha: Float) = Unit
            override fun narrationScrim(topFraction: Float, blackAlpha: Int) = Unit
        })
        assertEquals(1, gradients)
        assertEquals(listOf(0x33000000), washes)
    }
}
