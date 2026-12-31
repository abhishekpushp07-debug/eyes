package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.panel.PanelBook
import studio.panel.PanelDay
import studio.panel.PanelFile
import studio.panel.PanelLanguage
import studio.panel.PanelLine
import studio.panel.PanelRecord
import studio.panel.PanelWords
import studio.panel.PanelYes
import studio.script.cli.round.tag
import studio.script.model.seal.BuildMark
import studio.script.model.seal.Invitation
import studio.script.model.words.P60LetterWords
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PanelBookTest {
    @get:Rule val temporary = TemporaryFolder()
    private val folder: Path by lazy { temporary.newFolder().toPath() }
    private val file: Path get() = folder.resolve(PanelFolder.BOOK)
    private val book: PanelBook get() = checkNotNull(PanelBook.read(Files.readString(file)))

    private fun panel(vararg words: String): Pair<Int, String> {
        val bytes = ByteArrayOutputStream()
        val code = runCli(arrayOf("panel", *words), folder, PrintStream(bytes, true, Charsets.UTF_8))
        return code to bytes.toString(Charsets.UTF_8)
    }

    private fun invite(
        name: String,
        vararg more: String,
    ) = panel("invite", "$folder", "--name", name, *more)

    @Test
    fun thirtyComeInAndTheThirtyFirstDoesNot() {
        for (number in FIRST..PanelBook.CAP) assertEquals(SUCCESS, invite("Guest $number").first)
        val before = Files.readString(file)
        val (code, said) = invite("One more")
        assertEquals(CONTENT_ERROR, code)
        assertTrue("30 of 30" in said, said)
        assertEquals(before, Files.readString(file))
        assertEquals((FIRST..PanelBook.CAP).toList(), book.guests.map { it.door.number })
        assertEquals(PanelBook.CAP, book.guests.distinctBy { it.door.code.drop("07".length) }.size)
        assertEquals(SUCCESS, panel("leave", "$folder", "Guest 30").first)
        assertEquals(SUCCESS, invite("One more").first)
        assertEquals(
            PanelBook.CAP.inc(),
            book.guests
                .last()
                .door.number,
            "a door is not given twice",
        )
    }

    @Test
    fun afterTheLastDoorOfTheSeasonNobodyComesIn() {
        invite("Quartz")
        val used = Files.readString(file).replace("\"lastDoor\": 1", "\"lastDoor\": ${Invitation.DOORS}")
        Files.writeString(file, used)
        val (code, said) = invite("Basalt")
        assertEquals(CONTENT_ERROR to true, code to ("none is given twice" in said), said)
        assertEquals(used, Files.readString(file))
    }

    @Test
    fun afterLeaveNoByteOfThatPersonIsInTheFolder() {
        invite("Quartz", "--phone", "Violet Nine")
        invite("Basalt")
        val (gone, stays) = book.guests
        val below = Files.createDirectory(folder.resolve("from a messenger"))
        Files.writeString(below.resolve("1.txt"), handedIn(gone.door.mark, "pebble"))
        Files.writeString(folder.resolve("copy (2)"), handedIn(gone.door.mark, "pebble").lowercase())
        Files.writeString(folder.resolve("note.txt"), "his code was ${gone.door.code.replace("-", "")}")
        Files.writeString(folder.resolve(PanelFolder.PAGE), "pebble")
        val other = Files.writeString(below.resolve("2.txt"), handedIn(stays.door.mark, "gravel"))
        val picture = Files.createFile(folder.resolve("screen of quartz.png"))
        val (code, said) = panel("leave", "$folder", gone.door.mark)
        assertEquals(SUCCESS, code, said)
        assertTrue("3 files" in said && "$picture" in said, said)
        Files.delete(picture)
        val left = Files.walk(folder).use { it.toList() }.filter(Files::isRegularFile)
        assertEquals(setOf(file, other), left.toSet())
        val all = left.joinToString { "$it " + Files.readString(it) }
        for (trace in listOf(
            gone.name,
            gone.phone,
            gone.door.mark,
            gone.door.mark.replace("-", ""),
            gone.door.code,
            "pebble",
        )) {
            assertFalse(all.contains(trace, ignoreCase = true), trace)
        }
        assertEquals(listOf(stays), book.guests)
        assertEquals(FIRST, book.left)
    }

    @Test
    fun aBrokenBookIsRefusedAndNotOverwritten() {
        invite("Quartz")
        invite("Basalt")
        val whole = Files.readString(file)
        val (first, second) = book.guests
        val broken =
            listOf(
                "",
                whole.dropLast("}".length),
                whole.replace("\"left\"", "\"later\""),
                whole.replace(first.door.mark, second.door.mark),
                whole.replace(first.door.code, second.door.code),
                whole.replace(first.door.mark, "?"),
                whole.replace("\"lastDoor\": 2", "\"lastDoor\": 1"),
            )
        for (text in broken) {
            Files.writeString(file, text)
            for (step in listOf(arrayOf("list"), arrayOf("leave", "Quartz"), arrayOf("trace", "Quartz"))) {
                val (code, said) = panel(step.first(), "$folder", *step.drop(FIRST).toTypedArray())
                assertEquals(CONTENT_ERROR to true, code to ("left as it is" in said), said)
            }
            assertEquals(CONTENT_ERROR, invite("Slate").first)
            assertEquals(text, Files.readString(file))
        }
        assertEquals(listOf(file), Files.list(folder).use { it.toList() })
    }

    @Test
    fun theBookIsRefusedInsideAGitWorkTree() {
        Files.createFile(folder.resolve(".git"))
        val inside = Files.createDirectory(folder.resolve("private"))
        val (code, said) = panel("invite", "$inside", "--name", "Quartz")
        assertEquals(CONTENT_ERROR, code)
        assertTrue("git work tree" in said, said)
        assertEquals(emptyList(), Files.list(inside).use { it.toList() })
    }

    @Test
    fun theWholeMessageOpensTheDoorInThreeLanguages() {
        for ((at, language) in PanelLanguage.entries.withIndex()) {
            val (code, said) = invite("Guest $at", "--language", language.name.lowercase())
            assertEquals(SUCCESS, code, said)
            val message = said.substringBefore("\n---")
            assertEquals(
                book.guests
                    .last()
                    .door.code,
                assertNotNull(Invitation.find(message)).shown,
            )
            assertFalse(
                "Guest" in message || book.guests
                    .last()
                    .door.mark in message,
                message,
            )
            val ring = P60LetterWords.LOST.text(language.tag).substringBefore('{')
            assertTrue(ring in message && '{' !in message, message)
        }
        assertEquals(CONTENT_ERROR, invite("Other", "--language", "latin").first)
        assertEquals(CONTENT_ERROR, invite("guest 0").first)
        assertEquals(USAGE, panel("invite").first)
    }

    @Test
    fun theBookKnowsWhoseMarkItIsAndWhatHeSaidYesTo() {
        invite("Quartz")
        invite("Basalt")
        val (first, second) = book.guests
        Files.writeString(folder.resolve("in.txt"), handedIn(second.door.mark, "gravel"))
        val (_, table) = panel("list", "$folder")
        assertTrue(table.lines().single { "Quartz" in it }.endsWith("yes to nothing yet"), table)
        assertTrue(
            table
                .lines()
                .single {
                    "Basalt" in it
                }.endsWith("yes to counts and road, file of ${PanelDay(FIRST)}"),
            table,
        )
        assertFalse(first.door.code in table)
        assertEquals(YES, book.guests.last().yes)
        for (road in listOf(
            "2",
            second.door.mark,
            second.door.mark.lowercase(),
            second.door.code,
            "look, code ${second.door.code} works",
        )) {
            val (code, said) = panel("trace", "$folder", road)
            assertEquals(SUCCESS to true, code to ("Basalt" in said && "Quartz" !in said), said)
        }
        assertEquals(CONTENT_ERROR, panel("trace", "$folder", "0000-0000").first)
    }

    /** The older file still says yes and knows more. It lies there first or last, as the copying went. */
    @Test
    fun whoeverTookHisYesBackStandsInTheListAsOneWhoSaidNo() {
        invite("Quartz")
        val mark =
            checkNotNull(
                BuildMark.of(
                    book.guests
                        .single()
                        .door.mark,
                ),
            )
        val yes = handedIn(mark.shown, "gravel")
        val no = PanelFile(mark, PanelYes(FIRST, road = FIRST, day = PanelDay(FIRST.inc()))).text(PanelDay(FIRST.inc()))
        for (files in listOf(listOf(yes, no), listOf(no, yes), listOf(yes))) {
            Files.list(folder).use { all -> all.filter { it != file }.forEach(Files::delete) }
            files.forEachIndexed { at, text ->
                val one = Files.writeString(folder.resolve("in $at.txt"), text)
                Files.setLastModifiedTime(one, FileTime.fromMillis(HOUR_MS * at.inc()))
            }
            val (_, table) = panel("list", "$folder")
            assertTrue(table.lines().single { "Quartz" in it }.endsWith("yes to nothing yet"), table)
        }
    }

    /** "0 left" sounds like no room for one more. */
    @Test
    fun theListSaysHowManyMoreMayComeAndHowManyHaveGone() {
        invite("Quartz")
        invite("Basalt")
        assertEquals("In: 2 of 30, room for 28 more. Gone: 0", panel("list", "$folder").second.lines().first())
        assertEquals(SUCCESS, panel("leave", "$folder", "Quartz").first)
        assertEquals("In: 1 of 30, room for 29 more. Gone: 1", panel("list", "$folder").second.lines().first())
    }

    @Test
    fun whoeverLeftHasNoDoorInTheNextBuild() {
        invite("Quartz")
        invite("Basalt")
        val gone = book.guests.first()
        panel("leave", "$folder", "Quartz")
        val store = ThrowawayStore()
        val out = temporary.newFolder().toPath()
        val words =
            arrayOf("seal", "${PracticeTitle.compiled()}", "--through", "s1/e01", "--doors", "$file") +
                arrayOf("--out", "$out", "--draft", "a test")
        val printed = ByteArrayOutputStream()
        val code = panelCommand(words, folder, PrintStream(printed, true), store::environment)
        assertEquals(SUCCESS, code, "$printed")
        assertTrue("Sealed for 1 doors" in "$printed", "$printed")
        val built = Files.walk(out).use { it.toList() }.filter(Files::isRegularFile)
        val marks = built.map { Files.readAllBytes(it).decodeToString() }
        assertFalse(marks.any { gone.door.mark in it || gone.door.mark.replace("-", "") in it })
        assertTrue(
            marks.any {
                book.guests
                    .single()
                    .door.mark
                    .replace("-", "") in it
            },
        )
    }

    private fun handedIn(
        mark: String,
        words: String,
    ): String {
        val at = PanelLine(FIRST, FIRST, FIRST, FIRST)
        val day = PanelDay(FIRST)
        val records = listOf(PanelRecord.Left(at, day))
        return PanelFile(
            checkNotNull(BuildMark.of(mark)),
            YES,
            records,
            listOf(PanelWords(at, day, words, true)),
        ).text(day)
    }

    private companion object {
        const val FIRST = 1
        const val HOUR_MS = 3_600_000L
        val YES = PanelYes(FIRST, FIRST, FIRST)
    }
}
