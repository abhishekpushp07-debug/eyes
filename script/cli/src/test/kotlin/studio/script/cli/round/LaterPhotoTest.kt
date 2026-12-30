package studio.script.cli.round

import studio.panel.round.PlaceholderYes
import studio.panel.round.RoundStory
import studio.script.cli.Refusal
import studio.script.cli.everything
import studio.testkit.Fixtures
import kotlin.io.path.readBytes
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A photo that lies in Files and in no message. Before its evening nobody finds it in a build, and it stops no round. */
@Suppress("MagicNumber") // Episodes count from one.
class LaterPhotoTest {
    private val practice =
        PracticeRound().apply {
            for (name in listOf("return-gate", "return-slip")) picture("box-back", name, "img/e1", standIn = false)
        }

    private val bytes = String(Fixtures.repoRoot().resolve("titles/_fixtures/box/box-front.webp").readBytes(), LATIN)

    /** Everything that tells of it: the picture, its two names and the folder it lies in. */
    private val traces = listOf(bytes, "roof-shot", "The roof from below", "Shots of the attic")

    private fun lies(visibleFrom: String) {
        val folder = "[[folder]]\nid = 'shots'\nname = 'Shots of the attic'\n"
        val file = "[[file]]\nid = 'roof'\nfolder = 'shots'\nname = 'The roof from below'\nkind = 'image'\n"
        val shown = "date = '29 Feb 2024'\nimage = 'roof-shot'\nvisibleFrom = $visibleFrom\n"
        practice.title.resolve("files.toml").writeText(folder + file + shown)
    }

    private fun painted(standIn: Boolean = false) =
        practice.picture("box-front", "roof-shot", "img/e2", standIn = standIn)

    private fun story(
        through: Int,
        season: Int = 1,
        vararg yes: PlaceholderYes,
    ) = RoundStory("mini", season, through, yes.toList())

    private fun release(story: RoundStory) = RoundTitle.release(practice.title, story).released.folder

    private fun found(story: RoundStory) = release(story).everything().let { build -> traces.filter { it in build } }

    private fun open(story: RoundStory) = RoundTitle.of(practice.title, story).open(story).map { it.says }

    private fun refused(story: RoundStory) = assertFailsWith<Refusal> { release(story) }.message.orEmpty()

    /** By the line or by the pin: both belong to the second evening. */
    private val second = listOf("{ episode = 2, anchor = 'pin(P04)' }", "'P04'")

    @Test
    fun beforeItsEveningNothingOfItIsInTheBuild() {
        painted()
        for (gate in second) {
            lies(gate)
            assertEquals(emptyList(), found(story(1)).map { it.take(20) }, gate)
            assertEquals(traces, found(story(2)), gate)
        }
    }

    @Test
    fun oneThatNobodyHasPaintedYetStopsNoRoundBeforeItsEvening() {
        for (gate in second) {
            lies(gate)
            assertEquals(emptyList(), found(story(1)), gate)
            assertEquals(emptyList(), open(story(1)), gate)
            assertTrue("does not compile" in refused(story(2)), gate)
        }
    }

    @Test
    fun theOwnerIsAskedAboutAStandInOnItsEveningAndNotBefore() {
        painted(standIn = true)
        for (gate in second) {
            lies(gate)
            assertEquals(emptyList(), open(story(1)), gate)
            assertEquals(emptyList(), found(story(1)), gate)
            val asked = open(story(2)).single()
            assertTrue(asked.startsWith("Episode 2: image roof-shot is a stand-in."), asked)
            assertTrue("does not compile" in refused(story(2)), gate)
            val yes = PlaceholderYes("roof-shot", asked.substringAfter("digest "))
            assertEquals(traces, found(story(2, yes = arrayOf(yes))), gate)
        }
    }

    @Test
    fun whatLiesThereFromTheStartIsNeededInTheFirstRound() {
        lies("'always'")
        assertTrue("does not compile" in refused(story(1)))
        painted(standIn = true)
        assertTrue(open(story(1)).single().startsWith("Episode 1: image roof-shot is a stand-in."))
        assertTrue("does not compile" in refused(story(1)))
        painted()
        assertEquals(traces, found(story(1)))
    }

    /** Every season counts its episodes from one, and the photo of the second season opens on its first evening. */
    @Test
    fun theFirstEveningOfTheNextSeasonIsLaterThanTheWholeFirstOne() {
        practice.again()
        val line = "00:03 Nell: The roof is open."
        val script = practice.title.resolve("seasons/s2/e1.story")
        script.writeText(script.readText().replaceFirst("! 00:02", "@ Nell\n$line\n! 00:04"))
        lies("{ episode = 1, anchor = 'message(nell,\"The roof is open.\")' }")
        for (through in 1..2) assertEquals(emptyList(), found(story(through)), "round through $through")
        assertTrue("does not compile" in refused(story(1, season = 2)))
        painted()
        for (through in 1..2) assertEquals(emptyList(), found(story(through)).map { it.take(20) }, "$through")
        assertEquals(traces, found(story(1, season = 2)))
        assertFalse("The roof is open." in release(story(2)).everything())
    }

    private companion object {
        val LATIN = Charsets.ISO_8859_1
    }
}
