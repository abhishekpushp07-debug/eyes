package studio.engine.sitting

import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.ir.ClaimId
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.Phrase
import studio.script.model.ir.SetOf
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class VoicesTest {
    private val ops =
        listOf(
            enter(direct),
            says(nell, "I closed at six.", "10:00"),
            Op.Grant(PinId("P01")),
            enter(desk),
            says(nell, "The key was in my bag.", "10:01"),
            says(chair, "Go on.", "10:02"),
            enter(number),
            says(caller, "Ask her about the key.", "10:03"),
            Op.Grant(PinId("P02")),
            enter(second),
            says(nell, "Do not call this number.", "10:04"),
            says(ash, "Who is this?", "10:05"),
            enter(direct),
            says(nell, "It was my number.", "10:06"),
            Op.Grant(PinId("P07")),
            Op.Lock("End", true),
        )
    private val pins =
        mapOf(
            "P01" to "message(nell, 10:00, \"I closed\")",
            "P02" to "message(caller-line, 10:03, \"Ask her\")",
            "P07" to "",
            "P08" to "",
        )
    private val room = Room(ops, pins = pins)
    private val register = AssetId("register")
    private val fromChat = Target.Message(direct, "I closed at six.")
    private val fromGroup = Target.Message(desk, "The key was in my bag.")
    private val fromNumber = Target.Message(number, "Ask her about the key.")
    private val fromSecond = Target.Message(second, "Do not call this number.")

    private fun voices(
        declared: Map<String, String> = emptyMap(),
        revealed: Int = room.world.seq,
    ) = Voices(room.frame(revealed), declared)

    @Test
    fun onePersonIsOneVoiceInAChatInAGroupAndOnAPinCutFromTheMessage() {
        val voices = voices()
        assertEquals("nell", voices.of(fromChat))
        assertEquals("nell", voices.of(fromGroup))
        assertEquals("nell", voices.of(Target.Pin(PinId("P01"))))
        assertEquals("nell", voices.of(Target.Thread(direct)))
        assertEquals("chair", voices.of(Target.Message(desk, "go on")))
        assertEquals("Nell", voices.label("nell"))
    }

    @Test
    fun aPaperIsOneVoiceUnlessTheWriterGivesItSomebodys() {
        val lines = listOf(Target.Line(register, FIRST), LogRowTarget(register, SECOND), Target.File(register))
        assertEquals(setOf("register"), lines.mapTo(mutableSetOf(), voices()::of))
        val signed = voices(mapOf("register" to "nell", "P01" to "chair"))
        assertEquals(setOf("nell"), lines.mapTo(mutableSetOf(), signed::of))
        assertEquals("chair", signed.of(Target.Pin(PinId("P01"))))
        assertNotEquals(voices().of(Target.Thread(desk)), voices().of(fromGroup))
    }

    @Test
    fun aNumberIsAVoiceOfItsOwnUntilHeHoldsThePinThatNamesIt() {
        room.play(Input.Send)
        val declared = mapOf("caller" to "P07", second.value to "P07", "P02" to "nell", "P07" to "nell")
        val drop =
            room.world.inventory.pins
                .getValue(PinId("P07"))
                .grantedSeq
        val before = voices(declared, drop.dec())
        val cut = Target.Pin(PinId("P02"))
        val hidden = listOf(fromNumber, cut, Target.Thread(number), fromSecond).map(before::of)
        assertEquals(TWO_NUMBERS, hidden.toSet().size)
        assertTrue(hidden.all { before.label(it) == null })
        assertEquals("nell", before.of(fromChat))
        assertEquals("ash", before.of(Target.Message(second, "Who is this?")))
        val after = voices(declared, drop)
        for (item in listOf(fromNumber, fromSecond, cut)) assertEquals("nell", after.of(item))
        assertEquals("Nell", after.label("nell"))
    }

    @Test
    fun noNameThatTheWriterDeclaredTooEarlyIsEverUsed() {
        val unseen = mapOf("letter" to "P08", "note" to "P08", "P08" to "nell")
        val voices = voices(unseen + mapOf("caller" to "nell", second.value to "nell"))
        val papers = listOf("letter", "note").map { Target.File(AssetId(it)) }
        val all = (papers + listOf(fromNumber, fromSecond, fromChat)).map(voices::of)
        assertEquals(all.size, all.toSet().size)
        assertTrue(all.dropLast(FIRST).all { voices.label(it) == null })
        assertNull(voices.label("caller"))
        assertNull(voices.label("P08"))
    }

    @Test
    fun aRowOfProofsHasTheVoicesOfItsItemsInOrder() {
        val row = Target.Against(ClaimId("open"), Target.Sequence(listOf(fromChat, Target.File(register), fromGroup)))
        assertEquals(listOf("nell", "register", "nell"), voices().each(row))
        assertEquals(listOf("nell"), voices().each(fromChat))
        val set =
            Target.Against(
                ClaimId("open"),
                SetOf(setOf(Phrase(fromNumber, "the key"), Stretch(register, FIRST, SECOND))),
            )
        assertEquals(listOf("number:caller", "register"), voices().each(set))
    }

    @Test
    fun aMessageNobodyHasSeenYetHasNoSpeaker() {
        assertNotEquals("nell", voices(revealed = FIRST).of(fromGroup))
        assertNotEquals("nell", voices(revealed = FIRST).of(Target.Pin(PinId("P01"))))
    }

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
        const val TWO_NUMBERS = 2
    }
}
