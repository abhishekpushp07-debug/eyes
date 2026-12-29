package studio.engine.sitting

import kotlinx.collections.immutable.persistentMapOf
import studio.engine.vm.Input
import studio.engine.world.Carry
import studio.engine.world.Inventory
import studio.engine.world.PinState
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SayMeta
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

/** Passing a sentence on makes nobody a witness of it. */
internal class ForwardedVoicesTest {
    private val end = Op.Lock("End", true)
    private val key = "The key was in my bag."
    private val pin = PinId("P01")

    private fun passes(
        who: ContactId,
        words: String = key,
        time: String? = null,
    ) = says(who, words, time).copy(meta = SayMeta(forwarded = true))

    private fun voices(
        vararg ops: Op,
        declared: Map<String, String> = emptyMap(),
        pins: Map<String, String> = emptyMap(),
        carry: Carry = Carry(),
    ) = Voices(Room(ops.toList() + end, pins = pins, carry = carry).frame(), declared)

    private fun Voices.said(
        place: ThreadId,
        words: String = key,
    ) = of(Target.Message(place, words))

    @Test
    fun aSentenceThatTwoPeoplePassOnIsOneVoiceWithoutAName() {
        val voices =
            voices(
                enter(desk),
                passes(chair),
                enter(direct),
                passes(nell, "the  key was in my bag."),
                passes(nell, "It rained."),
            )
        val voice = voices.said(desk)
        assertEquals(voice, voices.said(direct))
        assertEquals(listOf(null, null), listOf(voices.label(voice), voices.file(voice)))
        assertEquals(TWO, listOf(voice, voices.said(direct, "It rained.")).toSet().size)
        assertEquals(emptySet(), listOf("nell", "chair").filterTo(mutableSetOf()) { it == voice })
    }

    @Test
    fun aSentenceThatIsPassedOnIsItsFirstWriters() {
        val voices = voices(enter(desk), says(nell, key), enter(direct), passes(kit), enter(number), passes(caller))
        assertEquals(listOf("nell", "nell", "nell"), listOf(desk, direct, number).map { voices.said(it) })
        assertEquals("Nell", voices.label("nell"))
    }

    /** The one whose message is the oldest was the first, wherever the script shows it. */
    @Test
    fun twoWhoWriteTheSameWordsThemselvesAreTwoVoices() {
        val okay = "Okay."

        fun evening(
            hers: String,
            his: String,
        ) = arrayOf(enter(desk), says(chair, okay, his), enter(direct), says(nell, okay, hers))
        val written = voices(*evening("10:01", "10:05"))
        assertEquals(listOf("chair", "nell"), listOf(desk, direct).map { written.said(it, okay) })
        val copy = arrayOf(enter(number), passes(caller, okay, "10:06"))
        assertEquals("nell", voices(*evening("10:01", "10:05"), *copy).said(number, okay))
        assertEquals("chair", voices(*evening("10:05", "10:01"), *copy).said(number, okay))
    }

    /** The clock of a chat knows no seconds. In one minute he was first whose words he saw first. */
    @Test
    fun ofTwoFirstWritersInOneMinuteItIsTheOneWhoStandsEarlier() {
        val minute = "10:01"
        val his = arrayOf(enter(desk), says(chair, key, minute))
        val hers = arrayOf(enter(direct), says(nell, key, minute))
        val copy = arrayOf(enter(number), passes(caller, time = minute))
        assertEquals("chair", voices(*his, *hers, *copy).said(number))
        assertEquals("nell", voices(*hers, *his, *copy).said(number))
    }

    @Test
    fun whoeverComesToLightAsTheWriterHasItFromThenOn() {
        val room =
            Room(listOf(enter(desk), passes(chair), enter(direct), says(nell, "It was mine."), says(nell, key), end))
        val spoken = (FIRST..room.world.seq).map { Voices(room.frame(it), emptyMap()).said(desk) }.distinct()
        assertEquals(TWO, spoken.size)
        assertNull(Voices(room.frame(), emptyMap()).label(spoken.first()))
        assertEquals("nell", spoken.last())
    }

    /** That Nell writes from the second number is for the story to say, also when her words come by another way. */
    @Test
    fun aNumberStaysANumberWhoeverPassesItsWordsOn() {
        val voices =
            voices(enter(second), says(nell, key), enter(desk), passes(chair), enter(direct), says(nell, "Hello."))
        assertEquals(voices.of(Target.Thread(second)), voices.said(desk))
        assertNotEquals("nell", voices.said(desk))
        assertNull(voices.label(voices.said(desk)))
    }

    @Test
    fun aPinCutFromAForwardIsNoWordOfTheOneWhoSentIt() {
        val cut = mapOf(pin.value to "message(nell, 10:00, \"The key\")")
        val chat = arrayOf(enter(direct), passes(nell, time = "10:00"), Op.Grant(pin), enter(desk), passes(chair))
        val unknown = voices(*chat, pins = cut, declared = mapOf(pin.value to "nell"))
        assertEquals(unknown.said(desk), unknown.of(Target.Pin(pin)))
        assertNotEquals("nell", unknown.of(Target.Pin(pin)))
        assertEquals("kit", voices(*chat, says(kit, key), pins = cut).of(Target.Pin(pin)))
    }

    /** That it was passed on is lost with the old episode. The writer can say whose it is, and then it is one with her words. */
    @Test
    fun aPinOfAnEarlierEpisodeIsTheOneTheWriterNames() {
        val state = PinState(FIRST, "message(nell, 10:00, \"The key\")")
        val carry = Carry(inventory = Inventory(persistentMapOf(pin to state)))
        val tonight = arrayOf(enter(desk), says(kit, key), enter(number), passes(caller))
        val named = voices(*tonight, carry = carry, declared = mapOf(pin.value to kit.value))
        assertEquals(listOf("kit", "kit"), listOf(named.said(number), named.of(Target.Pin(pin))))
        assertEquals("nell", voices(*tonight, carry = carry).of(Target.Pin(pin)))
    }

    /** A picture has no words. The same picture is the same thing, whatever stands under it. */
    @Test
    fun aPictureThatIsPassedOnIsKnownByThePicture() {
        fun shows(
            who: ContactId,
            picture: String,
            caption: String,
            forwarded: Boolean = true,
        ) = Op.Say(
            who,
            Body.Media("photo", caption = caption, assets = listOf(AssetId(picture))),
            null,
            SayMeta(forwarded = forwarded),
        )
        val voices =
            voices(
                enter(desk),
                shows(chair, "gate", "one"),
                shows(kit, "door", "two"),
                shows(kit, "gate", "three"),
                enter(direct),
                shows(nell, "door", "four", forwarded = false),
            )
        val (one, two, three) = listOf("one", "two", "three").map { voices.said(desk, it) }
        assertEquals(listOf(one, "nell"), listOf(three, two))
        assertNotEquals("chair", one)
        assertEquals(
            "nell",
            Voices(
                Room(listOf(enter(desk), says(nell, "A cat"), Op.Say(kit, Body.Forward("a cat")), end)).frame(),
                emptyMap(),
            ).said(desk, "a cat"),
        )
    }

    private companion object {
        const val FIRST = 1
        const val TWO = 2
    }
}
