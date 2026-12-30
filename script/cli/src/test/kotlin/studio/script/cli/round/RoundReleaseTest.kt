package studio.script.cli.round

import studio.panel.round.PlaceholderYes
import studio.panel.round.RoundStory
import studio.script.cli.Refusal
import kotlin.io.path.appendText
import kotlin.io.path.writeText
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
        season: Int = 1,
    ) = RoundStory("mini", season, through, digests.map { PlaceholderYes("attic", it) })

    /** The yes to the file that lies there now. */
    private fun yes(asset: String): PlaceholderYes {
        val met =
            RoundTitle
                .of(practice.title, "s1/e2")
                .met
                .first { it.second.asset == asset }
                .second
        return PlaceholderYes(asset, met.digest.orEmpty())
    }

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
        val yes = yes("attic").digest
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

    /** He sees it before the first line. That somebody sends it to him days later changes nothing. */
    @Test
    fun theWallpaperIsNoPictureOfTheDayOnWhichItIsSent() {
        practice.picture("box-front", "cellar", standIn = false)
        practice.picture("box-back", "wall")
        practice.change("title.toml", "[phone]", "[phone]\nwallpaper = \"wall\"")
        practice.photos("e2", "00:05 Nell", "wall")
        refused(story(1))
        val released = release(story(1).copy(placeholders = listOf(yes("wall"))))
        assertTrue("wall" in released.folder.pack.assets, "and the words of that later photo are not needed yet")
    }

    @Test
    fun aRealPictureThatWasExchangedSinceHisYesIsNotReleased() {
        practice.picture("box-front", "cellar", standIn = false)
        val gate = yes("return-gate")
        val other = gate.copy(digest = gate.digest.reversed())
        val why = assertFailsWith<Refusal> { release(story(1).copy(accepted = listOf(other))) }.message.orEmpty()
        assertTrue("1 things of this round are not ready" in why, why)
        assertTrue(release(story(1).copy(accepted = listOf(gate))).folder.pack.release)
    }

    @Test
    fun aPaperOfALaterEpisodeMayWaitForItsPages() {
        practice.picture("box-front", "cellar", standIn = false)
        val file = "id = 'paper'\nfolder = 'a'\nname = 'Paper'\nkind = 'document'\ndate = '29 Feb 2024'\ndoc = 'd'"
        val folder = "[[folder]]\nid = 'a'\nname = 'A'\n"
        practice.title.resolve("files.toml").writeText("$folder[[file]]\n$file\nvisibleFrom = 'always'\n")
        val bindings = practice.title.resolve(practice.bindings("e2"))
        bindings.appendText("\n[[doc]]\nid = 'd'\ntemplate = 'typed'\n")
        val first = release(story(1)).folder.pack
        assertEquals(emptyList(), first.files?.files.orEmpty(), "and nobody sees yet that there will be one")
        val yes = yes("attic").digest
        refused(story(2, yes))
        bindings.appendText("pages = ['One page.']\n")
        assertEquals(
            1,
            release(story(2, yes))
                .folder.pack.files
                ?.files
                .orEmpty()
                .size,
        )
    }

    /** Every season counts its episodes from one. */
    @Test
    fun aRoundOfTheSecondSeasonHoldsTheWholeFirstOne() {
        practice.picture("box-front", "cellar", standIn = false)
        practice.again()
        refused(story(1, season = 2))
        val yes = yes("attic").digest
        assertEquals(listOf("s1/e01", "s1/e02", "s2/e01"), release(story(1, yes, season = 2)).episodes)
    }

    @Test
    fun theFirstEveningOfALaterSeasonStopsNobodyInTheFirst() {
        practice.again()
        practice.season = "s2"
        practice.photos("e1", "23:50 Nell", "vault")
        assertEquals(listOf("s1/e01"), release(story(1)).episodes)
        refused(story(1, yes("attic").digest, season = 2))
    }
}
