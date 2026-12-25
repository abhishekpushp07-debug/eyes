package studio.script.model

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
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

internal class ArgumentTargetsTest {
    @Test
    fun onlyTheNewFormsNeedAMinorVersion() {
        val claim = ClaimId("door")
        val prefix = listOf(Target.Message(ThreadId("room"), "Café"), Target.File(AssetId("picture")))
        val closed = Target.Sequence(prefix)
        val old = pack(closed).encode().decodeToString()
        assertFalse("formatMinor" in old)
        assertFalse("openTail" in old)
        val open = Target.Sequence(prefix, openTail = true)
        val targets =
            listOf(
                Target.Sequence(listOf(Target.Against(claim, closed))),
                Target.Sequence(listOf(open)),
                Target.Against(claim, open),
            )
        for (target in targets) {
            val current = pack(target)
            assertEquals(MINOR, current.formatMinor)
            val bytes = PackCodec.V1.encode(current)
            val restored = assertNotNull(PackCodec.V1.decode(bytes).getOrNull())
            assertEquals(current.interactions, restored.interactions)
            assertContentEquals(bytes, PackCodec.V1.encode(restored))
        }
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
        const val YEAR = 2028
    }
}
