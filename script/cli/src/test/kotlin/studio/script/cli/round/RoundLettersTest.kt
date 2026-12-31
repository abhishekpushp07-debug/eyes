package studio.script.cli.round

import studio.panel.PanelBook
import studio.panel.PanelDay
import studio.panel.PanelLanguage
import studio.panel.round.Round
import studio.panel.round.RoundDays
import studio.panel.round.RoundPeople
import studio.panel.round.RoundStory
import studio.script.model.Words
import studio.script.model.seal.Invitation
import studio.script.model.words.P57PageWords
import studio.script.model.words.P57Words
import studio.script.model.words.P60LetterWords
import java.nio.file.Files
import java.time.LocalDate
import java.util.Random
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class RoundLettersTest {
    private val random = Random(TWELVE.toLong())
    private val names = (ONE..TWELVE).map { "Guest number $it" }
    private val book =
        names.foldIndexed(PanelBook()) { index, book, name ->
            val language = PanelLanguage.entries[index % PanelLanguage.entries.size]
            assertNotNull(book.invite(name, "", language, PanelDay(FIRST)) { ByteArray(it).also(random::nextBytes) })
        }
    private val codes = book.guests.associate { it.door.number to it.door.code }
    private val round =
        Round(
            ONE,
            null,
            RoundStory("mini", ONE, through = ONE),
            RoundDays(PanelDay(FIRST), PanelDay(LocalDate.of(YEAR, MARCH, LAST).toEpochDay().toInt())),
            RoundPeople(TWELVE, PanelLanguage.entries, TWELVE, ONE),
        )
    private val first = RoundLetters(round, book, SPOKEN).all()
    private val second = RoundLetters(round, book, SPOKEN, LastRound(codes.keys - TWELVE, CHANGED), LINK).all()

    private fun everyDoorFindsItsCode(letters: Map<Int, String>) {
        assertEquals(TWELVE, letters.size)
        for ((door, text) in letters) {
            assertEquals(codes[door], Invitation.find(text)?.shown, text)
            assertEquals(listOf(door), codes.filterValues { it in text }.keys.toList())
            assertEquals(emptyList(), names.filter { it in text }, "a letter may be passed on, so it names nobody")
            assertFalse('{' in text, text)
        }
    }

    @Test
    fun everyDoorHasItsLetterAndEveryLetterItsCode() {
        everyDoorFindsItsCode(first)
        for (guest in book.guests) {
            val text = first.getValue(guest.door.number)
            val day = if (guest.language == PanelLanguage.HINDI) "9 मार्च 2027" else "9 March 2027"
            assertTrue(day in text, text)
        }
    }

    /** The ring has no name on the screen, and it is missing for whoever is not counted. He hears both, every time. */
    @Test
    fun everyLetterSaysWhereToTapAndWhatToDoWhenThereIsNothing() {
        val inApp =
            listOf(P57PageWords.PAGE_SAVE, P57PageWords.LEAVE_NAME, P57Words.YES_COUNTS)
                .map { Words.of(SPOKEN).text(it).substringBefore(':') } + Words.of(null).text(P57PageWords.PAGE_HEAD)
        val top =
            mapOf(
                PanelLanguage.HINGLISH to "sabse upar",
                PanelLanguage.HINDI to "सबसे ऊपर",
                PanelLanguage.ENGLISH to "very top",
            )
        for (letters in listOf(first, second)) {
            for (guest in book.guests) {
                val text = letters.getValue(guest.door.number)
                assertEquals(
                    emptyList(),
                    inApp.filter { "\"$it\"" !in text },
                    "he looks for the words that stand in the app",
                )
                assertEquals(listOf(guest.language), top.filterValues { it in text }.keys.toList(), text)
            }
        }
    }

    /** The words of a line up to its first place. */
    private fun P60LetterWords.begins(language: PanelLanguage) = text(language.tag).substringBefore('{')

    @Test
    fun everybodyReadsHisOwnLanguage() {
        val lines = listOf(first to P60LetterWords.UNTIL, second to P60LetterWords.LINK)
        for ((letters, line) in lines) {
            for (guest in book.guests) {
                val text = letters.getValue(guest.door.number)
                assertEquals(listOf(guest.language), PanelLanguage.entries.filter { line.begins(it) in text }, text)
            }
        }
    }

    @Test
    fun withoutALinkNoLetterSaysWhereTheAppIs() {
        val here = PanelLanguage.entries.map { P60LetterWords.LINK.begins(it) }
        assertEquals(emptyList(), first.values.filter { text -> here.any { it in text } })
    }

    @Test
    fun whoeverWasThereBeforeHearsThatSomethingWasChangedAndNeverWhere() {
        everyDoorFindsItsCode(second)
        for ((door, text) in second) {
            assertTrue(LINK in text)
            assertEquals(door != TWELVE, "$CHANGED" in text, "the twelfth came later and was never there before")
        }
        val quiet = RoundLetters(round, book, SPOKEN, LastRound(codes.keys)).all()
        everyDoorFindsItsCode(quiet)
        assertEquals(emptyList(), quiet.values.filter { " 0" in it }, "nothing changed is not worth a sentence")
        assertEquals(TWELVE, quiet.values.count { text -> second.values.none { it == text } })
    }

    @Test
    fun theOwnerSeesWhoseLetterIsWhich() {
        val folder = Files.createTempDirectory("letters-").resolve(RoundLetters.FOLDER)
        assertEquals(emptySet(), RoundLetters.lying(folder))
        Files.createDirectories(folder).resolve("door-31.txt").writeText("somebody who left")
        folder.resolve("notes.txt").writeText("his own")
        val list = RoundLetters(round, book, SPOKEN).write(folder)
        assertEquals(TWELVE + ONE, list.size)
        for (guest in book.guests) {
            val name = "door-%02d.txt".format(guest.door.number)
            assertEquals(ONE, list.count { name in it && it.contains("${guest.name}\t") })
            assertTrue(guest.door.code in folder.resolve(name).readText())
        }
        assertTrue("door-31.txt" in list.last() && "Do not send" in list.last())
        assertEquals(codes.keys + STRANGER, RoundLetters.lying(folder))
        assertEquals("his own", folder.resolve("notes.txt").readText())
    }

    private companion object {
        const val SPOKEN = "hi-Latn"
        const val ONE = 1
        const val TWELVE = 12
        const val STRANGER = 31
        const val CHANGED = 73
        const val FIRST = 20_000
        const val YEAR = 2027
        const val MARCH = 3
        const val LAST = 9
        const val LINK = "https://play.google.com/apps/testing/studio.example"
    }
}
