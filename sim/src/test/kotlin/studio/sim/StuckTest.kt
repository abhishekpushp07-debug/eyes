package studio.sim

import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Step
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.EpisodeId
import studio.kernel.PinId
import studio.kernel.Rng
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.OpSourceMap
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class StuckTest {
    private val location = Location(EpisodeId("e1"), FOUR, SourceRef("fixture", SOURCE_LINE))
    private val route = PinRoutes(true, listOf(setOf(PinId("p"))), emptySet())

    @Test
    fun eachVmFailureHasOneReplayableSourceLocation() {
        val wrong = OptionDef("Again", result = ChoiceResult.WRONG)
        val target = OptionDef("Open", targets = listOf(Target.Pick(ZERO)))
        val absent = OptionDef("Present", targets = listOf(Target.Pin(PinId("later"))))
        val retry = question(wrong, Presentation.REPLY)
        val loop = question(target, Presentation.TOOL)
        val lost = question(absent, Presentation.TOOL)
        val miss = Policy<Input> { moves, _, _ -> moves.first { it.key == null } }
        reproduce(retry, FirstRight(), Trouble.SOFT_LOCK)
        reproduce(loop, miss, Trouble.LIVELOCK)
        reproduce(lost, FirstRight(), Trouble.LOST_OPPORTUNITY)
    }

    @Test
    fun theReportLocatesAndCountsLostOpportunitiesBeforeTheRequestedEpisode() {
        val absent = OptionDef("Present", targets = listOf(Target.Pin(PinId("later"))))
        val source = question(absent, Presentation.TOOL)
        val title = LocalSimulation.mini.title
        val result = Playtest(title, listOf(source, LocalPacks.mini.last()), emptyList()).run(FOUR, SEED)
        val request = SimRequest("mini", FOUR, SEED, ONE.inc())
        assertEquals(FOUR, result.report.lost)
        assertEquals(FOUR, result.summary(request).softLocks)
        assertFalse(result.summary(request).successful)
        val markdown = SimReport.markdown(result, request, listOf(ONE))
        assertTrue("Lost opportunities $FOUR" in markdown)
        assertTrue("instruction $ONE, test.story line $SOURCE_LINE" in markdown)
    }

    @Test
    fun bothInstalledMiniEpisodesFinishWithoutFindings() {
        val inputs = LocalSimulation.mini
        var carry = Carry()
        for ((number, pack) in inputs.episodes.withIndex()) {
            val source = LocalPacks.mini[number].copy(pack = pack)
            val start = World.start(inputs.title, pack, carry)
            val trace = Bot.play(pack, start, FirstRight(), Rng(SEED))
            val id =
                inputs.title.manifest.seasons
                    .first()
                    .episodes[number]
                    .id
            assertEquals(Stop.ENDED, trace.stop)
            assertTrue(Stuck.findings(id, source, start, trace).isEmpty())
            carry = requireNotNull(trace.world.result).carry
        }
    }

    private fun reproduce(
        source: LoweredEpisode,
        policy: Policy<Input>,
        expected: Trouble,
    ) {
        val inputs = LocalSimulation.mini
        val id =
            inputs.title.manifest.seasons
                .first()
                .episodes
                .first()
                .id
        val pack = source.pack
        val start = World.start(inputs.title, pack)
        val trace = Bot.play(pack, start, policy, Rng(SEED), budget = FOUR)
        val finding = Stuck.findings(id, source, start, trace).single()
        assertEquals(expected, finding.trouble)
        assertEquals(Location(id, ONE, SourceRef("test.story", SOURCE_LINE)), finding.location)
        assertEquals(Input.Send, finding.journal.first())
        val journal = Journal(finding.journal.toPersistentList())
        val replay = assertIs<ReplayResult.Finished>(Replayer.replay(pack, start, journal))
        assertEquals(Block.NeedsChoice(ZERO), replay.step.block)
        assertEquals(finding.location.op, replay.step.world.cursor.pc)
        verifyCause(finding, replay.step, pack)
    }

    private fun verifyCause(
        finding: Finding<Input>,
        step: Step,
        pack: EpisodePack,
    ) {
        when (finding.trouble) {
            Trouble.SOFT_LOCK -> {
                assertTrue(VmMoves.valid(pack, step, Rng(SEED)).isEmpty())
            }

            Trouble.LIVELOCK -> {
                assertEquals(FOUR, finding.journal.size)
                assertEquals(
                    FOUR.dec(),
                    step.world.pending
                        .attempt(ZERO)
                        .misses,
                )
            }

            Trouble.LOST_OPPORTUNITY -> {
                val only =
                    pack.interactions
                        .single()
                        .options
                        .single()
                        .targets
                        .single()
                assertFalse(assertIs<Target.Pin>(only).id in step.world.inventory)
            }

            Trouble.MISSABLE -> {
                error("The fixture must block")
            }
        }
    }

    private fun question(
        option: OptionDef,
        presentation: Presentation,
    ): LoweredEpisode {
        val inputs = LocalSimulation.mini
        val base = inputs.episodes.first()
        val player = World.start(inputs.title, base).player
        val ops = listOf(Op.Say(player, Body.Text("Ready")), Op.Ask(ZERO), Op.Lock("Done", true))
        val ask = InteractionDef(presentation, null, Resolution.RETRY, "Choose", null, listOf(option))
        val pack = EpisodePack(base.header, ops, listOf(ask))
        val refs = ops.indices.map { SourceRef("test.story", SOURCE_LINE.dec() + it) }
        return LoweredEpisode(pack, OpSourceMap(refs))
    }

    @Test
    fun anyListedOrEquivalentEvidenceCanResolveAnOption() {
        val a = PinId("p")
        val b = PinId("q")
        val alias = PinId("alias")
        val proof =
            InteractionDef(
                Presentation.PROOF,
                null,
                Resolution.PATIENCE,
                "?",
                null,
                listOf(OptionDef("A", pins = listOf(a, b))),
            )
        val routes = PinRoutes.from(proof, blocking = true, setOf(alias), mapOf(alias to b))
        assertFalse(routes.lost())
        assertFalse(routes.blocking)
        val tool =
            InteractionDef(
                Presentation.TOOL,
                "tool",
                Resolution.RETRY,
                "?",
                null,
                listOf(OptionDef("B", targets = listOf(Target.Pin(a), Target.Pin(b)))),
            )
        assertTrue(PinRoutes.from(tool, true, emptySet()).lost())
        assertFalse(PinRoutes.from(tool, true, setOf(a)).lost())
    }

    @Test
    fun everyFindingCanReferBackToItsOwnSourceLine() {
        for (episode in LocalPacks.mini + LocalPacks.season) {
            val key = EpisodeId("e${episode.pack.header.episode}")
            val index = episode.pack.ops.lastIndex
            val here = Location(key, index, episode)
            assertTrue(here.source == episode.sources.refs.last())
        }
    }

    @Test
    fun aBlockedPinRouteHasOneDiagnosisAndAnImmutableReproducer() {
        val journal = mutableListOf(ONE, TWO)
        val findings =
            listOfNotNull(
                Stuck.inspect(location, journal, Stop.SOFT_LOCK),
                Stuck.inspect(location, journal, Stop.BUDGET),
                Stuck.inspect(location, journal, Stop.SOFT_LOCK, route),
            )
        journal.clear()
        assertEquals(listOf(Trouble.SOFT_LOCK, Trouble.LIVELOCK, Trouble.LOST_OPPORTUNITY), findings.map { it.trouble })
        for (finding in findings) {
            assertEquals(listOf(ONE, TWO), finding.journal)
            assertEquals(location, finding.location)
        }
    }

    @Test
    fun missableEvidenceIsInformationalAndAnAlternativeResolves() {
        val miss = requireNotNull(Stuck.inspect(location, listOf(ONE), null, route.copy(blocking = false)))
        assertEquals(Trouble.MISSABLE, miss.trouble)
        assertFalse(miss.blocking)
        assertNull(Stuck.inspect(location, listOf(ONE), null, route.copy(resolving = listOf(emptySet()))))
        assertNull(Stuck.inspect(location, listOf(ONE), null, route.copy(obtainable = setOf(PinId("p")))))
        assertNull(Stuck.inspect(location, listOf(ONE), Stop.ENDED, route))
    }
}

private const val FOUR = 4
private const val ONE = 1
private const val SOURCE_LINE = 7
private const val TWO = 2
private const val ZERO = 0
private const val SEED = 1L
