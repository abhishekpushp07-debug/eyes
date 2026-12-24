package studio.script.model

import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.pack.PackCodec
import studio.script.model.pack.PackEnvelope
import studio.script.model.pack.PackHeader
import studio.script.model.pack.StructureHash
import kotlin.experimental.xor
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class PackCodecTest {
    @Test
    @Suppress("MagicNumber")
    fun identityAndFramingAreDeterministic() {
        val header = PackHeader(TitleId("sample"), SeasonId("s1"), 1, "Open", StoryDate(2028, 1, 1), "Hook")
        val pack = EpisodePack(header, listOf(Op.Enter(OpContext.InScene), Op.Lock("End", true)))
        val codec = PackCodec.V1
        val bytes = codec.encode(pack)
        assertContentEquals(bytes, codec.encode(pack.withContentHash("stale")))
        assertContentEquals(ByteArray(4), bytes.copyOfRange(9, 13))
        val restored = assertNotNull(codec.decode(bytes).getOrNull())
        assertEquals(64, restored.header.contentHash.length)
        assertEquals(64, restored.header.structureHash.length)
        assertEquals(pack.withHashes(), restored)
        val legacy = pack.withContentHash(PackEnvelope.hash(pack.encode()))
        assertEquals(legacy, codec.decode(PackEnvelope.encode(legacy.encode())).getOrNull())

        fun changed(index: Int) =
            codec
                .decode(
                    bytes.copyOf().apply {
                        this[index] = this[index] xor 2
                    },
                ).problemsOrEmpty()
                .single()
                .code
        assertEquals(ProblemCode.PACK_HASH_MISMATCH, changed(bytes.size / 2))
        assertEquals(ProblemCode.PACK_NOT_A_PACK, changed(0))
        assertEquals(ProblemCode.PACK_FORMAT_TOO_NEW, changed(4))
    }

    @Test
    @Suppress("MagicNumber")
    fun validGzipCannotHideStaleContentOrStructureHashes() {
        val header = PackHeader(TitleId("sample"), SeasonId("s1"), 1, "Open", StoryDate(2028, 1, 1), "Hook")
        val start = Op.Enter(OpContext.InScene)
        val end = Op.Lock("End", true)
        val original = EpisodePack(header, listOf(start, end)).withHashes()
        val reworded = EpisodePack(original.header, listOf(start, Op.Lock("Done", true)))
        assertEquals(original.header.structureHash, StructureHash.of(reworded))
        val stale = EpisodePack(original.header.copy(contentHash = ""), listOf(start, Op.Narrate(listOf("Wait")), end))
        val rehashed = stale.withContentHash(PackEnvelope.hash(stale.encode()))
        for (changed in listOf(reworded, rehashed)) {
            val bytes = PackEnvelope.encode(changed.encode())
            val problem =
                PackCodec.V1
                    .decode(bytes)
                    .problemsOrEmpty()
                    .single()
            assertEquals(ProblemCode.PACK_HASH_MISMATCH, problem.code)
        }
    }
}
