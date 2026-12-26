package studio.script.model

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.EngineApi
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.Rng
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.TitleId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.pack.PackCodec
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackHeader
import studio.script.model.pack.PackReader
import kotlin.experimental.xor
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class PackReaderTest {
    private val header =
        PackHeader(TitleId("sample"), SeasonId("s1"), FIRST, "Entry", StoryDate(YEAR, FIRST, FIRST), "Hook")
    private val expect = PackExpectation(header.title, header.season, FIRST, Cast(emptyList()))
    private val ops = listOf(Op.Enter(OpContext.InScene), Op.Lock("End", true))

    private fun encode(value: PackHeader = header) = PackCodec.V1.encode(EpisodePack(value, ops))

    @Test
    fun openingMinuteIsOptionalAndIndependentOfTheSaveStructure() {
        val legacy = assertNotNull(PackReader.read(encode(), expect).getOrNull())
        assertNull(legacy.firstAuthoredTime)
        assertEquals(header.date, legacy.header.date)
        for (label in listOf("14:37", "00:00", "23:59")) {
            val clock = assertNotNull(StoryClock.parse(label).getOrNull())
            val timed = legacy.withFirstAuthoredTime(clock)
            val bytes = PackCodec.V1.encode(timed)
            val restored = assertNotNull(PackReader.read(bytes, expect).getOrNull())
            assertEquals(StoryInstant(header.date, clock), restored.firstAuthoredTime)
            assertEquals(legacy.header.structureHash, restored.header.structureHash)
            assertNotEquals(legacy.header.contentHash, restored.header.contentHash)
            assertContentEquals(bytes, PackCodec.V1.encode(restored))
            assertContentEquals(encode(), PackCodec.V1.encode(restored.withFirstAuthoredTime(null)))
        }
    }

    @Test
    fun malformedOpeningCannotCreateAClockOrRollTheDay() {
        val bad =
            listOf(
                JsonPrimitive(-FIRST),
                JsonPrimitive("0"),
                JsonPrimitive(Int.MAX_VALUE),
                JsonPrimitive(Long.MAX_VALUE),
            )
        for (value in bad) {
            val direction = mapOf("episode.opening" to JsonObject(mapOf("minuteOfDay" to value)))
            val bytes = PackCodec.V1.encode(EpisodePack(header, ops, direction = direction))
            val restored = assertNotNull(PackReader.read(bytes, expect).getOrNull())
            assertNull(restored.firstAuthoredTime)
        }
    }

    @Test fun validatesIdentityEngineAndInstructionsIndependently() {
        val raw = encode()
        assertEquals(ops, assertNotNull(PackReader.read(raw, expect).getOrNull()).ops)
        for (other in listOf(
            expect.copy(title = TitleId("other")),
            expect.copy(season = SeasonId("s2")),
            expect.copy(episode = FIRST.inc()),
        )) {
            assertEquals(ProblemCode.PACK_WRONG_EPISODE, code(raw, other))
        }
        assertEquals(ProblemCode.PACK_DEVELOPMENT, code(raw, expect.copy(release = true)))
        assertEquals(
            ProblemCode.PACK_ENGINE_TOO_OLD,
            code(encode(header.copy(engineApi = EngineApi.CURRENT.inc())), expect),
        )
        val malformed = PackCodec.V1.encode(EpisodePack(header, ops.dropLast(FIRST)))
        assertEquals(ProblemCode.PACK_INVARIANT, code(malformed, expect))
    }

    @Test
    fun releasePacksCannotContainDevelopmentPlaceholders() {
        val placeholder = AssetRef("missing", "photo", placeholder = true)
        val development = header.copy(assetRefs = listOf(placeholder))
        assertNotNull(PackReader.read(encode(development), expect).getOrNull())
        val release = encode(development.copy(release = true))
        assertEquals(ProblemCode.PACK_INVARIANT, code(release, expect.copy(release = true)))
    }

    private fun code(
        bytes: ByteArray,
        external: PackExpectation,
    ) = PackReader
        .read(bytes, external)
        .problemsOrEmpty()
        .first()
        .code

    @Test fun twoThousandSeededCorruptionsAreOrdinaryErrors() {
        val root = Rng(SEED)
        val raw = encode()
        repeat(COUNT) { i ->
            val stream = root.fork(i.toString())
            val (pos, next) = stream.nextInt(raw.size)
            val broken =
                when (i % MODES) {
                    TRUNCATE -> raw.copyOf(pos)
                    FLIP -> raw.copyOf().apply { this[pos] = this[pos] xor FIRST.toByte() }
                    else -> next.shuffled(raw.asList()).first.toByteArray()
                }
            assertFalse(raw.contentEquals(broken))
            assertIs<Outcome.Err>(PackReader.read(broken, expect))
            val noise = arbitraryBytes(stream.fork("noise"), raw.size)
            assertIs<Outcome.Err>(PackReader.read(noise, expect))
        }
    }

    private fun arbitraryBytes(
        stream: Rng,
        limit: Int,
    ): ByteArray {
        val (size, start) = stream.nextInt(limit)
        var cursor = start
        return ByteArray(size) {
            val (value, next) = cursor.nextLong()
            cursor = next
            value.toByte()
        }
    }

    private companion object {
        const val FIRST = 1
        const val YEAR = 2028
        const val SEED = 620L
        const val COUNT = 2000
        const val MODES = 3
        const val TRUNCATE = 0
        const val FLIP = 1
    }
}
