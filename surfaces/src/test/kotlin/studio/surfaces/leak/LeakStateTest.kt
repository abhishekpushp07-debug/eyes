package studio.surfaces.leak

import androidx.compose.ui.graphics.Color
import org.junit.Test
import studio.engine.vm.Input
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.Target
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame

/** The strip on his messages: laid, lifted, named, left and found again. */
@Suppress("MagicNumber") // Places and sizes of the sample.
internal class LeakStateTest {
    private val sample = LeakSample()
    private val leak = sample.leak
    private val nine = sample.mine.first()
    private val ten = sample.mine.last()

    private fun LeakState.inBoth(): List<Pair<String, String>> =
        same.map { leak.came.words.substring(it.here) to checkNotNull(under).words.substring(it.there) }

    @Test
    fun itLiesOnOneMessageAndLightsWhatBothSay() {
        val state = LeakState(leak)
        assertEquals(emptyList(), state.inBoth())
        state.touch(nine)
        assertEquals(listOf("Under the old lamp." to "Under the old lamp."), state.inBoth())
        assertEquals("Under the old lamp.", state.both)
        state.touch(ten)
        assertEquals(ten, state.under, "The strip moves; there is only one")
        assertEquals(emptyList(), state.inBoth(), "No fit is no less than that: he sees it himself")
        state.touch(ten)
        assertNull(state.under)
    }

    @Test
    fun aMessageOfSomebodyElseTakesNoStrip() {
        val state = LeakState(leak)
        state.lay(nine)
        state.lay(nine.copy(words = "Under the old lamp"))
        assertEquals(nine, state.under)
    }

    @Test
    fun heLetsGoAndTheMessageUnderItsMiddleTakesIt() {
        val state = LeakState(leak)
        val travel = StripTravel(state)
        travel.settle(rest = 0f, height = 40f, mapOf(nine to 60f..140f, ten to 150f..230f))
        assertEquals(0f, travel.top())
        travel.take()
        travel.pull(100f)
        travel.drop()
        assertEquals(nine to 100f, state.under to travel.top(), "It does not jump while it is let go")
        travel.pull(24f)
        travel.drop()
        assertNull(state.under, "Between two of them it lies on neither")
        travel.pull(10f)
        travel.drop()
        assertEquals(ten, state.under)
        travel.settle(rest = 160f, height = 40f, emptyMap())
        travel.part = 0.5f
        assertEquals(147f, travel.top())
        travel.part = StripTravel.END
        assertEquals(160f, travel.top())
    }

    @Test
    fun heComesBackAndItLiesWhereHeLeftIt() {
        val desk = LeakDesk()
        val state = desk.open(leak, null)
        state.lay(ten)
        assertSame(state, desk.open(leak, null), "He went to read a chat")
        val other = leak.copy(came = leak.came.copy(words = "Behind the drying shed."))
        assertNotSame(state, desk.open(other, null), "Another question begins with an empty strip")
        assertEquals(ten, LeakDesk().open(leak, ten.seq).under, "The app was closed in between")
        assertNull(LeakDesk().open(leak, 77).under)
    }

    @Test
    fun hisMessageAndAFaceAreWhatTheEngineCanCheck() {
        assertEquals(Input.Submit(4, Target.Message(nine.on, ""), nine.seq), sample.page.mine(nine))
        val face = LeakSample(people = 1).page
        assertEquals(face.faces.single().id, (face.face(face.faces.single().id).target as ContactTarget).id)
    }

    @Test
    fun onlySharedWordsKeepTheirInk() {
        val ink = Color.Black
        assertEquals(emptyList(), "one two".inked(null, ink).spanStyles)
        val pale = "one two".inked(emptyList(), ink).spanStyles.single()
        assertEquals(0 to 7, pale.start to pale.end)
        val lit = "one two".inked(listOf(4..6), ink).spanStyles.last()
        assertEquals(Triple(4, 7, ink), Triple(lit.start, lit.end, lit.item.color))
    }
}
