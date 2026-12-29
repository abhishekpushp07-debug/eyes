package studio.sim

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Test
import studio.app.debug.RobotPolicy
import studio.app.debug.WorldProbe
import studio.app.debug.ending
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.SeasonState
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.EndingId
import studio.kernel.Hash
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** What one episode came to: a phone with the same title, the same robot and the same seed has to come to the same. */
internal data class RobotEvening(
    val episode: Int,
    val hash: String,
    val ending: EndingId?,
    val answers: Int,
)

/**
 * The season as `tools/device/season_run.py` has it played: the robot of the debug app itself, and the seed of an episode
 * is its number.
 */
internal fun CompiledInputs.robotSeason(seed: (Int) -> Long = Int::toLong): List<RobotEvening> {
    var season = SeasonState()
    return episodes.mapIndexed { at, pack ->
        val episode = at.inc()
        val start = World.start(title, pack, season.carryFor(episode))
        val robot = WorldProbe(pack, Vm.run(pack, start), season = season)
        while (true) {
            check(robot.accept(robot.next(RobotPolicy.RANDOM, seed(episode)) ?: break)) { "Episode $episode: refused" }
        }
        val world = robot.step.world
        check(world.status == Status.ENDED) { "Episode $episode stops at ${world.cursor.pc}: ${world.status}" }
        season = season.record(checkNotNull(world.result))
        RobotEvening(episode, WorldHash.of(world), robot.ending(), robot.answers)
    }
}

/** Only the task `robotSeason` runs it. season_run.py holds the phone against these lines. */
internal class RobotSeasonRun {
    @Test
    fun theRobotOfThePhonePlaysTheSeason() {
        val id = System.getProperty("studio.title")
        val build = Fixtures.repoRoot().resolve("build")
        val lines =
            renew(
                build.resolve("reports/device/season-$id-computer.jsonl"),
                { LocalSimulation.load(id).robotSeason() },
            ) {
                val hash = Hash.sha256(Files.readAllBytes(build.resolve("titles/$id/index.json"))).hex
                it.lines(hash, System.getProperty("studio.engine"))
            }
        System.out.appendLine("$id: ${lines.map { it.answers }} answers, ${lines.mapNotNull { it.ending }}")
    }
}

internal fun List<RobotEvening>.lines(
    build: String,
    engine: String,
): String =
    joinToString("") { evening ->
        val line =
            buildJsonObject {
                put("build", build.take(SIGNS))
                put("engine", engine.take(SIGNS))
                put("episode", evening.episode)
                put("ending", evening.ending?.value)
                put("hash", evening.hash)
                put("answers", evening.answers)
            }
        "$line\n"
    }

/** `SIGNS` of season_run.py. */
private const val SIGNS = 12

internal class RobotSeasonTest {
    private val title = LocalSimulation.load(FIXTURE)

    @Test
    fun theSameSeedsComeToTheSameWorldsAndOthersDoNot() {
        val season = title.robotSeason()
        assertEquals(title.episodes.indices.map(Int::inc), season.map { it.episode })
        assertEquals(season, title.robotSeason())
        val others = (FIRST..SEEDS).map { shift -> title.robotSeason { (it + shift).toLong() } }
        assertTrue(others.any { it != season }, "no seed changes an answer")
    }

    /** What an evening leaves behind is in the world of the next one, so a phone that loses it is found out. */
    @Test
    fun anotherAnswerInTheFirstEveningIsSeenInTheLast() {
        val last =
            (FIRST..SEEDS).map { seed ->
                title
                    .robotSeason { episode -> (if (episode == FIRST) seed else episode).toLong() }
                    .last()
                    .hash
            }
        assertNotEquals(FIRST, last.distinct().size)
    }

    @Test
    fun theToolReadsEveryFieldOfALine() {
        val evenings = title.robotSeason()
        val lines = evenings.lines("0123456789abcdef", "fedcba9876543210").trimEnd().lines()
        val fields = lines.map { Json.parseToJsonElement(it).jsonObject }
        val worlds = fields.map { it.text("hash") to it.getValue("answers").jsonPrimitive.int }
        assertEquals(evenings.map { it.hash to it.answers }, worlds)
        val made = fields.map { it.text("build") to it.text("engine") }.toSet()
        assertEquals(setOf("0123456789ab" to "fedcba987654"), made)
        assertEquals(evenings.map { it.ending == null }, fields.map { it.getValue("ending") is JsonNull })
        val tool = Files.readString(Fixtures.repoRoot().resolve("tools/device/season_run.py"))
        for (name in listOf("hash", "ending", "answers")) assertTrue("same[\"$name\"]" in tool, name)
        assertTrue("SIGNS = $SIGNS\n" in tool)
    }

    private fun JsonObject.text(name: String): String = getValue(name).jsonPrimitive.content

    private companion object {
        const val FIRST = 1
        const val SEEDS = 12
    }
}
