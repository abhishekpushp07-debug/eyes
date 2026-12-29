package studio.engine.sitting

import kotlinx.collections.immutable.toPersistentMap
import studio.engine.vm.Input
import studio.engine.world.Carry
import studio.engine.world.Inventory
import studio.engine.world.PinState
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.ThreadId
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
        assertEquals(setOf("paper:register"), lines.mapTo(mutableSetOf(), voices()::of))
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
        assertEquals(listOf("nell", "paper:register", "nell"), voices().each(row))
        assertEquals(listOf("nell"), voices().each(fromChat))
        val set =
            Target.Against(
                ClaimId("open"),
                SetOf(setOf(Phrase(fromNumber, "the key"), Stretch(register, FIRST, SECOND))),
            )
        assertEquals(listOf("number:caller", "paper:register"), voices().each(set))
    }

    @Test
    fun aMessageNobodyHasSeenYetHasNoSpeaker() {
        assertNotEquals("nell", voices(revealed = FIRST).of(fromGroup))
        assertNotEquals("nell", voices(revealed = FIRST).of(Target.Pin(PinId("P01"))))
    }

    /** Pins cut in an earlier episode. Their messages are not in this one, only the chat they were cut from is known. */
    private fun carried(
        vararg sources: Pair<String, ThreadId>,
        declared: Map<String, String> = emptyMap(),
    ): Voices {
        val pins =
            sources.associate { (pin, thread) ->
                PinId(pin) to PinState(EARLIER, "message(${thread.value}, 10:03, \"Ask her\")")
            }
        val carry = Carry(inventory = Inventory(pins.toPersistentMap()))
        return Voices(
            Room(listOf(enter(direct), says(kit, "Hello."), Op.Lock("End", true)), carry = carry).frame(),
            declared,
        )
    }

    @Test
    fun aPinOfAnEarlierEpisodeCutFromANumberKeepsTheNumber() {
        val sources = arrayOf("P02" to number, "P03" to second, "P04" to desk)
        val declared = mapOf("P02" to "nell", "P03" to "nell", "P04" to "nell", "P05" to "nell")
        val voices = carried(*sources, declared = declared)
        val all = listOf("P02", "P03", "P04").map { voices.of(Target.Pin(PinId(it))) }
        assertEquals(all.size, all.toSet().size)
        assertTrue(all.none { it == "nell" || voices.label(it) != null })
        val held = carried(*sources, "P05" to direct, declared = declared + mapOf("caller" to "P05"))
        assertEquals("nell", held.of(Target.Pin(PinId("P02"))))
    }

    @Test
    fun twoPinsOfAnEarlierEpisodeCutFromOneChatAreOneVoice() {
        val voices = carried("P01" to direct, "P02" to direct)
        assertEquals(listOf("nell", "nell"), listOf("P01", "P02").map { voices.of(Target.Pin(PinId(it))) })
    }

    @Test
    fun aWholeMessageIsMeantBeforeAnotherThatHoldsItsWords() {
        val ops =
            listOf(
                enter(desk),
                says(nell, "Now I know nothing."),
                says(chair, "No."),
                says(kit, "no"),
                Op.Lock("End", true),
            )
        val voices = Voices(Room(ops).frame(), emptyMap())
        val expected = mapOf("No." to "chair", "NO." to "chair", "no" to "kit", "know nothing" to "nell")
        for ((words, voice) in expected) assertEquals(voice, voices.of(Target.Message(desk, words)), words)
        // The compiler writes the words of a message without its stops and capitals.
        val folded = Voices(Room(ops - ops[KIT]).frame(), emptyMap())
        assertEquals("chair", folded.of(Target.Message(desk, "no")))
    }

    @Test
    fun aVowelSignMakesAnotherWord() {
        val father = says(chair, "उसके पिता घर पर हैं")
        val husband = says(nell, "उसके पति घर पर हैं")
        val room = Room(listOf(enter(desk), father, husband, Op.Lock("End", true)))
        val voices = Voices(room.frame(), emptyMap())
        assertEquals("nell", voices.of(Target.Message(desk, "उसके पति घर पर हैं")))
        assertEquals("nell", voices.of(Target.Message(desk, "पति")))
        assertNotEquals("chair", Voices(room.frame(FIRST), emptyMap()).of(Target.Message(desk, "पति")))
    }

    @Test
    fun aPaperNamesNobodyHeHasNotMet() {
        val declared = mapOf("letter" to "nell", "note" to "kit")
        val letter = Target.File(AssetId("letter"))
        assertNull(voices(declared, revealed = NOBODY).let { it.label(it.of(letter)) })
        assertEquals("Nell", voices(declared, revealed = FIRST).let { it.label(it.of(letter)) })
        val number = Room(listOf(enter(second), says(nell, "Do not call."), says(chair, "No."), Op.Lock("End", true)))
        val voices = Voices(number.frame(), declared)
        assertEquals("nell", voices.of(letter))
        assertNull(voices.label("nell"))
        assertNull(voices(declared).let { it.label(it.of(Target.File(AssetId("note")))) })
    }

    @Test
    fun anIdIsNeverTakenForSomebody() {
        val things = listOf(Target.File(AssetId("nell")), Target.File(AssetId("desk")), Target.Thread(desk), fromChat)
        assertEquals(things.size, things.map(voices()::of).toSet().size)
    }

    private companion object {
        const val NOBODY = 0
        const val FIRST = 1
        const val KIT = 3
        const val EARLIER = 4
        const val SECOND = 2
        const val TWO_NUMBERS = 2
    }
}
