package studio.engine.vm

import studio.engine.referenceId
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class ArgumentTargetsTest {
    private val claim = ClaimId("door")
    private val photo = Target.File(AssetId("picture"))
    private val message = Target.Message(ThreadId("room"), "Café")
    private val actual = Target.Message(message.thread, "At the café tonight")
    private val prefix = listOf(message, photo)

    @Test
    fun matchingIsDirectionalEvenInsideAClaim() {
        val pattern = Target.Against(claim, message)
        assertTrue(pattern.matches(Target.Against(claim, actual)))
        assertFalse(pattern.matches(Target.Against(ClaimId("window"), actual)))
        assertFalse(pattern.matches(Target.Against(claim, photo)))
        assertFalse(pattern.matches(actual))
    }

    @Test
    fun onlyTheWriterMayOpenATail() {
        val closed = Target.Sequence(prefix)
        val open = Target.Sequence(prefix, openTail = true)
        val answer = listOf(actual, photo)
        assertTrue(closed.matches(Target.Sequence(answer)))
        assertTrue(open.matches(Target.Sequence(answer)))
        repeat(LONGER) { count ->
            val longer = Target.Sequence(answer + List(count.inc()) { photo })
            assertTrue(open.matches(longer))
            assertFalse(closed.matches(longer))
        }
        assertFalse(open.matches(Target.Sequence(answer.reversed())))
        assertFalse(open.matches(Target.Sequence(listOf(actual))))
        assertFalse(open.matches(open))
    }

    @Test
    fun firstEpisodeReencodesByteForByteWithoutAnArgumentExtension() {
        val bytes = Fixtures.bytes("build/titles/$referenceId/s1/e01.pack")
        val episode = assertNotNull(PackCodec.V1.decode(bytes).getOrNull())
        assertFalse("formatMinor" in episode.encode().decodeToString())
        assertContentEquals(bytes, PackCodec.V1.encode(episode))
    }

    private companion object {
        const val LONGER = 3
    }
}
