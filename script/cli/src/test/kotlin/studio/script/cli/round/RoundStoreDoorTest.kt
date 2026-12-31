package studio.script.cli.round

import studio.panel.PanelBook
import studio.panel.PanelDay
import studio.panel.PanelLanguage
import studio.script.cli.runCli
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * The page of the owner (`docs/book3/round-store.md`) has him invite the reviewer of the store in English, beside the
 * players, and says that this one is not of the twelve. A round that is made by the page has to be clear.
 */
@Suppress("MagicNumber") // Doors, counted, and one fixed random byte.
class RoundStoreDoorTest : RoundFixture() {
    private val hindi = PanelLanguage.HINDI

    /** The command of the page as it stands there. */
    private val command =
        Fixtures
            .repoRoot()
            .resolve("docs/book3/round-store.md")
            .readText()
            .lines()
            .first { it.startsWith("studioc panel invite ~/round --name store") }

    private fun invitedByThePage(players: PanelBook): PanelBook {
        val file = Files.writeString(folder.resolve("panel-book.json"), players.text())
        val words = command.removePrefix("studioc ").replace("~/round", "$folder").split(' ')
        val output = PrintStream(ByteArrayOutputStream(), true, Charsets.UTF_8)
        assertEquals(0, runCli(words.toTypedArray(), season, output))
        return assertNotNull(PanelBook.read(file.readText()))
    }

    private fun doors(
        book: PanelBook,
        people: Int = 2,
    ): List<String> {
        val title = RoundTitle.of(practice.title, "s1/e2")
        val round = round(languages = listOf(hindi), people = people)
        return RoundCheck(round, RoundThings(book = book), today)
            .answers { title }
            .first { it.part == RoundPart.DOORS }
            .lines()
    }

    @Test
    fun theReviewerOfTheStoreIsNotOneOfTheTwelve() {
        assertEquals(emptyList(), doors(invitedByThePage(book(hindi, hindi))))
    }

    @Test
    fun beforeAnybodyElseIsInvitedTheReviewerIsNobody() {
        val said = doors(invitedByThePage(PanelBook())).single()
        assertContains(said, "0 are invited, and 1 should finish the first episode")
    }

    /** Everybody else who reads what is not in the round is still named, and one too many is one too many. */
    @Test
    fun aPlayerIsCountedAsBefore() {
        val stranger = "Storey"
        val book =
            assertNotNull(
                book(hindi).invite(stranger, "", PanelLanguage.ENGLISH, PanelDay(today.number)) { ByteArray(it) { 9 } },
            )
        assertContains(doors(book).single(), "door 2 reads english, which is not in this round")
        assertContains(
            doors(invitedByThePage(book(hindi, hindi)), people = 1).single(),
            "2 are invited, and the round is for 1",
        )
    }
}
