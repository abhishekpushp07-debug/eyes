package studio.sim

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.vm.Input
import studio.engine.world.World
import studio.kernel.FlagId
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.OpSourceMap
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class GateFailuresTest {
    @get:Rule val reports = TemporaryFolder()

    private val request = SimRequest("mini", ONE, SEED, null)

    @Test fun eachFailureAloneTurnsTheGateRed() {
        val clean = SimSummary(ONE, ONE, ZERO, ZERO)
        assertTrue(clean.successful)
        assertFalse(clean.copy(faults = ONE).successful)
        assertFalse(clean.copy(softLocks = ONE).successful)
        assertFalse(clean.copy(failures = SimulationFailures(invariants = ONE)).successful)
        assertFalse(clean.copy(failures = SimulationFailures(rules = ONE)).successful)
    }

    @Test fun missingEndingEmptyQuestionAndImpossibleRuleReachTheReports() {
        val title = LocalSimulation.mini.title
        val episode = LocalPacks.mini.first()
        val player = World.start(title, episode.pack).player
        val opening = Op.Say(player, Body.Text("Ready"))
        val question = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "?", null, emptyList())

        fun play(ops: List<Op>): PlaytestResult {
            val pack = EpisodePack(episode.pack.header, ops, listOf(question))
            val source = LoweredEpisode(pack, OpSourceMap(episode.sources.refs.take(ops.size)))
            return Playtest(title, listOf(source), emptyList()).run(ONE, SEED)
        }

        val fault = play(listOf(opening))
        assertEquals(ONE, fault.summary(request).faults)
        assertEquals(ONE, fault.failures.invariants)
        checkJournal(fault)
        val locked = play(listOf(opening, Op.Ask(ZERO), Op.Lock("Done", true)))
        assertEquals(ONE, locked.summary(request).softLocks)
        checkJournal(locked)
        val budget = locked.copy(report = locked.report.copy(stops = listOf(mapOf(Stop.BUDGET to ONE))))
        assertEquals(ONE, budget.summary(request).softLocks)
        val impossible = EndingRule.AlwaysBy(ONE, FlagId("UNREACHABLE_TEST"))
        val invalid = Playtest(title, listOf(episode), listOf(impossible)).run(ONE, SEED)
        assertFalse(invalid.summary(request).successful)
        assertEquals(ONE, invalid.failures.rules)
        assertEquals(ONE, invalid.report.stops.single()[Stop.ENDED])
    }

    @Test
    fun theTenthRunChecksItsOpeningAndEveryAcceptedInputWithoutDoubleCounting() {
        val title = LocalSimulation.mini.title
        val episode = LocalPacks.mini.first()
        val player = World.start(title, episode.pack).player
        val send = Op.Say(player, Body.Text("Ready"))
        val pack = EpisodePack(episode.pack.header, listOf(send, send))
        val source = LoweredEpisode(pack, OpSourceMap(episode.sources.refs.take(pack.ops.size)))
        val result = Playtest(title, listOf(source), emptyList()).run(INTERVAL, SEED)
        assertEquals(INTERVAL, result.failures.invariants)
        assertEquals(pack.ops.size.inc(), result.report.sampledSteps)
        val path = reports.newFolder().toPath()
        result.write(path, request.copy(runs = INTERVAL))
        assertTrue("every step in 1 of every $INTERVAL runs" in Files.readString(path.resolve("index.md")))
        assertTrue("\"sampledSteps\":${pack.ops.size.inc()}" in Files.readString(path.resolve("index.json")))
    }

    private fun checkJournal(result: PlaytestResult) {
        assertFalse(result.summary(request).successful)
        val path = reports.newFolder().toPath()
        result.write(path, request)
        val failure = result.report.failures.single()
        assertEquals(listOf<Input>(Input.Send), failure.journal)
        val journal = Files.readAllLines(path.resolve("failure.journal"))
        assertEquals(ONE.inc(), journal.size)
        assertTrue(readEarlier(journal.first(), ONE).isEmpty())
        val json = Files.readString(path.resolve("index.json"))
        assertTrue("\"successful\":false" in json && "\"failureSeed\":${failure.seed}" in json)
        assertTrue("\"failureLine\":" in json && "\"failureOp\":" in json)
    }

    private companion object {
        const val INTERVAL = 10
        const val ONE = 1
        const val ZERO = 0
        const val SEED = 1L
    }
}
