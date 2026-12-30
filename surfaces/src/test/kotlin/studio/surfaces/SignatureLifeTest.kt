package studio.surfaces

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.Target
import studio.surfaces.AtTheDesk.LONG
import studio.surfaces.AtTheDesk.MONDAY
import studio.surfaces.AtTheDesk.ONE
import studio.surfaces.AtTheDesk.OPENED
import studio.surfaces.AtTheDesk.SHORT
import studio.surfaces.card.HeavyChoice
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What becomes of his name when the phone goes dark, dies or goes on without him. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SignatureLifeTest {
    /** The phone goes dark under his thumb. Half a name is none, and it does not wait for him to go on. */
    @Test
    fun theLockComesWhileHeWritesHisName() =
        office {
            write(MONDAY, OPENED)
            reach()
            screen.resting(signature()) {
                lie(HeavyChoice.HOLD_MS - SHORT)
                covered = true
                lie(LONG)
                covered = false
                lie(LONG)
            }
            assertNull(signed())
            assertNotNull(line("Sign"), "The thumb of before asks for nothing now")
            hold(HeavyChoice.HOLD_MS - ONE)
            assertNull(signed(), "It is written from its first letter")
            hold(HeavyChoice.HOLD_MS)
            assertNotNull(signed())
        }

    /** Half a name is on no disk. All his ink is. */
    @Test
    fun thePhoneDiesWhileHeWritesHisName() {
        val disk = HearingStorage()
        office(disk) {
            write(MONDAY, OPENED)
            reach()
            screen.resting(signature()) {
                lie(HeavyChoice.HOLD_MS - SHORT)
                desk.die()
            }
        }
        office(disk) {
            assertNull(signed())
            assertEquals(listOf(MONDAY, OPENED), desk.written)
            reach()
            hold(HeavyChoice.HOLD_MS - ONE)
            assertNull(signed())
            hold(HeavyChoice.HOLD_MS)
            lie(LONG)
            assertEquals(ONE, taken.size)
        }
    }

    /** He has signed and nobody has taken it yet. The page is there again with every line, and he signs it once more. */
    @Test
    fun thePhoneDiesUnderHisSignature() {
        val disk = HearingStorage()
        office(disk) {
            write(MONDAY, OPENED)
            reach()
            hold(HeavyChoice.HOLD_MS)
            assertNotNull(signed())
            desk.die()
            assertTrue(taken.isEmpty())
        }
        office(disk) {
            assertNull(signed(), "Nobody has it, so it is not said to be signed")
            assertEquals(listOf(MONDAY, OPENED), desk.written)
            lie(LONG)
            assertTrue(taken.isEmpty(), "and nobody gives it for him")
            reach()
            hold(HeavyChoice.HOLD_MS)
            lie(LONG)
            assertEquals<List<Target>>(listOf(ClauseTarget(listOf("monday", "opened"))), taken)
        }
        office(disk, asked = false) { assertNull(desk.state.interaction, "What was given stays given") }
    }

    /** Whoever signs and turns away has given it. He is not asked for it again when he comes back. */
    @Test
    fun whoSignsAndGoesHasGivenIt() =
        office {
            write(MONDAY, OPENED)
            reach()
            hold(HeavyChoice.HOLD_MS)
            assertTrue(taken.isEmpty())
            screen.back()
            assertEquals(ONE, taken.size)
            lie(LONG)
            assertEquals(ONE, taken.size)
        }

    /** Android ends only what it has stopped before. His name stood there, so tomorrow it is signed, and he is not asked for it again. */
    @Test
    fun whoSignsAndPutsThePhoneAwayHasSigned() {
        val disk = HearingStorage()
        office(disk) {
            write(MONDAY, OPENED)
            reach()
            hold(HeavyChoice.HOLD_MS)
            assertTrue(taken.isEmpty())
            screen.putAway()
            desk.settle()
            assertNull(desk.state.interaction, "It is given before the phone is quiet")
            desk.die()
        }
        office(disk, asked = false) { assertNull(desk.state.interaction, "What was given stays given") }
    }

    /** The same with half a name. Tomorrow the pen lies over the line, and the line says what it waits for. */
    @Test
    fun whoIsInterruptedInTheMiddleOfHisNameSeesThatNothingIsSigned() {
        val disk = HearingStorage()
        office(disk) {
            write(MONDAY, OPENED)
            reach()
            screen.resting(signature()) {
                lie(HeavyChoice.HOLD_MS - SHORT)
                screen.putAway()
                desk.die()
            }
            assertTrue(taken.isEmpty(), "Half a name is given to nobody")
        }
        office(disk) {
            assertNull(signed())
            assertEquals(listOf(MONDAY, OPENED), desk.written)
            reach()
            val _ = heard("Sign")
        }
    }

    /** The story publishes while the page lies still: his name stays, and it is handed in once. */
    @Test
    fun theStoryMayGoOnWhileThePageLiesStill() =
        office {
            write(MONDAY, OPENED)
            reach()
            hold(HeavyChoice.HOLD_MS)
            val before = desk.state
            desk.session.intent(Intent.SetPace(Pace.FAST))
            desk.settle()
            assertTrue(before !== desk.state)
            assertNotNull(signed())
            lie(LONG)
            assertEquals(ONE, taken.size)
        }

    /** He signs, and the phone takes the page away before it is handed in: his name was under it, so it is given, and once. */
    @Test
    fun hisNameIsNotLostWhenThePageIsTakenAway() =
        office {
            write(MONDAY, OPENED)
            reach()
            hold(HeavyChoice.HOLD_MS)
            covered = true
            lie(ONE.toLong())
            desk.settle()
            assertNull(desk.state.interaction)
            covered = false
            lie(LONG)
            assertTrue(taken.isEmpty(), "He signs once")
            assertNotNull(signed(), "and sees his name under it")
        }
}
