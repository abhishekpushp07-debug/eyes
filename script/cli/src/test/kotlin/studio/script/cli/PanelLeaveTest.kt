package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.EndingId
import studio.panel.PanelEpisode
import studio.panel.PanelFile
import studio.panel.PanelGuest
import studio.panel.SaidOfEnding
import studio.script.model.seal.BuildMark
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.WRITE
import java.nio.file.attribute.PosixFilePermissions
import kotlin.io.path.createDirectories
import kotlin.io.path.createSymbolicLinkPointingTo
import kotlin.io.path.exists
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val REMARK = "Zo\u00eb & \"Tom\" can't be <right>,\nसच में मीनू वहाँ नहीं थी"
private const val LEFT = "3, left, Someone just returned"
private const val ALL_GONE = "Nothing else in this folder holds"

/** "All I have of yours is then deleted too" was promised to him. What the command cannot keep of it, it says. */
class PanelLeaveTest {
    @get:Rule val temporary = TemporaryFolder()
    private val evening by lazy { PanelEvening(temporary.newFolder().toPath(), temporary.newFolder().toPath()) }
    private val folder: Path get() = evening.folder.toRealPath()

    private fun guest(
        name: String,
        remark: String,
    ): PanelGuest {
        assertEquals(SUCCESS, evening.panel("invite", "$folder", "--name", name).first)
        val his = PanelFolder(folder).book().guests.last()
        evening.player(LEFT, mark = checkNotNull(BuildMark.of(his.door.mark)), remark = remark)
        return his
    }

    private fun leave(): String {
        val (code, said) = evening.panel("leave", "$folder", "Quartz")
        assertEquals(SUCCESS, code, said)
        assertEquals(listOf("Basalt"), PanelFolder(folder).book().guests.map { it.name })
        return said
    }

    private fun two() {
        guest("Quartz", REMARK)
        guest("Basalt", "gravel")
    }

    private fun write(
        name: String,
        text: String,
    ): Path = folder.resolve(name).also { it.parent.createDirectories() }.apply { writeText(text) }

    @Test
    fun everyPageGoesWhateverItIsCalled() {
        two()
        val page = evening.write()
        assertContains(page, "Zo\u00eb &amp; &quot;Tom&quot; can&#39;t be &lt;right&gt;,\nसच में")
        // As the browser of a computer saves it.
        val saved =
            page
                .replace("<!doctype html><html lang=en>", "<!DOCTYPE html>\n<!-- saved from -->\n<html lang=\"en\">")
                .replace("<meta charset=utf-8>", "<meta charset=\"utf-8\">")
        // Of a day before he wrote anything. Beside a new one it tells what the numbers have fallen by.
        val older =
            "<!doctype html><html lang=en><head><meta charset=utf-8><title>Where the story lost them</title>" +
                "<meta http-equiv=Content-Security-Policy content=\"default-src 'none'\"></head><body>6 of 7</body></html>"
        val copies =
            listOf(
                write("panel-page (1).html", page),
                write("old/last week/evening", page),
                write(".panel-123.tmp", page),
                write("saved.html", saved),
                write("older.html", older),
            )
        val own =
            write("my page.html", "<!doctype html><html><head><title>Plan</title></head><body>gravel</body></html>")
        val said = leave()
        assertEquals(emptyList(), copies.filter { it.exists() })
        assertFalse(folder.resolve(PanelFolder.PAGE).exists())
        assertTrue(own.exists())
        assertContains(said, "Gone: the row, 1 file and 6 pages.")
        assertContains(said, ALL_GONE)
    }

    /** Whatever he wrote is found again in what the owner made of it, and the owner's own file is never deleted. */
    @Test
    fun whatTheOwnerWroteHimselfStaysAndIsNamed() {
        two()
        val his = PanelFolder(folder).handedIn().first()
        val short = his.words.single().copy(text = "too dark \uD83D\uDE2D")
        folder.resolve("the day after.txt").writeText(his.copy(words = listOf(short)).text())
        val page = evening.write()
        val notes =
            mapOf(
                "notes.txt" to "Basalt likes it.\n> ZOE\u0308 & “Tom”\n> can’t be right, सच में\n> मीनू वहाँ नहीं थी\n",
                "half.md" to "He says: सच में मीनू वहाँ नहीं थी, and I think so too",
                "table.json" to "[\"Zo\u00eb & \\\"Tom\\\" can't be <right>,\\nसच\"]",
                "ascii.json" to "[\"\\u0938\\u091a \\u092e\\u0947\\u0902 \\u092e\\u0940\\u0928\\u0942 " +
                    "\\u0935\\u0939\\u093e\\u0901 \\u0928\\u0939\\u0940\\u0902\"]",
                "letter.html" to "<p>Zo&#235; &amp; &quot;Tom&quot; can&#x27;t be<br>&lt;right&gt;, he says</p>",
                "short.txt" to "- Too dark! \uD83D\uDE2D",
                "one file.mhtml" to "Subject: Where the story lost them\n\n=E0=A4=B8=E0=A4=9A",
                "part of it.html" to page.substringAfter("<body>"),
            ).map { (name, text) -> write("notes/$name", text) to text }
        val said = leave()
        for ((file, text) in notes) {
            assertContains(said, "$file\n")
            assertEquals(text, file.readText(), "it is his to delete")
        }
        assertFalse(ALL_GONE in said, said)
    }

    /** The owner looks in vain when he is sent to a file for the words of somebody else, and next time he does not look. */
    @Test
    fun nobodyIsSentToAFileThatOnlySoundsLikeHim() {
        val line =
            evening.sheet.rows
                .first { "Someone just returned" in it.text }
                .text
        guest("Quartz", line)
        guest("Basalt", line)
        evening.write()
        val notes = write("notes/1.txt", "Someone just rang. Returned the key. Zo\u00eb.")
        write(".DS_Store", "\u0000\u0001")
        folder.resolve("here").createSymbolicLinkPointingTo(notes.parent)
        val said = leave()
        assertContains(said, ALL_GONE)
        assertFalse("$folder/" in said, said)
    }

    @Test
    fun whatCannotBeSearchedIsNamed() {
        two()
        val picture = write("Screenshot 1.png", "PNG\u0000\u0001")
        val wide = folder.resolve("from Windows.txt").apply { writeBytes(REMARK.toByteArray(Charsets.UTF_16)) }
        val old = folder.resolve("old.txt").apply { writeBytes("in a caf\u00e9".toByteArray(Charsets.ISO_8859_1)) }
        val large = write("everything.txt", REMARK)
        Files.newByteChannel(large, WRITE).use { it.position(LARGE).write(ByteBuffer.wrap("end".toByteArray())) }
        // Reading it fails for everybody, the administrator too.
        val dead = folder.resolve("dead").createSymbolicLinkPointingTo(Path.of("/proc/self/mem"))
        val shut = write("shut/note.txt", REMARK).parent
        Files.setPosixFilePermissions(shut, PosixFilePermissions.fromString("---------"))
        val said = leave()
        Files.setPosixFilePermissions(shut, PosixFilePermissions.fromString("rwx------"))
        for (file in listOf(picture, wide, old, large)) assertContains(said, "$file\n")
        assertContains(said, "/proc/self/mem\n")
        assertTrue(Files.isSymbolicLink(dead))
        // The administrator sees into it.
        assertTrue("$shut\n" in said || "$shut/note.txt\n" in said, said)
        assertFalse(ALL_GONE in said, said)
    }

    @Test
    fun aLinkGoesAndWhatLiesBehindItIsNamedAndNotTouched() {
        two()
        val far = temporary.newFolder().toPath().toRealPath()
        val his = folder.resolve("from player 0.txt").readText()
        val file = far.resolve("sent by him.txt").apply { writeText(his) }
        val inside = far.resolve("chat/1.txt").also { it.parent.createDirectories() }.apply { writeText(REMARK) }
        val link = folder.resolve("in.txt").createSymbolicLinkPointingTo(file)
        folder.resolve("chat").createSymbolicLinkPointingTo(inside.parent)
        folder.resolve("unplugged").createSymbolicLinkPointingTo(far.resolve("disk"))
        val said = leave()
        for (place in listOf(file, inside.parent, far.resolve("disk"))) assertContains(said, "$place\n")
        assertFalse(Files.isSymbolicLink(link), "the next page would read him again")
        assertEquals(listOf(his, REMARK), listOf(file, inside).map { it.readText() })
        assertFalse(ALL_GONE in said, said)
    }

    /** Nothing in there says whose words they are, so all of it goes. The next count files it again, without him. */
    @Test
    fun whatHeSaidOfTheEndingGoesWithThePage() {
        two()
        val files = PanelFolder(folder).handedIn()
        val last =
            files
                .first()
                .words
                .single()
                .at
        val home = EndingId("home")
        SaidOfEnding
            .of(files, files.associate { it.mark to home }, PanelEpisode(last.season, last.episode))
            .file(folder.toFile(), PanelFolder(folder).book())
        val filed = folder.resolve("said-of-endings/home.jsonl")
        assertContains(filed.readText(), "सच में मीनू वहाँ नहीं थी")
        val said = leave()
        assertFalse(filed.parent.exists())
        assertContains(said, ALL_GONE)
        assertEquals(setOf(PanelFolder.BOOK, "from player 1.txt"), names())
        assertEquals(
            "gravel",
            PanelFile
                .read(folder.resolve("from player 1.txt").readText())
                ?.words
                ?.single()
                ?.text,
        )
    }

    private fun names() = Files.list(folder).use { all -> all.toList().map { it.name }.toSet() }

    private companion object {
        const val LARGE = 16_000_000L
    }
}
