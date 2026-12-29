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
        assertEquals(ProblemCode.PACK_FORMAT_TOO_NEW, failure(frame("2")))
    }

    @Test
    fun framingFailureTakesPrecedenceOverNewMinor() {
        val bytes = frame("2")
        assertEquals(ProblemCode.PACK_HASH_MISMATCH, failure(bytes.copyOf(bytes.size - 1)))
        assertEquals(ProblemCode.PACK_NOT_A_PACK, failure(byteArrayOf()))
    }

    @Test
    fun invalidPayloadAndFailedIntegrityStillRefused() {
        for (token in listOf("bad", "1", "0/hash", "0/structure", "0/version")) {
            assertEquals(ProblemCode.PACK_HASH_MISMATCH, failure(frame(token)), token)
        }
    }

    @Test
    fun originalFrameSurvivesDecodeAndEncode() {
        val original = frame("0")
        val pack = assertNotNull(PackCodec.V1.decode(original).getOrNull())
        assertContentEquals(original, PackCodec.V1.encode(pack))
    }
}
