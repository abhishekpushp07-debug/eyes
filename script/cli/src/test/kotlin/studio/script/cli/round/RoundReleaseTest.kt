package studio.script.cli.round

import studio.panel.round.PlaceholderYes
import studio.panel.round.RoundStory
import studio.script.cli.Refusal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the owner has not agreed to never reaches a stranger, and what he has agreed to is not in his way. */
@Suppress("MagicNumber") // Episodes count from one.
class RoundReleaseTest {
    /** Its first episode has everything. In the second an attic stands in for the real one, and a cellar has no file. */
    private val practice =
        PracticeRound().apply {
            for (name in listOf("return-gate", "return-slip")) picture("box-back", name, "img/e1", standIn = false)
            picture("box-front", "attic")
            photos("e2", "00:05 Nell", "attic", "cellar")
            for (name in listOf("attic", "cellar")) describe("e2", name)
        }

    private fun story(
        through: Int,
        vararg digests: String,
    ) = RoundStory("mini", 1, through, digests.map { PlaceholderYes("attic", it) })

    private fun release(story: RoundStory) = RoundTitle.release(practice.title, story).released

    private fun refused(story: RoundStory) =
        assertTrue("does not compile" in assertFailsWith<Refusal> { release(story) }.message.orEmpty())

    @Test
    fun aRoundIsNotStoppedByWhatComesAfterIt() {
        val released = release(story(1))
        assertTrue(released.folder.pack.release, "an app for players opens nothing else")
        assertEquals(listOf("s1/e01"), released.episodes)
        val whole = assertFailsWith<Refusal> { release(story(2)) }
        assertFalse("cellar" in whole.message.orEmpty(), "no name of a picture stands in a refusal")
    }

    @Test
    fun aStandInPassesOnlyAsTheFileHeSaidYesTo() {
        val attic = RoundTitle.of(practice.title, "s1/e2").met.first { it.second.asset == "attic" }.second
        val yes = attic.digest.orEmpty()
        refused(story(2, yes))
        practice.picture("box-front", "cellar", standIn = false)
        refused(story(2))
        refused(story(2, "0".repeat(yes.length)))
        assertTrue(release(story(2, yes)).folder.pack.release)
        practice.picture("box-back", "attic")
        refused(story(2, yes))
    }

    /** What the first episode shows is needed, wherever else it stands. */
    @Test
    fun aPictureOfBothEpisodesIsNoLaterOne() {
        practice.photos("e1", "23:50 Nell", "cellar")
        practice.describe("e1", "cellar")
        refused(story(1))
    }
}
