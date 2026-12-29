package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.panel.PanelDay
import studio.panel.PanelReply
import studio.panel.PanelYes
import studio.panel.lineAt
import studio.script.model.pack.PackCodec
import studio.script.model.seal.BuildMark
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import kotlin.concurrent.thread
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PanelPageTest {
    @get:Rule val temporary = TemporaryFolder()
    private val evening by lazy { PanelEvening(temporary.newFolder().toPath(), temporary.newFolder().toPath()) }
    private val folder get() = evening.folder
    private val title get() = evening.title
    private val sheet get() = evening.sheet

    @Test
    fun aPlayersFileStandsBesideTheLinesWithinAMinute() {
        val output = ByteArrayOutputStream()
        val watch =
            thread {
                runCli(arrayOf("panel", "page", "$folder", "$title", "--watch"), folder, PrintStream(output, true))
            }
        until { Files.exists(folder.resolve(PanelFolder.PAGE)) }
        val names = listOf("Quartz", "Basalt", "Slate")
        names.forEach { evening.panel("invite", "$folder", "--name", it) }
        val marks = PanelFolder(folder).book().guests.map { it.door.mark }
        val start = System.nanoTime()
        for (mark in marks) {
            val yes = PanelYes(FIRST, FIRST, FIRST)
            val his = checkNotNull(BuildMark.of(mark))
            evening.player("3, stop, Someone just returned, DAY", "2, lost, CLOCK, WHO", yes = yes, mark = his)
        }
        until { (FIRST..names.size).all { "The road of player $it<" in evening.page } }
        val seconds = (System.nanoTime() - start) / NANOS
        watch.interrupt()
        watch.join()
        System.out.appendLine("three files on the page after $seconds s")
        assertTrue(seconds < MINUTE, "$seconds s")
        assertContains(evening.page, "<q>23:50 Nell: Someone just returned the book we lost last year.</q>")
        assertContains(
            evening.page,
            "Player 1: ${PanelDay(evening.today - THREE).spoken()}: stopped, back the next day",
        )
        assertContains(evening.page, "said: this lost me, who is this?")
        assertFalse("who came that far" in evening.page || "lost here" in evening.page, "a number over three players")
        assertContains("$output", "3 files")
    }

    @Test
    fun fiveFilesGiveCountsAndTheWorstLineComesFirst() {
        evening.nine()
        val all = evening.write()
        assertContains(all, "Most were lost in episode 1 at 23:50, line 17: 8 of the 9 who came that far.")
        val worst =
            all
                .substringAfter("<ol class=worst>")
                .substringBefore("</ol>")
                .split("<li>")
                .drop(FIRST)
        assertEquals(listOf("line 17", "line 53"), worst.map { it.substringAfter(", ").substringBefore("</small>") })
        assertContains(all, "<li>6 came back the next day</li><li>2 said: this lost me</li>")
        assertContains(all, "<li>2 chose “Cart B”</li>")
        assertContains(all, "<li>1 got past it with hint 1</li>")
        assertContains(all, "9 opened it, 7 finished it</p><p class=soft>the next one tonight? 1 yes</p>")
        assertEquals(linked(all), linked(all).filter { "id=\"$it\"" in all }.toSet())
        assertFalse("The road of" in all)
        filesOf("player").sorted().drop(FOUR).forEach { it.delete() }
        val four = evening.write()
        assertContains(four, "4 players")
        assertFalse(Regex("[0-9] of|who came|opened it").containsMatchIn(four), "a number over four players")
    }

    @Test
    fun aLineOfTwoStepsIsOnePlace() {
        repeat(FOUR) { evening.player("1, stop, ^Please tell me, DAY") }
        evening.player("1, stop, Please tell me, DAY")
        assertContains(evening.write(), "line 12: 5 of the 5 who came that far.")
    }

    @Test
    fun thePageSaysHowOldTheFilesAreAndCallsNobodyGoneForIt() {
        repeat(FOUR) { evening.player("30, left, Search the old") }
        evening.player("30, left, Search the old", handed = SIXTEEN)
        val old = evening.write()
        val days = listOf(SIXTEEN, NONE).map { PanelDay(evening.today - it).spoken() }
        assertContains(old, "Files handed in: ${days.first()} (1), ${days.last()} (4). What they did since then")
        assertContains(old, "5 of the 5 who came that far")
        filesOf("player").forEach { it.delete() }
        repeat(FOUR.inc()) { evening.player("30, left, Search the old", handed = THIRTY) }
        assertFalse("never came back" in evening.write(), "his file is as old as his last evening")
    }

    private fun linked(all: String) = Regex("href=\"#(.*?)\"").findAll(all).map { it.groupValues.last() }.toSet()

    @Test
    fun hostileTextIsShownAsText() {
        val bad =
            "</textarea></script><script>alert(1)</script>" +
                "<img src=x onerror='alert(2)'>\" onclick=\"alert(3) &lt; \u202e"
        evening.player("3, left, Someone just returned", yes = PanelYes(FIRST), remark = bad)
        val at =
            sheet.at.copy(
                line =
                    sheet.rows
                        .first { "Someone just" in it.text }
                        .steps
                        .first(),
            )
        Files.writeString(
            folder.resolve(PanelReply.FILE),
            PanelReply.write(listOf(PanelReply(at, clock = bad, text = bad))),
        )
        assertEquals(CONTENT_ERROR, evening.panel("invite", "$folder", "--name", bad, "--language", "none").first)
        val all = evening.write()
        assertContains(
            all,
            "&lt;/textarea&gt;&lt;/script&gt;&lt;script&gt;alert(1)&lt;/script&gt;&lt;img src=x onerror=&#39;",
        )
        assertContains(all, "&amp;lt; \u202e</bdi></blockquote>")
        assertEquals(FIRST, Regex("<script").findAll(all).count())
        val tags = all.replace(Regex("\"[^\"]*\""), "")
        assertFalse(Regex("<img|<[^>]* on[a-z]+=|https?:|url\\(|@import|<link").containsMatchIn(tags))
        assertContains(all, "default-src 'none'")
    }

    /** The page goes to the writer. Whose road it is stays with the one who invited them. */
    @Test
    fun noNameAndNoMarkStandsOnThePage() {
        evening.nine()
        val road = PanelYes(FIRST, FIRST, FIRST)
        for (name in listOf("Quartz", "Basalt")) evening.roadOf(name)
        evening.player("3, stop, Someone just returned, DAY", yes = road, remark = "too dark")
        val all = evening.write()
        val guests = PanelFolder(folder).book().guests
        val files = PanelFolder(folder).handedIn()
        for (known in guests.flatMap { listOf(it.name, it.door.mark, it.door.code) } + files.map { it.mark.shown }) {
            assertFalse(known in all || known.replace("-", "") in all, known)
        }
        val roads = Regex("The road of ([^<]*)").findAll(all).map { it.groupValues.last() }.toList()
        assertEquals(listOf("player 1", "player 2", "somebody who is not in the book"), roads.sorted())
        assertContains(all, "Player 2: ")
    }

    /** A road tells his answers in the writer's own words, and the writer may have written `<` or `&`. */
    @Test
    fun aRoadTellsAnAnswerAsText() {
        for (name in listOf("e1.story", "e1.bind.toml")) {
            val file = title.resolve("seasons/s1/$name")
            Files.writeString(file, Files.readString(file).replace("Cart B", "Cart <b>B</b> & Co"))
        }
        val road = evening.roadOf("Quartz")
        assertFalse("<b>B" in road)
        assertContains(road, "chose “Cart &lt;b&gt;B&lt;/b&gt; &amp; Co”")
    }

    /** The sheet of an older build is a file in a folder, and whatever stands in it is not trusted either. */
    @Test
    fun aSheetThatWasChangedByHandIsShownAsText() {
        evening.nine()
        evening.write()
        val sheet = folder.resolve(evening.sheet.file)
        Files.writeString(sheet, Files.readString(sheet).replace("\t23:", "\t<b>23:"))
        val script = title.resolve("seasons/s1/e1.story")
        Files.writeString(script, Files.readString(script) + "\n23:59 Nell: Are you there?\n")
        val all = evening.write()
        assertContains(all, "&lt;b&gt;23:")
        assertFalse("<b>23:" in all)
    }

    private fun PanelEvening.roadOf(name: String): String {
        panel("invite", "$folder", "--name", name)
        val book = checkNotNull(PanelBook.read(Files.readString(folder.resolve(PanelFolder.BOOK))))
        val mark =
            checkNotNull(
                BuildMark.of(
                    book.guests
                        .last()
                        .door.mark,
                ),
            )
        player("3, option, Which number, 1", yes = PanelYes(FIRST, FIRST, FIRST), mark = mark)
        return write()
    }

    @Test
    fun whatTheWriterAnswersIsTheFileTheNextBuildTakes() {
        evening.nine()
        val boxes = Regex("data-reply=\"(.*?)\"").findAll(evening.write()).map { plain(it.groupValues.last()) }.toList()
        val lost = evening.record("0, lost, Someone just returned, WHO")
        val blank = boxes.flatMap(PanelReply::read).single { it.at.line <= lost.at.line && lost.at.line <= it.until }
        assertEquals("23:50", blank.clock)
        assertEquals(blank.at, blank.at.copy(line = lost.at.line), "one line, one operation")
        val said = blank.copy(text = "She says her name now.")
        Files.writeString(folder.resolve(PanelReply.FILE), PanelReply.write(listOf(said)))
        assertContains(evening.write(), ">She says her name now.</textarea>")
        Files.writeString(folder.resolve(PanelReply.FILE), "[")
        assertEquals(CONTENT_ERROR, evening.panel("page", "$folder", "$title").first)
    }

    private fun plain(text: String) = text.replace("&quot;", "\"").replace("&#39;", "'").replace("&amp;", "&")

    @Test
    fun anOlderBuildKeepsItsOwnLines() {
        evening.nine()
        evening.write()
        val script = title.resolve("seasons/s1/e1.story")
        val old = Files.readAllLines(script)
        val new = "23:49 Nell: Are you there?"
        Files.write(
            script,
            old.take(SIXTEEN) + new + old.drop(SIXTEEN).map { it.replace("the book we lost", "a book") },
        )
        assertEquals(
            sheet.at.copy(
                edition =
                    ScriptSheet
                        .all(title)
                        .first()
                        .at.edition,
            ),
            ScriptSheet.all(title).first().at,
        )
        val all = evening.write()
        assertContains(all, "As it was in an earlier build.")
        assertContains(all, "<q>23:50 Nell: Someone just returned the book we lost last year.</q>")
        assertFalse(new in all, "nobody has played the new script yet")
        filesOf(ScriptSheet.NAME).forEach { it.delete() }
        val lost = evening.write()
        assertContains(lost, "From an unknown build")
        assertContains(lost, "in episode 1, step 13")
        assertFalse("<q>" in lost, "a line that may be the wrong one")
    }

    @Test
    fun thePageSpeaksOfTheSameLinesAsThePhone() {
        val out = temporary.newFolder().toPath()
        assertEquals(
            SUCCESS,
            runCli(arrayOf("compile", "$title", "--out", "$out"), folder, PrintStream(ByteArrayOutputStream())),
        )
        val packs =
            Files
                .walk(out)
                .use { it.toList() }
                .filter { "$it".endsWith(".pack") && "e0" in "$it" }
                .sorted()
        val played =
            packs.map {
                checkNotNull(
                    PackCodec.V1.decode(Files.readAllBytes(it)).getOrNull(),
                ).lineAt(sheet.at.line)
            }
        assertEquals(played, ScriptSheet.all(title).map { it.at })
    }

    @Test
    fun thePageIsRefusedInsideARepository() {
        Files.createDirectory(folder.resolve(".git"))
        val (code, said) = evening.panel("page", "$folder", "$title")
        assertEquals(CONTENT_ERROR to true, code to ("git work tree" in said), said)
        assertFalse(Files.exists(folder.resolve(PanelFolder.PAGE)))
    }

    private fun filesOf(name: String) =
        folder
            .toFile()
            .listFiles()
            .orEmpty()
            .filter { name in it.name }

    private fun until(done: () -> Boolean) {
        val end = System.nanoTime() + MINUTE * NANOS.toLong()
        while (!done()) {
            check(System.nanoTime() < end) { "It took more than a minute" }
            Thread.sleep(PAUSE_MS)
        }
    }

    private companion object {
        const val NONE = 0
        const val FIRST = 1
        const val THREE = 3
        const val FOUR = 4
        const val SIXTEEN = 16
        const val THIRTY = 30
        const val MINUTE = 60
        const val NANOS = 1e9
        const val PAUSE_MS = 20L
    }
}
