package studio.engine

import kotlinx.serialization.json.Json
import studio.engine.director.Pace
import studio.engine.query.clockInputs
import studio.engine.query.infoAt
import studio.engine.query.interactionView
import studio.engine.query.routeAnswer
import studio.engine.query.selectors
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.actTargets
import studio.engine.world.World
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ThreadKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InfoPage
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class InfoEvidenceTest {
    private val title = sample().first
    private val group =
        title.cast.threads
            .first { it.kind == ThreadKind.GROUP }
            .id
    private val creator = title.cast.contacts.first()
    private val row = InfoTarget(group, "created")
    private val nested = Target.Sequence(listOf(row))

    private fun episode(
        type: Presentation,
        visible: Long,
        target: Target = row,
        tool: String? = null,
    ): EpisodePack {
        val info = InfoPage(group, creator.id, StoryInstant(CREATED_AT), "", emptyList(), emptyList(), visible)
        val created = SysEvent("group.created", mapOf("who" to creator.name))
        val option = OptionDef("OK", targets = listOf(target))
        val ask = InteractionDef(type, tool, Resolution.COMMIT, "Choose", null, listOf(option))
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(group)),
                Op.Sys(created, StoryInstant(CREATED_AT)),
                Op.Ask(FIRST),
                Op.Lock("Done", true),
            )
        return EpisodePack(sample().second.header, ops, listOf(ask), infoPages = listOf(info))
    }

    private fun open(pack: EpisodePack) = CheckedVm.run(pack, World.start(title, pack)).world

    @Test
    fun clockInputsDistinguishDeductionRowsAndIntervalsAndRejectStaleFrames() {
        val gap = Target.Time(StoryClock(FIRST), StoryClock(FIRST.inc()))
        for (target in listOf(row, gap, Target.Pick(FIRST))) {
            val pack = episode(Presentation.TOOL, CREATED_AT, target, "clock")
            SaveRig(AtomicStore(MemoryFileSpace()), source = SamplePacks { _, _ -> title to pack }).use { rig ->
                val session = rig.open()
                session.intent(Intent.SetPace(Pace.INSTANT))
                session.intent(Intent.Unlock())
                session.intent(Intent.Focus(OpContext.InThread(group)))
                rig.time.advanceUntilIdle()
                val active = session.state.value
                val inputs = checkNotNull(session.clockInputs(active))
                assertEquals(target == row, inputs.rows)
                assertEquals(target == gap, inputs.intervals)
                session.intent(Intent.Pause)
                rig.time.advanceUntilIdle()
                assertEquals(inputs.rows to inputs.intervals, session.clockInputs(active)?.run { rows to intervals })
                val late = Input.Submit(checkNotNull(active.interaction).index, target)
                assertFalse(session.routeAnswer(active, late, { error("a miss") }) { error("sent") })
                assertNull(session.clockInputs(session.state.value))
            }
        }
    }

    @Test
    fun standaloneRowsRequireALiveQuestionThatAcceptsInfoAndTheOriginalPage() {
        for (target in listOf(row, Target.Text("other"))) {
            val pack = episode(Presentation.TOOL, CREATED_AT, target)
            SaveRig(AtomicStore(MemoryFileSpace()), source = SamplePacks { _, _ -> title to pack }).use { rig ->
                val session = rig.open()
                session.intent(Intent.SetPace(Pace.INSTANT))
                session.intent(Intent.Unlock())
                session.intent(Intent.Focus(OpContext.InThread(group)))
                rig.time.advanceUntilIdle()
                val active = session.state.value
                assertNull(session.clockInputs(active))
                val prompt = checkNotNull(active.interaction)
                val source = checkNotNull(active.view.pack)
                val page = checkNotNull(active.view.raw.infoAt(source, group, active.view.revealed))
                val selectors = session.selectors
                assertEquals(target == row, selectors.canAnswerInfo(prompt, page))
                assertTrue(!selectors.canAnswerInfo(prompt.copy(index = FIRST.inc()), page))
                session.intent(Intent.Focus(null))
                rig.time.advanceUntilIdle()
                assertTrue(!selectors.canAnswerInfo(prompt, page))
            }
        }
    }

    @Test
    fun neitherDirectoryNorActCanReachAHiddenOrAbsentInfoRow() {
        for (pack in listOf(
            episode(Presentation.ACTION, Long.MAX_VALUE),
            episode(Presentation.ACTION, CREATED_AT, InfoTarget(group, "other")),
        )) {
            val start = open(pack)
            assertTrue(start.actTargets(pack).isEmpty())
            assertTrue(checkNotNull(start.interactionView(pack, FIRST)).actTargets.isEmpty())
            val target =
                pack.interactions
                    .single()
                    .options
                    .single()
                    .targets
                    .single()
            assertSame(start, validStep(pack, start, Input.Act(target)).world)
        }
    }

    @Test
    fun nestedTargetsAndOldNumericSelectionsRespectTheSameVisibility() {
        val pack = episode(Presentation.TOOL, Long.MAX_VALUE, nested)
        val start = open(pack)
        val miss = validStep(pack, start, Input.Submit(FIRST, nested))
        assertIs<Emit.ToolMiss>(miss.emits.single())
        assertNull(
            miss.world.pending
                .attempt(FIRST)
                .settled,
        )
        assertNull(CheckedVm.apply(pack, start, Input.Submit(FIRST, FIRST)).getOrNull())
    }

    @Test
    fun openingThePageAuthorizesTheExactRowAndPreservesJournalRoundTrips() {
        val pack = episode(Presentation.ACTION, CREATED_AT)
        val start = open(pack)
        assertEquals(setOf<Target>(row), start.actTargets(pack).toSet())
        val input: Input = Input.Act(row)
        val decoded = Json.decodeFromString<Input>(Json.encodeToString(input))
        assertEquals(input, decoded)
        assertEquals(
            FIRST,
            validStep(pack, start, decoded)
                .world.pending
                .attempt(FIRST)
                .settled,
        )
        val tool = episode(Presentation.TOOL, CREATED_AT, nested)
        for (pick in listOf(Input.Submit(FIRST, nested), Input.Submit(FIRST, FIRST))) {
            assertEquals(
                FIRST,
                validStep(tool, open(tool), pick)
                    .world.pending
                    .attempt(FIRST)
                    .settled,
            )
        }
    }

    private companion object {
        const val FIRST = 0
        const val CREATED_AT = 1L
    }
}
