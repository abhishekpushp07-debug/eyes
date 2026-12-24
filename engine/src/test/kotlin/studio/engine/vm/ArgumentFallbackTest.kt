package studio.engine.vm

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.query.comparisonOptions
import studio.kernel.AssetId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class ArgumentFallbackTest {
    private val images = listOf(AssetRef("first", "image", false), AssetRef("last", "image", false))

    @Test
    fun releaseWithMissingOrPlaceholderLayersGetsTheListImmediately() {
        assertFalse(episode("compare", images).offerOptions(INDEX, NONE))
        assertTrue(episode("compare", images.take(ONE)).offerOptions(INDEX, NONE))
        val missing = listOf(images.first(), AssetRef("last", "image", true))
        assertTrue(episode("compare", missing).offerOptions(INDEX, NONE))
        assertFalse(episode("compare", missing, release = false).offerOptions(INDEX, NONE))
        assertFalse(episode("cross", missing).offerOptions(INDEX, NONE))
    }

    @Test
    fun defaultCapAndAuthoredOverridesDoNotExposeLabelsBeforeTheThreshold() {
        for (tool in listOf("compare", "cross", "search")) {
            val standard = episode(tool, images)
            assertFalse(standard.offerOptions(INDEX, DEFAULT.dec()))
            assertTrue(standard.offerOptions(INDEX, DEFAULT))
            val early = episode(tool, images, limit = ONE)
            assertFalse(early.offerOptions(INDEX, NONE))
            assertTrue(early.offerOptions(INDEX, ONE))
            val extended = episode(tool, images, limit = DEFAULT.inc())
            assertFalse(extended.offerOptions(INDEX, DEFAULT))
            assertTrue(extended.offerOptions(INDEX, DEFAULT.inc()))
        }
    }

    @Test
    fun aLocalMissOnlyRevealsLabelsAtTheAllowedCount() {
        val pack = episode("compare", images)
        assertTrue(pack.comparisonOptions(INDEX, DEFAULT.dec(), emptySet()).isEmpty())
        val row = pack.comparisonOptions(INDEX, DEFAULT, setOf(INDEX)).single()
        assertTrue(row.tried && row.label == "Item")
        assertTrue(pack.comparisonOptions(INDEX, NONE, emptySet()).isEmpty())
    }

    private fun episode(
        kind: String,
        assets: List<AssetRef>,
        release: Boolean = true,
        limit: Int? = null,
    ): EpisodePack {
        val options = listOf(OptionDef("Item", targets = listOf(Target.File(AssetId("file")))))
        val ask = InteractionDef(Presentation.TOOL, kind, Resolution.COMMIT, "Case", null, options)
        val header =
            PackHeader(
                TitleId("sample"),
                SeasonId("s1"),
                ONE,
                "",
                StoryDate(YEAR, ONE, ONE),
                "",
                release = release,
                assetRefs = assets,
            )
        val fields =
            buildMap {
                put("form", JsonPrimitive("overlay"))
                put("earlier", JsonPrimitive("first"))
                put("later", JsonPrimitive("last"))
                if (limit != null) put("missLimit", JsonPrimitive(limit))
            }
        val direction = mapOf("choice.$INDEX" to JsonObject(fields))
        return EpisodePack(header, listOf(Op.Ask(INDEX)), listOf(ask), direction = direction)
    }

    private companion object {
        const val INDEX = 0
        const val NONE = 0
        const val ONE = 1
        const val DEFAULT = 3
        const val YEAR = 2028
    }
}
