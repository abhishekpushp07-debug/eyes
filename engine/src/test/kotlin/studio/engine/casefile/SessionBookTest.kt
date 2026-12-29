package studio.engine.casefile

import kotlinx.coroutines.launch
import studio.engine.SaveRig
import studio.engine.query.CaseFixture
import studio.engine.query.CaseFixture.Companion.KEY
import studio.engine.query.CaseFixture.Companion.LINE
import studio.engine.query.CaseFixture.Companion.leg
import studio.engine.query.CaseFixture.Companion.option
import studio.engine.query.Cases
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.script.model.ir.Grounds
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class SessionBookTest {
    @Test
    fun aRealSessionHasTheSameEveningBeforeAndAfterARestart() {
        val case = CaseFixture(listOf(option("He came back", Grounds(listOf(leg(KEY), leg(LINE))))))
        case.saved().use { rig ->
            val session = case.reopen(rig)
            val open = session.state.value
            assertTrue(
                assertNotNull(rig.book(session, open))
                    .chapters
                    .last()
                    .answers
                    .isEmpty(),
            )
            assertTrue(Cases.lay(session, open, null, listOf(LINE, KEY)) {})
            rig.time.advance(CaseFixture.LONG)
            val ended = session.state.value
            assertEquals(SessionStatus.EPISODE_ENDED, ended.status)
            val before = assertNotNull(rig.book(session, ended)).chapters.single()
            assertEquals(
                "So he came back.",
                before.answers
                    .single()
                    .answer.asked,
            )
            assertEquals(
                "${LINE.fragment}, Paper KEY",
                before.answers
                    .single()
                    .answer.said,
            )
            assertEquals(listOf(KEY.id), before.answers.single().exhibits)
            rig.close(session)
            val later = rig.open()
            assertEquals(before, assertNotNull(rig.book(later, later.state.value)).chapters.single())
            assertNull(rig.book(later, later.state.value.copy(playback = ended.playback.dec())), "a run that is over")
        }
    }

    private fun SaveRig.book(
        session: TitleSession,
        frame: SessionState,
    ): Book? {
        var book: Book? = null
        time.scope.launch { book = session.book(frame) }
        time.advance(CaseFixture.LONG)
        return book
    }
}
