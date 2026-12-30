package studio.surfaces

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.Target
import studio.surfaces.AtTheDesk.LEAVE
import studio.surfaces.AtTheDesk.LONG
import studio.surfaces.AtTheDesk.MONDAY
import studio.surfaces.AtTheDesk.ONE
import studio.surfaces.AtTheDesk.OPENED
import studio.surfaces.AtTheDesk.SHORT
import studio.surfaces.AtTheDesk.STILL
import studio.surfaces.AtTheDesk.TUESDAY
import studio.surfaces.AtTheDesk.WHICH_DAY
import studio.surfaces.card.HeavyChoice
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** He puts his name under it: at the lock and key office, before an officer who wants to hear what he did. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SignatureLineTest {
    @Test
    fun aFrameTooEarlyIsNoSignature() =
        office {
            write(MONDAY, OPENED)
            reach()
            hold(HeavyChoice.HOLD_MS - ONE)
            assertNull(signed())
            lie(LONG)
            assertTrue(taken.isEmpty())
            assertNotNull(line("Yes, sign"), "Whoever cannot hold is asked instead")
        }

    /** His name stands, then the page lies still, and only then somebody speaks. */
    @Test
    fun whoeverHoldsSignsAndNobodySpeaksIntoIt() =
        office {
            write(MONDAY, OPENED)
            reach()
            hold(HeavyChoice.HOLD_MS)
            val name = assertNotNull(signed())
            assertEquals(LiveRegionMode.Polite, name.config.getOrNull(SemanticsProperties.LiveRegion), "it is read out")
            lie(STILL - SHORT)
            assertTrue(taken.isEmpty(), "too early")
            lie(SHORT + SHORT)
            assertEquals(listOf<Target>(ClauseTarget(listOf("monday", "opened"))), taken)
            lie(LONG)
            assertEquals(ONE, taken.size, "he signs once")
        }

    /** A hand that cannot rest, and an ear that is read to. */
    @Test
    fun twoTouchesSignToo() =
        office {
            write(MONDAY, OPENED)
            reach()
            assertNotNull(line("Sign")).activate()
            assertNull(signed())
            assertNotNull(line("Yes, sign")).activate()
            assertNotNull(signed())
            lie(LONG)
            assertEquals(ONE, taken.size)
        }

    /** What the phone's own reader finds at the foot of the page, from the first touch to his name. */
    @Test
    fun allOfItIsReadAloud() =
        office {
            write(LEAVE, OPENED)
            heard("Sign").also { reach() }
            heard("Sign").activate()
            heard("Yes, sign").activate()
            heard(WHICH_DAY)
            write(MONDAY)
            reach()
            heard("Sign").activate()
            heard("Yes, sign").activate()
            heard(assertNotNull(signed()).description)
            assertEquals(emptyList(), screen.unheard())
        }

    /** While a line is open the first touch only brings the pen: nobody signs a page he is still writing. */
    @Test
    fun theFirstTouchBringsThePen() =
        office {
            write(MONDAY)
            assertTrue(offers(OPENED))
            hold(HeavyChoice.HOLD_MS)
            assertNull(signed())
            assertFalse(offers(OPENED), "the slip is gone")
            assertNotNull(line("Sign"))
        }

    @Test
    fun whatThePaperMissesStandsAtItsLineAndTheLineLiesOpen() =
        office {
            write(LEAVE, OPENED)
            reach()
            hold(HeavyChoice.HOLD_MS)
            assertNull(signed())
            lie(LONG)
            assertTrue(taken.isEmpty())
            val note = assertNotNull(line(WHICH_DAY))
            assertEquals(LiveRegionMode.Polite, note.config.getOrNull(SemanticsProperties.LiveRegion))
            assertEquals("Line 1. Empty.", open())
            assertTrue(note.boundsInRoot.top < assertNotNull(line("Line 2. $OPENED")).boundsInRoot.top)
            write(MONDAY)
            assertNull(line(WHICH_DAY), "He has said it")
            reach()
            hold(HeavyChoice.HOLD_MS)
            assertNotNull(signed())
        }

    @Test
    fun nobodySignsAnEmptyPage() =
        office {
            reach()
            hold(HeavyChoice.HOLD_MS)
            assertNull(signed())
            assertEquals("Line 1. Empty.", open())
            assertNotNull(line("Which day was it?") ?: line("Nothing is written here yet."))
        }

    /** The officer pushes it back. It is the page he gave, dry, and his name is not under it. */
    @Test
    fun aPagePushedBackIsUnsignedAndDry() =
        office {
            write(MONDAY)
            reach()
            hold(HeavyChoice.HOLD_MS)
            lie(LONG)
            assertEquals(ONE, taken.size)
            assertNull(signed())
            assertNotNull(line("Line 1. $MONDAY"))
            assertNotNull(line("Line 1. $MONDAY")).activate()
            write(TUESDAY)
            assertEquals(listOf("~$MONDAY", TUESDAY), desk.written)
        }

    /** Every line was written, so the pen lies on the signature again. The hold of before does not count for this one. */
    @Test
    fun aFullPagePushedBackIsNotSignedByATouch() =
        office {
            write(MONDAY, LEAVE, "It was empty.", "I knew.")
            hold(HeavyChoice.HOLD_MS)
            lie(LONG)
            assertEquals(ONE, taken.size)
            assertNull(signed())
            hold(SHORT)
            assertNull(signed())
            lie(LONG)
            assertEquals(ONE, taken.size)
        }
}
