package studio.apps.evidence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.evidence.objectviewer.HotspotQuestion
import studio.apps.evidence.objectviewer.ObjectViewerState
import studio.apps.evidence.objectviewer.StillsViewer
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.AttemptState
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack

internal class HotspotQuestionTest {
    private val model = AssetId("model")
    private val photo = AssetId("photo")
    private val regions = setOf("front", "back")
    private val titleId = TitleId("sample")

    private fun title(): TitlePack {
        val api = EngineApi.CURRENT
        val manifest = TitleManifest(titleId, "test", VERSION, api, seasons = emptyList())
        val cast = Cast(listOf(Contact(ContactId("player"), "test", kind = ContactKind.ME)))
        val catalog = CatalogEntry(titleId, "test", VERSION, "", null, emptyList(), api)
        return TitlePack(manifest, cast, emptyMap(), catalog, emptyMap(), emptyMap(), true)
    }

    private fun episode(): EpisodePack {
        val day = StoryDate(YEAR, MONTH, DAY)
        val header = PackHeader(titleId, SeasonId("s1"), OPENING, "test", day, "", release = true)
        val match = OptionDef("A", targets = listOf(Target.Hotspot(model, "front")))
        val prompt = InteractionDef(Presentation.TOOL, "hotspot", Resolution.COMMIT, "Pick", null, listOf(match))
        return EpisodePack(header, listOf(Op.Ask(QUESTION), Op.Lock("test", true)), listOf(prompt))
    }

    private fun pick(
        question: HotspotQuestion,
        use3d: Boolean,
        region: String,
    ): Input.Submit {
        val submissions = mutableListOf<Input.Submit>()
        val state =
            ObjectViewerState<AssetId, String, HotspotQuestion>(model, use3d, {}) { token, id, part ->
                token.submission(question, id, part)?.let(submissions::add)
            }
        state.question(question)
        if (use3d) {
            state.firstFrame(START)
            state.picked(requireNotNull(state.beginPick()), region)
        } else {
            val stills = StillsViewer(mapOf(photo to regions), state)
            stills.visibleImage(photo)
            stills.tapped(photo, region)
        }
        assertTrue(submissions.isEmpty())
        state.confirm()
        state.confirm()
        return submissions.single()
    }

    @Test
    fun bothViewersSubmitTypedModelRegionsOnlyOnConfirmation() {
        val question = HotspotQuestion(QUESTION, model, regions)
        for (region in regions) {
            val expected = Input.Submit(QUESTION, Target.Hotspot(model, region))
            assertEquals(expected, pick(question, true, region))
            assertEquals(expected, pick(question, false, region))
        }
    }

    @Test
    fun engineCountsTheMissAndAcceptsTheNextChoiceFromEitherViewer() {
        val pack = episode()
        val start = Vm.run(pack, World.start(title(), pack))
        assertEquals(Block.NeedsChoice(QUESTION), start.block)
        for (use3d in listOf(true, false)) {
            val current = HotspotQuestion(QUESTION, model, regions)
            val miss = pick(current, use3d, "back")
            val waiting = requireNotNull(Vm.apply(pack, start.world, miss).getOrNull())
            assertEquals(start.block, waiting.block)
            assertEquals(Emit.ToolMiss(QUESTION), waiting.emits.single())
            assertEquals(
                ONE_MISS,
                waiting.world.pending
                    .attempt(QUESTION)
                    .misses,
            )
            val hit = pick(current, !use3d, "front")
            val finished = requireNotNull(Vm.apply(pack, waiting.world, hit).getOrNull())
            assertEquals(Block.Ended, finished.block)
            val record = requireNotNull(finished.world.result).attempts.single()
            assertEquals(QUESTION, record.index)
            assertEquals(AttemptState.RESOLVED, record.state)
            assertEquals(SELECTED, record.settled)
            assertNull(finished.world.pending.interaction)
        }
    }

    @Test
    fun reusedInteractionAndSourceMutationCannotAuthorizeAStaleSelection() {
        val source = regions.toMutableSet()
        val earlier = HotspotQuestion(QUESTION, model, source)
        val later = HotspotQuestion(QUESTION, model, regions)
        source.clear()
        source.add("unknown")
        assertNull(earlier.submission(null, model, "front"))
        assertNull(earlier.submission(later, model, "front"))
        assertNull(earlier.submission(earlier, photo, "front"))
        assertNull(earlier.submission(earlier, model, "unknown"))
        assertEquals(
            Input.Submit(QUESTION, Target.Hotspot(model, "front")),
            earlier.submission(earlier, model, "front"),
        )
    }

    private companion object {
        const val VERSION = 1
        const val YEAR = 2028
        const val MONTH = 1
        const val DAY = 1
        const val OPENING = 1
        const val START = 0L
        const val QUESTION = 0
        const val SELECTED = 0
        const val ONE_MISS = 1
    }
}
