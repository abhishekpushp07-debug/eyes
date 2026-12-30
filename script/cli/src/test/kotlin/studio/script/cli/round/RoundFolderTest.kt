package studio.script.cli.round

import studio.panel.PanelBook
import studio.panel.PanelLanguage
import studio.panel.round.Round
import studio.script.cli.CONTENT_ERROR
import studio.script.cli.PanelFolder
import studio.script.cli.PracticeTitle
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What lies in the folder of a round, above it and beside it. */
@Suppress("MagicNumber") // Rounds, counted.
class RoundFolderTest : RoundFixture() {
    @Test
    fun theRoundBeforeItLiesBesideIt() {
        folder.resolve(Round.FILE).writeText(round(number = 3).text())
        assertTrue("round.json, after: there is no round 2 beside this one" in check().second)
        for (number in 1..2) beside("$number", round(number = number))
        assertTrue("Round 3 of mini, through episode 2" in check().second)
    }

    /** A slip in a file of the owner's. It is looked for beside the round and never in itself, or that had no end. */
    @Test
    fun aRoundThatNamesItselfIsNoRound() {
        folder.resolve(Round.FILE).writeText(round(number = 3).text())
        beside("2", round(number = 2))
        val file = season.resolve("2").resolve(Round.FILE)
        file.writeText(file.readText().replace("\"after\": 1", "\"after\": 2"))
        assertTrue("round.json, after: there is no round 2 beside this one" in check().second)
    }

    private fun beside(
        name: String,
        round: Round,
    ) = Files.createDirectories(season.resolve(name)).resolve(Round.FILE).writeText(round.text())

    /** Which of the two is found first is the mood of the disk, and a round must not hang on that. */
    @Test
    fun ofTwoRoundsBeforeItNoneIsTakenByChance() {
        folder.resolve(Round.FILE).writeText(round(number = 2).text())
        beside("played", round())
        beside("played-copy", round())
        assertTrue("Round 2 of mini, through episode 2" in check().second, "a copy says the same")
        beside("a-try", round(through = 1))
        val (code, said) = check()
        assertEquals(CONTENT_ERROR, code)
        assertTrue("Round 1 is here more than once and not the same: a-try, played, played-copy." in said, said)
        beside("a-try", round(number = 4))
        assertTrue("Round 2 of mini, through episode 2" in check().second, "a later round is nothing to this one")
    }

    @Test
    fun theBookLiesBesideTheRoundOrOneFolderHigher() {
        folder.resolve(Round.FILE).writeText(round().text())

        fun doors() = check().second.lines().filter { it.startsWith("doors") }

        fun Path.keep(book: PanelBook) = resolve(PanelFolder.BOOK).writeText(book.text())
        assertTrue("there is no panel book" in doors().single())
        season.keep(book(PanelLanguage.HINDI))
        assertTrue("door 1 reads hindi" in doors().single())
        folder.keep(book(PanelLanguage.ENGLISH))
        assertEquals(emptyList(), doors(), "the nearer book is the book of this round")
    }

    @Test
    fun theBuildBeforeItIsOfTheSameTitle() {
        folder.resolve(Round.FILE).writeText(round(number = 2).text())
        beside("played", round())
        val stranger = PracticeRound().apply { change("title.toml", "id = \"mini\"", "id = \"other\"") }
        val other = season.resolve("other")
        PracticeTitle.write(RoundTitle.of(stranger.title, "s1/e1").released.folder, other)
        val (code, said) = check(practice.title, "--after", "$other")
        assertEquals(CONTENT_ERROR, code)
        assertTrue("--after is a build of another title" in said, said)
        val own = season.resolve("own")
        PracticeTitle.write(RoundTitle.of(practice.title, "s1/e1").released.folder, own)
        assertTrue("Round 2 of mini" in check(practice.title, "--after", "$own").second)
    }

    /** What is compiled for a look holds the whole story in clear, so it may not stay behind. */
    @Test
    fun nothingOfTheStoryIsLeftOnTheDisk() {
        val stages = Regex("round-\\d+")

        fun left() =
            checkNotNull(
                practice.title.parent
                    .toFile()
                    .list(),
            ).filter(stages::matches).toSet()
        val before = left()
        RoundTitle.of(practice.title, "s1/e1")
        practice.bind("e2", "message(nell,\"Zebra\")", "attic")
        check()
        assertEquals(before, left())
    }

    @Test
    fun theTextOfTheWriterIsNoFolderOfATitle() {
        folder.resolve(Round.FILE).writeText(round().text())
        val here = Files.createDirectories(season.resolve("Builders/one"))
        assertTrue("This is not the folder of a title" in check(here).second)
    }
}
