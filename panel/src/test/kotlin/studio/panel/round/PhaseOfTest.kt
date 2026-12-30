package studio.panel.round

import org.junit.Test
import studio.engine.world.EpisodeKey
import studio.kernel.SeasonId
import studio.panel.BrokenHow
import studio.panel.LostWhy
import studio.panel.MiniTitle
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.story.StoryEvents
import studio.testkit.Fixtures
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** `operation phase` for lines of the practice title: a message, a reply, a picture, a clue, the clock, a call, and so on. */
private val PLACES =
    "13 17, 14 18, 16 19, 17 20, 18 21, 30 28, 40 22, 41 21, 44 20, 53 22"
        .split(", ")
        .associate { it.substringBefore(' ').toInt() to it.substringAfter(' ').toInt() }

class PhaseOfTest {
    private val pack = MiniTitle.script(EpisodeKey(MiniTitle.id, SeasonId("s1"), FIRST))
    private val plan by lazy {
        val book1 =
            Fixtures
                .repoRoot()
                .resolve("docs/book1")
                .toFile()
                .list()
                .orEmpty()
        val first = numbers("""phase-(\d+)\.md""", book1.joinToString("\n"))
        val third = numbers("""^0(\d\d) \S""", Fixtures.read("docs/book3/plan.txt"))
        // Book 2 lies sealed on its own branch and holds the phases between the two.
        first + third + (first.max()..third.min())
    }

    private fun numbers(
        row: String,
        text: String,
    ): List<Int> {
        val found = Regex(row, RegexOption.MULTILINE).findAll(text)
        return found.map { it.groupValues.last().toInt() }.toList()
    }

    @Test
    fun everyToolTheEngineKnowsHasAPhaseOfThePlan() {
        val source = Fixtures.read("engine/src/main/kotlin/studio/engine/vm/ToolKinds.kt")
        val kinds = Regex(""""(\w+)" to Kind\(""").findAll(source).map { it.groupValues.last() }.toList()
        assertTrue("clock" in kinds && "exhibit" in kinds, "the table has moved: $kinds")
        for (kind in kinds) assertContains(plan, assertNotNull(PhaseOf.ofTool(kind), "Nobody entered $kind").phase)
        assertNull(PhaseOf.ofTool("unheard of"))
    }

    @Test
    fun everyEventTheStoryKnowsHasAPhaseOfThePlan() {
        val source = Fixtures.read("script/model/src/main/kotlin/studio/script/model/story/StoryEvents.kt")
        val rows = Regex("""(?:String =|^) +"([a-z.]+)",?$""", RegexOption.MULTILINE).findAll(source)
        val kinds = rows.map { it.groupValues.last() }.toList()
        assertTrue("card" in kinds && kinds.containsAll(StoryEvents.silent), "the table has moved: $kinds")
        for (kind in kinds) assertContains(plan, assertNotNull(PhaseOf.ofEvent(kind), "Nobody entered $kind").phase)
        assertNull(PhaseOf.ofEvent("unheard.of"))
    }

    @Test
    fun whatBrokeIsTheBuildersAndNeverTheWriters() {
        for (at in pack.ops.indices) {
            val under = PhaseOf.of(pack, at)
            assertEquals(under.copy(by = Hands.BUILDER), PhaseOf.of(pack, at, BrokenHow.FELL))
            for (how in BrokenHow.entries - BrokenHow.FELL) {
                assertEquals(Hands.BUILDER, PhaseOf.of(pack, at, how).by)
                assertEquals("Saves and updates", PhaseOf.of(pack, at, how).name)
            }
        }
        assertContains(plan, PhaseOf.of(pack, FIRST, BrokenHow.BACKUP).phase)
    }

    @Test
    fun everyKindOfQuestionHasAPhaseOfThePlan() {
        val kinds = Presentation.entries.map { InteractionDef(it, null, Resolution.COMMIT, "", null, emptyList()) }
        val all = EpisodePack(pack.header, kinds.indices.map(Op::Ask), kinds)
        for (at in kinds.indices) {
            val phase = PhaseOf.of(all, at)
            assertContains(plan, phase.phase)
            assertTrue(phase.name.isNotBlank())
        }
        for (at in pack.ops.indices) assertContains(plan, PhaseOf.of(pack, at).phase)
    }

    @Test
    fun aPlaceKnowsWhatStoodOnTheScreen() {
        assertEquals(PLACES, PLACES.mapValues { (at, _) -> PhaseOf.of(pack, at).phase })
        assertEquals(Hands.BOTH, PhaseOf.of(pack, PLACES.keys.first()).by)
    }

    @Test
    fun whatIsNoQuestionHasAPhaseToo() {
        val sender = pack.ops.firstNotNullOf { (it as? Op.Say)?.from }
        val ops =
            listOf(
                Op.Say(sender, Body.Media("photo")),
                Op.Narrate(listOf("Rain.")),
                Op.Lock("Done", endsEpisode = true),
            )
        val kinds = listOf("recorder.on", "email", "ledger.open", "call.missed", "group.left")
        val all = EpisodePack(pack.header, ops + kinds.map { Op.Sys(SysEvent(it)) })
        val expected =
            listOf(
                "Photographs, voice notes and documents",
                "Scenes away from the phone",
                "Lock screen and notifications",
                "The recorder",
                "Lock screen and notifications",
                "Compare, cross-examine, the day page",
                "Calls",
                "The conversation",
            )
        assertEquals(expected, all.ops.indices.map { PhaseOf.of(all, it).name })
    }

    @Test
    fun wordsThatNobodyUnderstoodAreTheWritersWhateverToolStoodBesideThem() {
        for (at in PLACES.keys) {
            for (why in LostWhy.entries - LostWhy.WHAT_TO_DO) {
                assertEquals(Hands.WRITER, PhaseOf.of(pack, at, why).by)
                assertEquals("The story of episodes 1 to 3", PhaseOf.of(pack, at, why).name)
            }
            assertEquals(PhaseOf.of(pack, at), PhaseOf.of(pack, at, LostWhy.WHAT_TO_DO))
        }
        val names =
            (FIRST..LAST).map { episode ->
                val later = EpisodePack(pack.header.copy(episode = episode), pack.ops, pack.interactions)
                PhaseOf.of(later, FIRST, LostWhy.WHO).phase
            }
        assertEquals("55, 55, 55, 60, 60, 60, 66, 66, 66, 69, 69, 69, 74, 74", names.joinToString())
        assertTrue(plan.containsAll(names))
    }

    private companion object {
        const val FIRST = 1
        const val LAST = 14
    }
}
