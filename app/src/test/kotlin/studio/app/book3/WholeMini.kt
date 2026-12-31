package studio.app.book3

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.serialization.json.Json
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val A_WHILE_MS = 60_000L
private const val MOST_STEPS = 200

/** Five questions of the practice title answered right, three wrong proofs for the sixth, and its page. */
private const val WHOLE_ROAD = """
{"type":"choose","interaction":0,"option":0}
{"type":"choose","interaction":1,"option":0}
{"type":"submit","interaction":2,"target":{"type":"time","from":"23:48","to":"23:48"}}
{"type":"submit","interaction":3,"target":{"type":"hotspot","asset":"return-gate","region":"hatch"}}
{"type":"submit","interaction":4,"target":{"type":"text","folded":"hatch"}}
{"type":"save","thread":"nell","seq":9}
{"type":"present","interaction":5,"pin":"saved:nell:9:1"}
{"type":"save","thread":"nell","seq":14}
{"type":"present","interaction":5,"pin":"saved:nell:14:1"}
{"type":"present","interaction":5,"pin":"P02"}
{"type":"fill","page":0,"values":[0,1]}
"""

/** The whole first episode, by somebody who reads on as soon as something new stands there. */
internal fun TestScope.readsToTheEnd(session: TitleSession) {
    session.intent(Intent.SetPace(Pace.FAST))
    session.intent(Intent.DismissRecap(session.state.value.playback))
    for (input in WHOLE_ROAD.trim().lines()) {
        readsOn(session)
        session.intent(Intent.Play(Json.decodeFromString(Input.serializer(), input)))
    }
    readsOn(session)
    assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun TestScope.readsOn(session: TitleSession) {
    repeat(MOST_STEPS) {
        testScheduler.advanceTimeBy(A_WHILE_MS)
        assertNull(session.state.value.lastRejection)
        val screen = session.state.value.director
        val notice = screen.notices.lastOrNull()
        when {
            screen.locked -> session.intent(Intent.Unlock(notice))
            screen.ready != null -> session.intent(Intent.Play(Input.Send))
            screen.mode == DirectorMode.WAITING_FOCUS && notice != null -> session.intent(Intent.Focus(notice.context))
            else -> return
        }
    }
}
