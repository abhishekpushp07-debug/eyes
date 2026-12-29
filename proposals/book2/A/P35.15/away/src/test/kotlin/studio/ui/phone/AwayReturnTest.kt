package studio.ui.phone

import kotlin.test.*
import studio.engine.director.SceneRun
import studio.kernel.PlaceId
import studio.script.model.AttentionMode
import studio.script.model.PlaceDef
import studio.ui.phone.lock.AwayReturn
import studio.ui.phone.lock.MidEpisodeReturn.*
import studio.ui.phone.scene.*
import studio.ui.phone.scene.AwayScene.Beat

internal class AwayReturnTest {
    private val place = PlaceDef(PlaceId("p"), "P")
    private val scene = SceneRun(place.id, null, SceneRun.Phone.AWAY, "H", AttentionMode.FOLLOW)
    private val shell = AwayScene()
    private val same = Beat.narration("X")
    private val spoken = Beat.speech(SpokenLine.player("L", "Y"))

    private fun enter(target: AwayScene, departure: Long): AwayScene.Frame {
        val visit = SceneTransitions(PlaceSceneLayer(PlaceBackdrop(place)))
        assertEquals(AwayScene.Haptic.SET_DOWN, target.enter(departure, visit, "M"))
        assertTrue(target.reveal(departure, 0, same))
        return target.frame
    }

    private val origin = enter(shell, 9)
    private var selected: AwayScene.Frame? = origin
    private val saved = Saved(
        notices = listOf(Notice(0, true), Notice(1, true), Notice(2, true), Notice(3, false), Notice(4, true)),
        scene = Scene(7, 3, 1),
    )

    private fun capture() = assertNotNull(AwayReturn.capture(shell, 9, saved) { selected })

    @Test fun interruptionAtHeadingAndDuringPlayKeepsEachDirectorBeatExactlyOnce() {
        val back = capture()
        assertSame(Closed, back.screen)
        assertTrue(back.resume())
        assertFalse(back.resume())
        assertEquals(listOf(1, 2, 4), (back.screen as Recap).ids)
        assertTrue(back.dismiss(back.screen))
        val old = back.screen as Heading
        assertTrue(back.pause())
        assertFalse(back.dismiss(old))
        assertTrue(back.resume())
        assertTrue(back.dismiss(back.screen))
        assertEquals(7, (back.screen as Heading).id)
        assertFalse(back.dismiss(old))
        assertFalse(back.dismiss(Heading(7)))
        assertEquals(listOf(same), shell.memory?.beats)
        assertTrue(back.dismiss(back.screen))
        val playing = back.screen as Playing
        val firstSeq = 21
        val second = scene.step(firstSeq, scene, scene, null, null).single() as SceneRun.Reveal
        assertFalse(back.reveal(playing, 2, spoken))
        assertTrue(back.reveal(playing, second.seq - firstSeq, spoken))
        assertFalse(back.reveal(playing, 1, spoken))
        assertTrue(back.pause())
        assertFalse(back.pause())
        assertFalse(back.reveal(playing, 2, same))

        assertTrue(back.resume())
        assertTrue(back.dismiss(back.screen))
        assertTrue(back.dismiss(back.screen))
        val end = scene.step(second.seq, scene, null, null, null)
        assertEquals(listOf(SceneRun.Reveal(23), SceneRun.SceneEnds), end)
        val last = back.screen as Playing
        assertFalse(back.reveal(playing, 2, same))
        assertTrue(back.reveal(last, (end.first() as SceneRun.Reveal).seq - firstSeq, same))
        assertFalse(back.reveal(last, 3, same))
        assertFalse(origin.phoneVisible)
        assertEquals(listOf(same, spoken, same), shell.memory?.beats)
        val opened = mutableListOf<Int>()
        val phone = ReturnToPhone<Int>(shell, opened::add)
        val receipt = assertNotNull(phone.present(9, false, 4, emptyList(), false))
        assertEquals(listOf("X", "Y", "X"), receipt.searchNarration)
        assertEquals(listOf(4), opened)
        assertEquals(AwayScene.Haptic.PICK_UP, receipt.haptic)
        assertSame(Closed, back.screen)
        assertFalse(back.pause())
    }

    @Test fun sameHeadingAndCountCannotAuthorizeAnotherShellOrASecondDeparture() {
        val back = capture()
        selected = enter(AwayScene(), 9)
        assertFalse(back.resume())
        assertNull(AwayReturn.capture(shell, 9, saved) { selected })
        selected = origin
        assertFalse(back.resume())
        val other = capture()
        assertTrue(other.resume())
        assertTrue(other.dismiss(other.screen))
        assertTrue(other.dismiss(other.screen))
        val playing = other.screen as Playing
        assertTrue(shell.resume(assertNotNull(shell.leave(9, false))))
        selected = enter(shell, 10)
        assertFalse(other.reveal(playing, 1, spoken))
        assertFalse(other.pause())
        assertEquals(listOf(same), shell.memory?.beats)
    }

    @Test fun lostSelectionOrIndependentProgressRetiresThePresenter() {
        val back = capture()
        assertTrue(back.resume())
        assertTrue(back.dismiss(back.screen))
        assertTrue(back.dismiss(back.screen))
        val shown = back.screen as Playing
        selected = null
        assertFalse(back.reveal(shown, 1, spoken))
        selected = origin
        assertFalse(back.pause())
        assertFalse(back.reveal(shown, 1, spoken))
        val replacement = capture()
        assertTrue(replacement.resume())
        assertTrue(replacement.dismiss(replacement.screen))
        val heading = replacement.screen
        assertTrue(shell.reveal(9, 1, spoken))
        assertFalse(replacement.dismiss(heading))
        assertFalse(replacement.pause())
        assertNull(AwayReturn.capture(shell, 9, saved) { selected })
    }

    @Test fun refusedBeatDoesNotMoveTheOffsetAndOtherModesKeepTheirOwnPaths() {
        val wrong = assertNotNull(AwayReturn.capture(shell, 8, saved) { selected })
        assertTrue(wrong.resume())
        assertTrue(wrong.dismiss(wrong.screen))
        assertTrue(wrong.dismiss(wrong.screen))
        assertFalse(wrong.reveal(wrong.screen as Playing, 1, spoken))
        assertTrue(wrong.pause())
        wrong.retire()
        assertFalse(wrong.resume())
        for (bad in listOf(
            saved.copy(scene = null), saved.copy(scene = Scene(7, 3, 0)), saved.copy(scene = Scene(7, 3, 2)),
            saved.copy(windows = Windows(deadlineMs = 1)), saved.copy(windows = Windows(spanMs = 2)),
            saved.copy(windows = Windows(ring = Ring(3, 2, 1))),
        )) {
            assertNull(AwayReturn.capture(shell, 9, bad) { selected })
        }
        assertEquals(listOf(same), shell.memory?.beats)
    }
}
