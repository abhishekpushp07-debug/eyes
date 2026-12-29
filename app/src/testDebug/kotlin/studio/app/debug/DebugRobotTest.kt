package studio.app.debug

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test
import studio.app.BootResult
import studio.app.MINI_ID
import studio.app.SessionHolder
import studio.app.TestGraph
import studio.app.TestPacks
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.EpisodeKey
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.EndingId
import studio.script.model.ir.EpisodePack
import studio.script.model.story.EndingTable
import studio.script.model.story.EndingTable.Ending
import studio.testkit.TestDispatchers
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class DebugRobotTest {
    @Test
    fun scriptedLaunchDrivesTheRealSessionToItsEnding() =
        runTest {
            val packs = TestPacks()
            val graph = TestGraph(TestDispatchers(testScheduler), packs).graph
            val holder = SessionHolder(graph, this)
            try {
                val boot = assertIs<BootResult.Ready>(holder.open(MINI_ID))
                val season =
                    boot.pack.manifest.seasons
                        .first()
                val key = EpisodeKey(MINI_ID, season.id, season.episodes.first().number)
                val episode = checkNotNull(packs.episode(key).getOrNull())
                val model = WorldProbe(episode, Vm.run(episode, World.start(boot.pack, episode)))
                val status = model.play(boot.session, RobotPolicy.FIRST, SEED)
                val frame = boot.session.state.value
                assertNull(frame.lastRejection)
                assertEquals(SessionStatus.EPISODE_ENDED, status)
                assertEquals(Status.ENDED, model.step.world.status)
                assertEquals(model.step.world.seq, frame.view.revealed)
                model.saysWhatTheToolReads(frame)
            } finally {
                holder.close()
            }
        }

    /** The app goes on from its save, whether the last answer is in it or not, and nobody could tell from the world. */
    @Test
    fun aRobotThatIsKilledComesToTheSameWorld() =
        runTest {
            val (whole, answers) = evening(emptyList())
            val places = (EPISODE until answers).toList()
            assertEquals(whole to answers, evening(places))
        }

    /** The hash of the session at the end, and how many answers it took. The app dies after each of [places]. */
    private suspend fun TestScope.evening(places: List<Int>): Pair<String, Int> {
        val packs = TestPacks()
        val graph = TestGraph(TestDispatchers(testScheduler), packs).graph
        val title = packs.installed(MINI_ID)
        val died = mutableListOf<Int>()
        for (place in places + null) {
            val process = Job(coroutineContext[Job])
            try {
                val scope = CoroutineScope(coroutineContext + process)
                val session = checkNotNull(graph.session(MINI_ID).open(scope, title).getOrNull())
                check(session.flush())
                val save = checkNotNull(graph.store(MINI_ID).load().getOrNull())
                val pack = checkNotNull(packs.episode(checkNotNull(save.current).key).getOrNull())
                val robot = checkNotNull(save.probe(title, pack))
                robot.play(session, RobotPolicy.RANDOM, SEED, place) {
                    died += it
                    throw Killed()
                }
                assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
                assertEquals(places, died)
                assertEquals(session.debugHash(), WorldHash.of(robot.step.world))
                return WorldHash.of(robot.step.world) to robot.answers
            } catch (_: Killed) {
                assertEquals(listOf("${died.last()}"), listOf(lastWord(died.last())).read("KILLED"))
            } finally {
                process.cancelAndJoin()
            }
        }
        error("It never ended")
    }

    private class Killed : Exception()

    /** The table comes with the last episodes and names the ending by what was settled on the way. */
    private fun WorldProbe.saysWhatTheToolReads(frame: SessionState) {
        val chosen = checkNotNull(step.world.result).attempts.first { it.settled != null }
        val answer = EndingTable.Settled(EPISODE, chosen.index, checkNotNull(chosen.settled))
        val rows = listOf(answer, answer.copy(option = answer.option.inc())).map { EndingTable.Row(chose = listOf(it)) }
        val endings = listOf("far-home", "adrift").zip(rows) { id, row -> Ending(EndingId(id), id, listOf(row)) }
        for ((after, ending) in mapOf(EPISODE to "far-home", EPISODE.inc() to "")) {
            val table = EndingTable.TABLE.name to EndingTable.TABLE.encode(EndingTable(after, endings))
            val last = EpisodePack(pack.header, pack.ops, pack.interactions, direction = pack.direction + table)
            assertEquals(listOf("1", ending), WorldProbe(last, step).report(frame).read("EPISODE"))
        }
        assertEquals(listOf("1", ""), report(frame).read("EPISODE"))
        val hash = WorldHash.of(step.world)
        assertEquals(listOf(hash, SessionStatus.EPISODE_ENDED.name), report(frame).read("ROBOT"))
        val playing = report(frame.copy(status = SessionStatus.PLAYING))
        assertEquals(listOf(hash, SessionStatus.PLAYING.name), listOf(playing.single()).read("ROBOT"))
    }

    /** The form of a line stands in the tool alone. The whole line has to fit, and the episode comes first. */
    private fun List<String>.read(name: String): List<String> {
        val tool = File("../tools/device/season_run.py").readLines()
        val form = tool.first { it.startsWith("$name = re.compile(r\"") }.substringAfter('"').substringBeforeLast('"')
        val line = if (name == "EPISODE") first() else last()
        return assertNotNull(Regex(form).matchEntire(line), line).destructured.toList()
    }
}

private const val EPISODE = 1
private const val SEED = 1L
