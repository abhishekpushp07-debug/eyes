package studio.ui.settings.panel

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import studio.panel.PanelYes
import studio.script.model.seal.Invitation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Single signs of a made-up code.
internal class DoorScreenTest {
    private val mine = Invitation.create(DOOR, ByteArray(Invitation.RANDOM_BYTES) { it.toByte() })
    private val shown = mine.shown
    private var knocks = 0
    private var fits = true
    private var agreed: PanelYes? = null
    private val door = door()

    private fun door(before: PanelYes = PanelYes()) =
        DoorState(before) { invitation, yes ->
            knocks++
            if (fits && invitation.shown == shown) agreed = yes
            fits
        }

    @Test
    fun aWholePastedMessageGivesItsCode() {
        door.write("Hello!\nHere is your way in: $shown\nTell me on Sunday how it was.")
        assertEquals(shown, door.typed.text.toString())
        assertEquals(CodeSays.Whole, door.says)
        door.write("")
        door.write(shown.lowercase().replace("-", ""))
        assertEquals(shown, door.typed.text.toString())
    }

    @Test
    fun aMessageWithoutACodeChangesNothingAndIsToldSo() {
        door.write(shown.dropLast(1))
        door.write("Tell me on Sunday how it was, will you?")
        assertEquals(shown.dropLast(1), door.typed.text.toString())
        assertEquals(CodeSays.NotThere, door.says)
        door.write(shown)
        door.write("${shown}7")
        assertEquals(shown to CodeSays.Whole, door.typed.text.toString() to door.says)
    }

    @Test
    fun threeWrongCodesGiveThreeSentences() {
        val sentences = mutableListOf<CodeSays>()
        door.write(shown.take(SHORT))
        sentences += door.says
        val last = if (shown.last() == '0') '1' else '0'
        door.write(shown.dropLast(1) + last)
        sentences += door.says
        fits = false
        door.promise = true
        door.write(shown)
        runBlocking { door.knock() }
        sentences += door.says
        assertEquals(listOf(CodeSays.More(REST), CodeSays.Slip, CodeSays.OtherBuild), sentences)
        assertEquals(sentences.size, sentences.map(PanelKeys::of).toSet().size)
        assertEquals(DoorStep.SHUT to null, door.step to agreed)
        door.write(shown.dropLast(1))
        assertEquals(CodeSays.More(1), door.says, "the old answer goes when he types on")
    }

    @Test
    fun aSlipIsSaidWhileHeTypes() {
        door.write(shown.take(SHORT) + "U")
        assertEquals(CodeSays.Slip, door.says)
    }

    @Test
    fun anUnfinishedCodeIsPointedAtOnlyWhenHeTriesTheDoor() {
        door.promise = true
        door.write(shown.take(SHORT))
        assertFalse(door.wantsCode)
        runBlocking { door.knock() }
        assertEquals(true to 0, door.wantsCode to knocks)
        door.write(shown.take(SHORT + 1))
        assertFalse(door.wantsCode)
    }

    @Test
    fun withoutThePromiseTheDoorStaysShutAndSaysWhy() {
        door.write(shown)
        assertFalse(door.wantsPromise, "nobody is told off before he has tried")
        runBlocking { door.knock() }
        assertTrue(door.wantsPromise)
        assertEquals(DoorStep.SHUT to 0, door.step to knocks)
        door.promise = true
        assertFalse(door.wantsPromise)
        runBlocking { door.knock() }
        assertEquals(DoorStep.OPEN to 1, door.step to knocks)
    }

    @Test
    fun theCountsAreANoUntilHeSaysYes() {
        door.write(shown)
        door.promise = true
        runBlocking { door.knock() }
        assertEquals(PanelYes(promise = WORDING), agreed)
        val again = door(before = PanelYes(promise = WORDING, road = 1))
        assertTrue(again.promise)
        again.counts = true
        again.write(shown)
        runBlocking { again.knock() }
        assertEquals(PanelYes(WORDING, WORDING, road = 1), agreed)
        assertFalse(door(before = PanelYes(promise = WORDING + 1)).promise, "other words are asked again")
    }

    @Test
    fun aDoorLeftHalfwayIsShutAgain() {
        val left = DoorState { _, _ -> throw CancellationException("left") }
        left.write(shown)
        left.promise = true
        assertFailsWith<CancellationException> { runBlocking { left.knock() } }
        assertEquals(DoorStep.SHUT to CodeSays.Whole, left.step to left.says)
        assertNull(agreed)
    }

    @Test
    fun whileTheSealIsCheckedTheCodeStaysAsItIs() {
        lateinit var busy: DoorState
        busy =
            DoorState { _, _ ->
                busy.write("")
                fits
            }
        busy.write(shown)
        busy.promise = true
        runBlocking { busy.knock() }
        assertEquals(DoorStep.OPEN to shown, busy.step to busy.typed.text.toString())
    }

    @Test
    fun theCodeIsSaidInGroups() {
        door.write(shown.take(SHORT))
        assertEquals("${shown.take(GROUP)}, ${shown.drop(GROUP + 1).take(2)}", door.spoken)
        door.write(shown)
        assertEquals(shown.replace("-", ", "), door.spoken)
    }

    private companion object {
        const val DOOR = 7
        const val GROUP = 4

        /** One group, its dash and two signs. */
        const val SHORT = 7
        const val REST = 10
    }
}

/** What a keyboard does when this text is put in the place of the old one. */
@Suppress("MagicNumber") // The first sign.
internal fun DoorState.write(text: String): Unit =
    typed.edit {
        replace(0, length, text)
        with(tidy) { transformInput() }
    }
