package studio.script.model.ir

import org.junit.Assert.*
import org.junit.Test
import studio.kernel.*
import studio.script.model.Cast
import studio.script.model.pack.PackCodec

internal class ReadingWireTest {
    private val thread = ThreadId("room")
    private val message = Target.Message(thread, "one two")
    private val phrase = Phrase(message, "One Two")
    private val codec = PackCodec.V1

    private fun pack(target: Target): EpisodePack {
        val option = OptionDef("item", targets = listOf(target))
        val ask = InteractionDef(Presentation.PROOF, null, Resolution.COMMIT, "test", null, listOf(option))
        return EpisodePack(
            PackHeader(TitleId("sample"), SeasonId("unit"), 1, "test", StoryDate(2020, 1, 1), ""),
            listOf(Op.Enter(OpContext.InThread(thread)), Op.Ask(0), Op.Lock("", true)),
            listOf(ask),
        )
    }

    private fun roundTrip(target: Target): EpisodePack {
        val original = pack(target)
        val bytes = codec.encode(original)
        val decoded = checkNotNull(codec.decode(bytes).getOrNull())
        assertEquals(original.withHashes(), decoded)
        assertArrayEquals(bytes, codec.encode(decoded))
        return decoded
    }

    @Test fun generatedSerializersPreserveFourFormsAndFoldedEquality() {
        for (target in listOf(phrase, SetOf(listOf(phrase, Details(message))), Nothing, Details(message))) {
            assertEquals(2, roundTrip(target).formatMinor)
        }
        val decoded = roundTrip(phrase).interactions.single().options.single().targets.single() as Phrase
        assertEquals("One Two", decoded.words)
        assertEquals(Phrase(message, " one  TWO "), decoded)
        assertNotEquals(Phrase(message, "one"), decoded)
    }

    @Test fun nestedMinorAndLegacyPaths() {
        assertEquals(0, roundTrip(message).formatMinor)
        assertEquals(1, roundTrip(Target.Sequence(listOf(message), true)).formatMinor)
        assertEquals(2, roundTrip(Target.Sequence(listOf(phrase))).formatMinor)
    }

    @Test fun nestedWrappersCannotHideMissingPins() {
        val pin = Target.Pin(PinId("absent"))
        val targets = listOf(Details(pin), Phrase(pin, "text"), Target.Sequence(listOf(SetOf(listOf(pin, message)))))
        for (target in targets) {
            val problems = IrVerifier.verify(roundTrip(target), Cast(emptyList()))
            assertEquals(listOf("option-pin"), problems.map { it.message })
        }
    }

    @Test fun unknownPinInsideSetCannotBypassVerification() {
        val cast = Cast(emptyList())
        val missing = Target.Pin(PinId("absent"))
        val valid = SetOf(listOf(message, Details(message)))
        assertTrue(IrVerifier.verify(roundTrip(valid), cast).isEmpty())
        for (target in listOf(missing, SetOf(listOf(message, missing)))) {
            assertEquals(listOf("option-pin"), IrVerifier.verify(roundTrip(target), cast).map { it.message })
        }
    }
}
