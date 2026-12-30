package studio.script.cli.round

import studio.panel.PanelBook
import studio.panel.PanelGuest
import studio.panel.PanelLanguage
import studio.panel.round.Round
import studio.script.model.Words
import studio.script.model.words.P57PageWords
import studio.script.model.words.P60LetterWords
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.writeText

/** What the round before this one left: whose door had a letter then, and at how many places the story is different now. */
internal data class LastRound(
    val doors: Set<Int> = emptySet(),
    val changed: Int = 0,
)

/** One letter for each door of the book, in the language of that person. No letter names anybody. */
internal class RoundLetters(
    private val round: Round,
    private val book: PanelBook,
    /** The language of the title. The app speaks it to everybody, in whatever language he was written to. */
    private val spoken: String?,
    private val last: LastRound = LastRound(),
    /** Where the app is, when the store gives it out. Without it the owner sends the file. */
    private val link: String? = null,
) {
    fun all(): Map<Int, String> = book.guests.associate { it.door.number to letter(it) }

    private fun letter(guest: PanelGuest): String {
        val parts =
            if (guest.door.number in last.doors) {
                listOfNotNull(
                    P60LetterWords.BACK,
                    P60LetterWords.CHANGED.takeIf { last.changed > NONE },
                    P60LetterWords.SAME_CODE,
                )
            } else {
                listOf(P60LetterWords.INVITATION)
            }
        val end = listOfNotNull(P60LetterWords.LINK.takeIf { link != null }, P60LetterWords.UNTIL, P60LetterWords.LEAVE)
        val text = (parts + end).joinToString("\n\n", postfix = "\n") { it.text(guest.language.tag) }
        return values(guest).entries.fold(text) { all, (name, value) -> all.replace("{$name}", value) }
    }

    private fun values(guest: PanelGuest): Map<String, String> {
        // Whoever writes Hindi in Latin letters says the English months.
        val locale = Locale.forLanguageTag(if (guest.language == PanelLanguage.HINDI) "hi" else "en")
        val day =
            LocalDate.ofEpochDay(
                round.days.last.number
                    .toLong(),
            )
        return mapOf(
            "code" to guest.door.code,
            "count" to "${last.changed}",
            "link" to link.orEmpty(),
            "day" to day.format(DateTimeFormatter.ofPattern("d MMMM uuuu", locale)),
            // The settings belong to no title, and what belongs to none is English.
            "page" to Words.of(null).text(P57PageWords.PAGE_HEAD),
            "leave" to Words.of(spoken).text(P57PageWords.LEAVE_NAME),
        )
    }

    /**
     * Lays the letters into [folder] beside the round. Returns what the owner reads: whose letter is which, by the sign he
     * chose, and which file there belongs to nobody any more.
     */
    fun write(folder: Path): List<String> {
        Files.createDirectories(folder)
        for ((door, text) in all()) folder.resolve(name(door)).writeText(text)
        val nobodys = lying(folder) - book.guests.map { it.door.number }.toSet()
        return book.guests.map { "${name(it.door.number)}\t${it.name}\t${it.language.name.lowercase()}" } +
            nobodys.sorted().map { "${name(it)}\tPlease look: nobody in the book has this door. Do not send it" }
    }

    companion object {
        const val FOLDER = "letters"
        private const val NONE = 0
        private const val DOOR_SIGNS = 2
        private val file = Regex("""door-(\d{2})\.txt""")

        private fun name(door: Int) = "door-${door.toString().padStart(DOOR_SIGNS, '0')}.txt"

        /** The doors whose letters lie in this folder. */
        fun lying(folder: Path): Set<Int> {
            if (!Files.isDirectory(folder)) return emptySet()
            val names = folder.listDirectoryEntries().mapNotNull { file.matchEntire(it.name) }
            return names.map { it.groupValues.last().toInt() }.toSet()
        }
    }
}
