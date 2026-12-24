package studio.engine.vm

import studio.engine.referenceId
import studio.kernel.AssetId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class ArgumentTargetsTest {
    private val claim = ClaimId("door")
    private val photo = Target.File(AssetId("picture"))
    private val message = Target.Message(ThreadId("room"), "Café")
    private val actual = Target.Message(message.thread, "At the cafe tonight")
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
    fun onlyTheNewFormsNeedAMinorVersion() {
        val closed = Target.Sequence(prefix)
        val old = pack(closed)
        assertFalse("formatMinor" in old.encode().decodeToString())
        assertFalse("openTail" in old.encode().decodeToString())
        for (item in listOf(Target.Against(claim, closed), Target.Sequence(prefix, true))) {
            val current = pack(Target.Sequence(listOf(item)))
            assertEquals(MINOR, current.formatMinor)
            val bytes = PackCodec.V1.encode(current)
            val restored = assertNotNull(PackCodec.V1.decode(bytes).getOrNull())
            assertEquals(current.interactions, restored.interactions)
            assertContentEquals(bytes, PackCodec.V1.encode(restored))
        }
    }

    @Test
    fun firstEpisodeReencodesByteForByteWithoutAnArgumentExtension() {
        val bytes = Fixtures.bytes("build/titles/$referenceId/s1/e01.pack")
        val episode = assertNotNull(PackCodec.V1.decode(bytes).getOrNull())
        assertFalse("formatMinor" in episode.encode().decodeToString())
        assertContentEquals(bytes, PackCodec.V1.encode(episode))
    }

    private fun pack(target: Target): EpisodePack {
        val options = listOf(OptionDef("File", targets = listOf(target)))
        val question = InteractionDef(Presentation.TOOL, "cross", Resolution.COMMIT, "Case", null, options)
        val header = PackHeader(TitleId("sample"), SeasonId("s1"), FIRST, "", StoryDate(YEAR, FIRST, FIRST), "")
        return EpisodePack(header, emptyList(), listOf(question))
    }

    private companion object {
        const val FIRST = 1
        const val MINOR = 1
        const val LONGER = 3
        const val YEAR = 2028
    }
}
