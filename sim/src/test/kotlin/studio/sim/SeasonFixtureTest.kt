package studio.sim

import kotlinx.serialization.json.Json
import org.junit.Test
import studio.engine.world.Carry
import studio.kernel.FlagId
import studio.script.model.story.EndingTable
import studio.script.model.story.EndingTable.Settled
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The small season of phase 75: two questions, three endings, an epilogue, and media that nobody has made yet. */
internal class SeasonFixtureTest {
    private val season = LocalSimulation.load(FIXTURE)
    private val table = season.endings()

    @Test
    fun everyOptionOfBothEpisodesCanBeChosen() {
        var starts = setOf(Carry())
        for (pack in season.episodes) {
            val routes = MiniRoutes(season.title, pack)
            starts.forEach(routes::explore)
            assertEquals(setOf(Stop.ENDED), routes.stops, pack.header.name)
            val seen = routes.report()
            assertEquals(emptySet(), seen.options.filterValues { it == NONE }.keys, pack.header.name)
            assertTrue(seen.full, "${pack.header.name}: lines nobody reads ${seen.unreachable}, ${seen.branches}")
            starts = routes.carries.toSet()
        }
        val questions = season.episodes.map { pack -> pack.interactions.map { it.options.size } }
        assertEquals(listOf(listOf(TWO), listOf(TWO), emptyList()), questions)
    }

    @Test
    fun theThreeEndingsAreReadFromTheTableUnderTheirIds() {
        assertEquals(listOf("home", "hammer", "adrift"), table.endings.map { it.id.value })
        assertEquals(season.episodes.size, table.after.inc(), "the episode behind the last one is the epilogue")
        assertTrue(table.epilogue)
    }

    /** The script asks for the flag and the table for the choice, so both must name the same option. */
    @Test
    fun oneEndingNeedsAnAnswerFromEpisodeOne() {
        val needs = table.endings.filter { ending -> ending.whenAny.any { it.chose.isNotEmpty() } }
        assertEquals("home", needs.single().id.value)
        val said = table.chose.single()
        assertEquals(Settled(FIRST, interaction = NONE, option = NONE), said)
        val options = season.episodes[said.episode.dec()].interactions[said.interaction].options
        assertEquals(listOf(said.option), options.indices.filter { FlagId("CLAPPER") in options[it].flags })
    }

    /** A clip with its still and a place join them when a table can name one: `@Shows` stands on no field yet. */
    @Test
    fun aPictureAndAVoiceStillWaitForTheirFiles() {
        val waiting = season.episodes.flatMap { it.header.assetRefs }.filter { it.placeholder }
        assertEquals(listOf("image", "voice"), waiting.map { it.kind })
    }

    private companion object {
        const val NONE = 0
        const val FIRST = 1
        const val TWO = 2
    }
}

/**
 * A pack carries its table as soon as the compiler reads `book/endings.toml` (P73.02). Until then a practice title keeps
 * it beside its script, in the form the pack will hold. The line in front of its name says that no road leads to it.
 */
internal fun CompiledInputs.endings(): EndingTable =
    EndingTable.TABLE.of(title) ?: run {
        val id = title.manifest.id.value
        val file = Fixtures.repoRoot().resolve("titles/_fixtures/$id/book/_endings.json")
        check(Files.isRegularFile(file)) { "$id has no table of endings" }
        Json.decodeFromString(EndingTable.serializer(), Files.readString(file))
    }

internal const val FIXTURE = "p75"
