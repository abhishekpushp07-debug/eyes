package studio.engine.query

import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.query.CaseFixture.Companion.KEY
import studio.engine.query.CaseFixture.Companion.LINE
import studio.engine.query.CaseFixture.Companion.PHOTO
import studio.engine.query.CaseFixture.Companion.RECEIPT
import studio.engine.query.CaseFixture.Companion.leg
import studio.engine.query.CaseFixture.Companion.option
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.script.model.ir.Grounds
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CaseHeldTest {
    private val case = CaseFixture(listOf(option("He came back", Grounds(listOf(leg(KEY), leg(RECEIPT))))))

    @Test
    fun theStoryWaitsUntilThePapersHaveClosed() {
        case.open().use { time ->
            val session = time.director
            val before = session.state.value
            val sent = mutableListOf<() -> Unit>()
            val table = Cases.Table(null, persistentListOf(KEY, RECEIPT))

            assertTrue(Cases.lay(session, before, table, { sent += it }, { error("It holds") }))
            assertTrue(session.journal.inputs.isEmpty())
            assertEquals(before, session.state.value)

            assertNotNull(sent.singleOrNull())()
            time.advanceUntilIdle()
            assertNull(session.state.value.interaction)
        }
    }

    /** While the papers close somebody writes, or he puts his phone away. What he said is still said, and once. */
    @Test
    fun whatHeSaidWaitsForTheStoryAndIsSaidOnce() {
        val table = Cases.Table(null, persistentListOf(KEY, RECEIPT))
        for (paused in listOf(false, true)) {
            case.open().use { time ->
                val session = time.director
                val view = session.state.value.view
                val row = view.items(OpContext.InThread(LINE.thread)).first()
                val meanwhile = if (paused) Intent.Pause else Intent.Play(Input.SavePin(LINE.thread, row.seq))
                val sent = mutableListOf<() -> Unit>()
                assertTrue(Cases.lay(session, session.state.value, table, { sent += it }, { error("It holds") }))
                session.intent(meanwhile)
                repeat(TWICE) { sent.single()() }
                time.advanceUntilIdle()
                session.intent(Intent.Resume)
                time.advanceUntilIdle()
                assertNull(session.state.value.interaction, "$meanwhile")
                assertEquals(1, session.journal.inputs.count { it is Input.Submit })
            }
        }
    }

    /** Two quick taps say the same weak table twice, and the second one is still on its way when the first is refused. */
    @Test
    fun twoTapsOnAWeakTableCostOneTry() {
        case.open().use { time ->
            val session = time.director
            val asked = session.state.value
            var refused = 0
            repeat(TWICE) { assertTrue(Cases.lay(session, asked, null, listOf(KEY, PHOTO)) { refused++ }) }
            time.advanceUntilIdle()
            assertEquals(1, session.journal.inputs.count { it is Input.Submit })
            assertEquals(1, refused)
            assertNotNull(session.state.value.interaction)
        }
    }

    /** The evening begins again while the papers close. The same question stands there, and he has said nothing yet. */
    @Test
    fun theSameQuestionOfAnotherPlaybackNeverHearsIt() {
        case.open().use { time ->
            val session = time.director
            val sent = mutableListOf<() -> Unit>()
            val table = Cases.Table(null, persistentListOf(KEY, RECEIPT))
            assertTrue(Cases.lay(session, session.state.value, table, { sent += it }, { error("It holds") }))
            session.intent(Intent.StartEpisode(session.state.value.episode.episode))
            time.advanceUntilIdle()
            listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(OpContext.InThread(LINE.thread)))
                .forEach(time::perform)
            assertNotNull(session.state.value.interaction)
            sent.single()()
            time.advanceUntilIdle()
            assertNotNull(session.state.value.interaction)
            assertTrue(session.journal.inputs.isEmpty())
        }
    }

    @Test
    fun aRefusalComesWithoutWaitingForTheScreen() {
        case.open().use { time ->
            val session = time.director
            val weak = mutableListOf<Cases.Weak>()
            val table = Cases.Table(null, persistentListOf(KEY, RECEIPT, PHOTO))
            assertTrue(Cases.lay(session, session.state.value, table, { error("It does not hold") }, { weak += it }))
            time.advanceUntilIdle()
            assertEquals(listOf<Cases.Weak>(Cases.Weak.Foreign(PHOTO)), weak)
        }
    }

    private companion object {
        const val TWICE = 2
    }
}
