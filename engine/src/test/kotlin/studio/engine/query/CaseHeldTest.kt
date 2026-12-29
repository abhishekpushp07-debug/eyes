package studio.engine.query

import kotlinx.collections.immutable.persistentListOf
import studio.engine.query.CaseFixture.Companion.KEY
import studio.engine.query.CaseFixture.Companion.PHOTO
import studio.engine.query.CaseFixture.Companion.RECEIPT
import studio.engine.query.CaseFixture.Companion.leg
import studio.engine.query.CaseFixture.Companion.option
import studio.script.model.ir.Grounds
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
}
