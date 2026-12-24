package studio.ui.phone

import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.PlaceId
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.scene.advanceScene
import studio.ui.phone.scene.sceneUi
import studio.ui.phone.scene.withDirector
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class SceneSessionTest {
    private val place = PlaceId("outside")
    private val beats = listOf("Step", "Wait", "Leave")
    private val home = PhoneUiState<String>(locked = false)
    private val app = PhoneReducer.reduce(home, PhoneAction.OpenApp(NoticePlayback.app, "last"))

    @Test
    fun hurryRevealsOneBeatAndReturningToThePhoneKeepsTheRoute() {
        val line = Op.Say(NoticePlayback.sender, Body.Text("Back"))
        val actions = listOf(Op.Scene(place, beats), Op.Enter(chat), line)
        NoticePlayback(actions, follow = true).use { fixture ->
            fixture.session().use { time ->
                val session = time.director
                val gap =
                    NoticeProgram(actions, follow = true)
                        .title.manifest.pacing.bubbleGapMs
                time.advance(gap.dec())
                val before = session.state.value
                assertNull(app.withDirector(before).scene)
                assertNull(before.director.sceneUi(before.view) { it.value })
                time.advance(TICK)
                val active = app.withDirector(session.state.value)
                assertEquals(place, active.scene)
                revealBeats(time)
                val finished = session.state.value
                assertEquals(
                    beats,
                    finished.director
                        .sceneUi(finished.view) { it.value }
                        ?.beats
                        ?.toList(),
                )
                session.intent(Intent.Hurry)
                time.advance(START)
                val back = session.state.value
                assertNull(active.withDirector(back).scene)
                assertSame(app.stack, active.withDirector(back).stack)
                assertEquals(
                    chat,
                    back.director.notices
                        .single()
                        .context,
                )
            }
        }
    }

    private fun revealBeats(time: VirtualDirector<TitleSession, SessionState>) {
        val session = time.director
        for (count in beats.indices) {
            val frame = session.state.value
            val visible = checkNotNull(frame.director.sceneUi(frame.view) { it.value })
            assertEquals(beats.take(count), visible.beats.toList())
            assertTrue(frame.director.notices.isEmpty())
            session.advanceScene(frame)
            time.advance(START)
        }
    }

    @Test
    fun aSceneWithoutAHeaderStartsAtItsFirstRowAndCannotBorrowTheLastVisit() {
        val actions =
            listOf(
                Op.Scene(place, listOf("Earlier")),
                Op.Enter(chat),
                Op.Say(NoticePlayback.sender, Body.Text("Back")),
                Op.Enter(OpContext.InScene),
                Op.Narrate(beats),
            )
        NoticePlayback(actions).use { fixture ->
            val scene = checkNotNull(fixture.state.sceneUi(fixture.view) { it.value })
            assertEquals(PlaceId("scene"), scene.place)
            assertEquals(beats, scene.beats.toList())
        }
    }

    @Test
    fun repeatedPlaceStartsANewVisit() {
        val last = listOf("Return")
        NoticePlayback(listOf(Op.Scene(place, beats), Op.Scene(place, last))).use { fixture ->
            val view = fixture.view
            val current = fixture.state
            assertEquals(last, current.sceneUi(view) { it.value }?.beats?.toList())
            assertNull(current.copy(locked = true).sceneUi(view) { it.value })
            assertNull(current.copy(revealed = current.revealed.dec()).sceneUi(view) { it.value })
        }
    }

    private companion object {
        const val START = 0L
        const val TICK = 1L
    }
}
