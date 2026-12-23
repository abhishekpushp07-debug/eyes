package studio.ui.phone

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.notify.trackReadExposure
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class ReadExposureTest {
    private val message = Op.Say(NoticePlayback.sender, Body.Text("Message"))

    @Test
    fun onlyUninterruptedExposureCountsAndScrollingClearsTheRest() {
        val ops = listOf(Op.Enter(chat)) + List(COUNT) { message }
        NoticePlayback(ops, follow = true).use { fixture ->
            fixture.session().use { time ->
                val session = time.director
                time.advance(START)
                session.intent(Intent.SetPace(Pace.INSTANT))
                session.intent(
                    Intent.Unlock(
                        session.state.value.director.notices
                            .single(),
                    ),
                )
                time.advanceUntilIdle()
                val version = session.state.value.playback
                val rows =
                    session.state.value.view
                        .items(chat)
                        .map { it.seq.toLong() }
                assertEquals(COUNT, rows.size)
                val shown = MutableStateFlow(rows.take(VISIBLE).toSet() + Long.MAX_VALUE)
                time.scope.launch { session.trackReadExposure(chat.id, version, time.clock, shown) }
                time.advance(DWELL.dec())
                session.intent(Intent.Pause)
                time.advance(DWELL)
                session.intent(Intent.Resume)
                time.advance(DWELL.dec())
                assertTrue(
                    session.state.value.readThrough
                        .isEmpty(),
                )
                time.advance(TICK)
                assertEquals(VISIBLE, session.state.value.readThrough[chat.id])
                shown.value = rows.takeLast(REMAINDER).toSet()
                time.advance(DWELL)
                assertEquals(COUNT, session.state.value.readThrough[chat.id])
            }
        }
    }

    private companion object {
        const val START = 0L
        const val DWELL = 300L
        const val TICK = 1L
        const val COUNT = 5
        const val VISIBLE = 3
        const val REMAINDER = COUNT - VISIBLE
    }
}
