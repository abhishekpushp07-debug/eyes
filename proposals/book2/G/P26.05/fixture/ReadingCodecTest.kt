package studio.script.model.pack

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import studio.kernel.ProblemCode
import studio.script.model.ir.EpisodePack

internal object StructureHash {
    fun of(pack: EpisodePack) = "expected"
}

internal class ReadingCodecTest {
    private fun frame(token: String) = PackEnvelope.encode(token.encodeToByteArray())
    private fun failure(bytes: ByteArray) = PackCodec.V1.decode(bytes).problemsOrEmpty().single().code

    @Test
    fun oldReaderReportsUnsupportedMinorThroughV1() {
        assertEquals(ProblemCode.PACK_FORMAT_TOO_NEW, failure(frame("3/unknown")))
    }

    @Test
    fun framingFailureTakesPrecedenceOverNewMinor() {
        val bytes = frame("3/unknown")
        assertEquals(ProblemCode.PACK_HASH_MISMATCH, failure(bytes.copyOf(bytes.size - 1)))
        assertEquals(ProblemCode.PACK_NOT_A_PACK, failure(byteArrayOf()))
    }

    @Test
    fun invalidPayloadAndFailedIntegrityStillRefused() {
        for (token in listOf("bad", "1", "0/hash", "0/structure", "0/version")) {
            assertEquals(ProblemCode.PACK_HASH_MISMATCH, failure(frame(token)), token)
        }
    }

    private fun decodeFailure(token: String) =
        EpisodePack.decode(token.encodeToByteArray()).problemsOrEmpty().single().code

    @Test
    fun currentReadingFrameUsesTheSamePayloadForValidationAndDispatch() {
        val bytes = frame("2/reading")
        val pack = assertNotNull(PackCodec.V1.decode(bytes).getOrNull())
        assertEquals(1, pack.interactions.size)
        assertContentEquals(bytes, PackCodec.V1.encode(pack))
        assertNotNull(EpisodePack.decode("absent".encodeToByteArray()).getOrNull())
    }

    @Test
    fun declarationMustMatchDecodedInteractions() {
        for (token in listOf("absent/reading", "0/reading", "1/reading", "2", "null/unknown")) {
            assertEquals(ProblemCode.PACK_INVARIANT, decodeFailure(token))
        }
    }

    @Test
    fun malformedInputPreservesExistingErrorCategories() {
        assertEquals(ProblemCode.PACK_UNKNOWN_ENUM, decodeFailure("0/enum"))
        for (token in listOf("array", "0/malformed")) {
            assertEquals(ProblemCode.PARSE_VALUE_INVALID, decodeFailure(token))
        }
        val bad = EpisodePack.decode(byteArrayOf(0x80.toByte()))
        assertEquals(ProblemCode.PARSE_VALUE_INVALID, bad.problemsOrEmpty().single().code)
    }

    @Test
    fun originalFrameSurvivesDecodeAndEncode() {
        val original = frame("0")
        val pack = assertNotNull(PackCodec.V1.decode(original).getOrNull())
        assertContentEquals(original, PackCodec.V1.encode(pack))
    }
}
