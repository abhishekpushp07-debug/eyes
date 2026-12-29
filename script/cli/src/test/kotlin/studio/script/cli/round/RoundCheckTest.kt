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
import studio.script.cli.CONTENT_ERROR
import studio.script.cli.SUCCESS
import studio.script.cli.USAGE
import studio.script.cli.runCli
import studio.script.compiler.text.Glossary
import studio.script.compiler.text.SecondReader
import studio.script.compiler.text.TwinLine
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Days, doors and episodes, counted.
class RoundCheckTest {
    @get:Rule val temporary = TemporaryFolder()
    private val season: Path by lazy { temporary.newFolder("season").toPath() }
    private val folder: Path by lazy { Files.createDirectory(season.resolve("one")) }
    private val today = PanelDay(LocalDate.now().toEpochDay().toInt())

    /** The practice title with a file for everything it shows. */
    private val practice by lazy {
        PracticeRound().apply {
            for (name in listOf("return-gate", "return-slip")) picture("box-back", name, "img/e1", standIn = false)
        }
    }

    private fun round(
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

    private fun book(vararg languages: PanelLanguage) =
        languages.foldIndexed(PanelBook()) { at, book, language ->
            assertNotNull(book.invite("Quartz $at", "", language, today) { ByteArray(it) { n -> (n + at).toByte() } })
        }

    private fun report(
        title: RoundTitle,
        through: Int = 2,
        vararg findings: RoundFinding,
    ) = "${RobotsReport("mini", through, title.digest, findings.toList()).json()}"

    private fun lines(
        round: Round,
        things: RoundThings,
        title: () -> RoundTitle,
    ) = RoundCheck(round, things, today)
        .answers(title)
        .also {
            assertEquals(
                RoundPart.entries,
                it.map { one ->
                    one.part
                },
            )
        }.flatMap { it.lines() }

    private fun hindi(target: String) =
        LanguageTable(
            PanelLanguage.HINDI,
            listOf(1 to TwinLine("e1.door", "The door is open.", target, "e1.story:4")),
            Glossary(),
            SecondReader("aa", emptyList()),
        )

    @Test
    fun fiveFaultsGiveFiveLinesAndFourNames() {
        practice.picture("box-front", "attic")
        practice.photos("e2", "00:05 Nell", "attic")
        val both = listOf(PanelLanguage.ENGLISH, PanelLanguage.HINDI)
        val before = RoundTitle.of(practice.title, "s1/e2")
        val stands = RoundFinding(Clears.US, "Episode 2: a season stands still, seed 7")
        val lines =
            lines(
                round(languages = both).run { copy(days = days.copy(last = PanelDay(today.number - 1))) },
                RoundThings(report(before, 2, stands), book(PanelLanguage.HINDI), listOf(hindi(""))),
            ) { before }
        val digest =
            before.met
                .first { it.second.asset == "attic" }
                .second.digest
                .orEmpty()
        val expected =
            listOf(
                "robots · the studio · ${stands.says}",
                "placeholders · the owner · Episode 2: image attic is a stand-in. A yes to it in round.json names the digest $digest",
                "placeholders · the writer · Episode 2: image attic has no words for somebody who cannot see or hear it",
                "languages · a translator · hindi is not whole: gaps 1, lines 1. The first: e1.story:4 has no translation",
                "days · the owner · the last day was ${PanelDay(today.number - 1)}",
            )
        assertEquals(expected, lines)
        assertEquals(4, lines.distinctBy { it.split(" · ")[1] }.size)

        practice.describe("e2", "attic")
        val after = RoundTitle.of(practice.title, "s1/e2")
        val things = RoundThings(report(after), book(PanelLanguage.HINDI), listOf(hindi("दरवाज़ा खुला है।")))
        val lastDay =
            round(languages = both, yes = listOf(PlaceholderYes("attic", digest))).run {
                copy(days = days.copy(last = today))
            }
        val none = lines(lastDay, things) { after }
        assertEquals(emptyList(), none)
    }

    private fun check(
        title: Path = practice.title,
        vararg more: String,
    ): Pair<Int, String> {
        val bytes = ByteArrayOutputStream()
        val words = arrayOf("round", "check", "$folder", "$title", *more)
        val code = runCli(words, season, PrintStream(bytes, true, Charsets.UTF_8))
        return code to bytes.toString(Charsets.UTF_8)
    }

    @Test
    fun withoutThePlayOfTheRobotsItIsNotFine() {
        folder.resolve(Round.FILE).writeText(round(through = 1).text())
        season.resolve("panel-book.json").writeText(book(PanelLanguage.ENGLISH).text())

        fun robots(report: String?): String {
            report?.let(folder.resolve(RobotsReport.FILE)::writeText)
            val (code, said) = check()
            assertEquals(CONTENT_ERROR, code, said)
            assertTrue("In the way: 1" in said, said)
            return said.lines().single { it.startsWith("robots") }
        }
        assertTrue("not run: there is no through.json" in robots(null))
        assertTrue("cannot be read" in robots("{\"title\": \"mini\"}"))
        val whole = RoundTitle.of(practice.title, "s1/e2")
        assertTrue("is of another build" in robots(report(whole, 1)), "a later episode is in it")
        val title = RoundTitle.of(practice.title, "s1/e1")
        assertTrue("is of another build" in robots(report(title, 2)))
        folder.resolve(RobotsReport.FILE).writeText(report(title, 1))
        val (code, said) = check()
        assertEquals(SUCCESS, code, said)
        assertTrue("Nothing stands in the way" in said, said)
        assertTrue("later episodes · the writer · only told: Left out: episodes 1" in said, said)
        practice.change("seasons/s1/e1.story", "23:50 Nell: ", "23:50 Nell: Well, ")
        assertEquals(CONTENT_ERROR, check().first, "one word later the robots have played another story")
    }

    @Test
    fun whatNeedsNoTitleIsLookedAtWithoutOne() {
        val missing = lines(round(through = 3), RoundThings()) { RoundTitle.of(practice.title, "s1/e3") }
        assertEquals(4, missing.count { "the writer · not run" in it }, "$missing")
        assertTrue(missing.any { "later episodes · the writer · There is no episode s1/e3 here" in it }, "$missing")
        assertTrue(missing.any { "doors · the owner · not run: there is no panel book" in it }, "$missing")
        practice.bind("e2", "message(nell,\"Zebra\")", "attic")
        val broken = lines(round(), RoundThings()) { RoundTitle.of(practice.title, "s1/e2") }
        assertTrue(broken.any { "later episodes · the writer · The title does not compile" in it }, "$broken")
        assertFalse(broken.any { "Zebra" in it }, "no line of a story stands here")
    }

    @Test
    fun aRoundAfterAnotherAsksWhatACorrectionCosts() {
        val title = RoundTitle.of(practice.title, "s1/e2")
        val cost = RoundFinding(Clears.US, "pin P01 is gone")

        fun corrections(things: RoundThings) =
            lines(round(number = 2), things) { title }.filter { it.startsWith("corrections") }
        val compare: Corrections = { old, new -> listOf(cost).filter { old !== new } }
        assertTrue("the studio · not run" in corrections(RoundThings()).single())
        assertTrue("the owner · not run: say --after" in corrections(RoundThings(corrections = compare)).single())
        val earlier = RoundTitle.of(practice.title, "s1/e1").released.folder
        val both = RoundThings(earlier = earlier, corrections = compare)
        assertEquals(listOf("corrections · the studio · pin P01 is gone"), corrections(both))
    }

    @Test
    fun theRoundBeforeItLiesBesideIt() {
        folder.resolve(Round.FILE).writeText(round(number = 3).text())
        assertTrue("round.json, after: there is no round 2 beside this one" in check().second)
        for (number in 1..2) {
            Files
                .createDirectory(
                    season.resolve("$number"),
                ).resolve(Round.FILE)
                .writeText(round(number = number).text())
        }
        assertTrue("Round 3 of mini, through episode 2" in check().second)
    }

    @Test
    fun everybodyWhoIsInvitedFitsIntoTheRound() {
        val title = RoundTitle.of(practice.title, "s1/e2")

        fun doors(
            book: PanelBook,
            people: Int = 1,
        ) = lines(round(people = people), RoundThings(report(title), book)) { title }
        assertTrue("nobody is invited" in doors(PanelBook()).single())
        assertTrue(
            "2 are invited, and the round is for 1" in
                doors(book(PanelLanguage.ENGLISH, PanelLanguage.ENGLISH)).single(),
        )
        val hindi = doors(book(PanelLanguage.ENGLISH, PanelLanguage.HINDI), people = 2)
        assertEquals(listOf("doors · the owner · door 2 reads hindi, which is not in this round"), hindi)
        assertFalse(hindi.any { "Quartz" in it }, "a name stands in the book and nowhere else")
        val few = round(people = 3).run { copy(people = people.copy(finishFirst = 2)) }
        val one = lines(few, RoundThings(report(title), book(PanelLanguage.ENGLISH))) { title }
        assertTrue("1 are invited, and 2 should finish the first episode" in one.single(), "$one")
    }

    @Test
    fun aPictureHeSaidYesToIsAskedAboutWhenItWasExchanged() {
        val title = RoundTitle.of(practice.title, "s1/e1")
        val gate = title.met.first { it.second.asset == "return-gate" }.second
        val things = RoundThings(report(title, 1), book(PanelLanguage.ENGLISH))

        fun accepted(vararg digests: String) =
            round(1).let { round ->
                val yes = digests.map { PlaceholderYes(gate.asset, it) }
                lines(round.copy(story = round.story.copy(accepted = yes)), things) { title }
            }
        assertEquals(emptyList(), accepted(), "nobody is asked about every real picture")
        assertEquals(emptyList(), accepted("0".repeat(64), gate.digest.orEmpty()))
        val asked =
            "placeholders · the owner · Episode 1: image return-gate was exchanged since the yes to it. " +
                "A yes to it in round.json under \"accepted\" names the digest ${gate.digest}"
        assertEquals(listOf(asked), accepted("0".repeat(64)))
    }

    @Test
    fun whatHeNeverSaidYesToIsToldAndStandsInNobodysWay() {
        val title = RoundTitle.of(practice.title, "s1/e1")
        val gate = title.met.first { it.second.asset == "return-gate" }.second

        fun told(accepted: List<PlaceholderYes>?) =
            RoundCheck(round(1).run { copy(story = story.copy(accepted = accepted)) }, RoundThings(), today).told(title)
        val line = "Episode 1: image return-gate has no yes. Its digest is ${gate.digest}"
        val all = told(emptyList())
        assertTrue(line in all, "$all")
        assertEquals(all - line, told(listOf(PlaceholderYes(gate.asset, gate.digest.orEmpty()))))
        assertTrue(told(null).single().startsWith("${all.size} real files have no yes in round.json"), "${told(null)}")
        folder.resolve(Round.FILE).writeText(round(1).text())
        val (code, said) = check()
        assertTrue("placeholders · the owner · only told: ${told(null).single()}" in said, said)
        assertEquals(CONTENT_ERROR, code)
    }

    @Test
    fun onlyThingsOfTheRoundStandInItsWay() {
        practice.picture("box-front", "attic")
        practice.photos("e2", "00:05 Nell", "attic", "cellar")
        val changed = listOf(PlaceholderYes("attic", "0".repeat(64)))

        fun things(through: Int) =
            RoundTitle.of(practice.title, "s1/e$through").let { title ->
                lines(
                    round(through, yes = changed),
                    RoundThings(report(title, through), book(PanelLanguage.ENGLISH)),
                ) { title }
            }
        assertEquals(emptyList(), things(1))
        val second = things(2)
        assertTrue(second.any { "the owner · Episode 2: image attic was exchanged since the yes to it" in it }, "$second")
        assertTrue(second.any { "the studio · Episode 2: image cellar has no file" in it }, "$second")
        val both = listOf(PanelLanguage.ENGLISH, PanelLanguage.HINDI)
        val title = RoundTitle.of(practice.title, "s1/e1")
        val things = RoundThings(report(title, 1), book(PanelLanguage.ENGLISH))
        val spoken = lines(round(1, languages = both), things) { title }
        assertEquals(listOf("languages · the studio · hindi: not run, there is no table of its lines"), spoken)
    }

    @Test
    fun itRefusesWhatIsNoRound() {
        assertTrue("There is no round.json" in check().second)
        folder.resolve(Round.FILE).writeText(round().text())
        assertEquals(USAGE, runCli(arrayOf("round", "build", "$folder", "${practice.title}"), season, silent))
        practice.change("title.toml", "id = \"mini\"", "id = \"other\"")
        assertTrue("The round is of mini, and this folder holds other" in check().second)
        Files.createDirectory(season.resolve(".git"))
        val (code, said) = check()
        assertEquals(CONTENT_ERROR, code)
        assertTrue("must not lie inside a git work tree" in said, said)
    }

    private val silent = PrintStream(ByteArrayOutputStream())
}
