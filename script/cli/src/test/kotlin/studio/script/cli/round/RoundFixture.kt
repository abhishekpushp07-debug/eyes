package studio.script.cli.round

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.panel.PanelBook
import studio.panel.PanelDay
import studio.panel.PanelLanguage
import studio.panel.round.PlaceholderYes
import studio.panel.round.Round
import studio.panel.round.RoundDays
import studio.panel.round.RoundPeople
import studio.panel.round.RoundStory
import studio.script.cli.runCli
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import kotlin.test.assertNotNull

/** The owner's private folder of a season with one round in it, and the practice title. */
@Suppress("MagicNumber") // Days, doors and episodes, counted.
abstract class RoundFixture {
    @get:Rule val temporary = TemporaryFolder()
    internal val season: Path by lazy { temporary.newFolder("season").toPath() }
    internal val folder: Path by lazy { Files.createDirectory(season.resolve("one")) }
    internal val today = PanelDay(LocalDate.now().toEpochDay().toInt())

    /** The practice title with a file for everything it shows. */
    internal val practice by lazy {
        PracticeRound().apply {
            for (name in listOf("return-gate", "return-slip")) picture("box-back", name, "img/e1", standIn = false)
        }
    }

    internal fun round(
        through: Int = 2,
        number: Int = 1,
        languages: List<PanelLanguage> = listOf(PanelLanguage.ENGLISH),
        yes: List<PlaceholderYes> = emptyList(),
        people: Int = 1,
    ) = Round(
        number,
        (number - 1).takeIf { it > 0 },
        RoundStory("mini", 1, through, yes),
        RoundDays(PanelDay(today.number - 60), PanelDay(today.number + 30)),
        RoundPeople(people, languages, 1, 1),
    )

    internal fun book(vararg languages: PanelLanguage) =
        languages.foldIndexed(PanelBook()) { at, book, language ->
            assertNotNull(book.invite("Quartz $at", "", language, today) { ByteArray(it) { n -> (n + at).toByte() } })
        }

    internal fun check(
        title: Path = practice.title,
        vararg more: String,
    ): Pair<Int, String> {
        val bytes = ByteArrayOutputStream()
        val words = arrayOf("round", "check", "$folder", "$title", *more)
        val code = runCli(words, season, PrintStream(bytes, true, Charsets.UTF_8))
        return code to bytes.toString(Charsets.UTF_8)
    }
}
