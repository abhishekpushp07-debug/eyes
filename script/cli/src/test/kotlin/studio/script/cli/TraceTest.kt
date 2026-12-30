package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.panel.PanelBook
import studio.panel.PanelFile
import studio.panel.PanelGuest
import studio.panel.ScreenMark
import studio.script.model.seal.BuildMark
import studio.script.model.seal.SealStatement
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.imageio.ImageIO
import javax.imageio.ImageTypeSpecifier
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TraceTest {
    @get:Rule val temporary = TemporaryFolder()
    private val folder: Path by lazy { temporary.newFolder().toPath() }
    private val leaks: Path by lazy { temporary.newFolder().toPath() }
    private val file: Path get() = folder.resolve(PanelFolder.BOOK)
    private val book: PanelBook get() = checkNotNull(PanelBook.read(Files.readString(file)))
    private val store by lazy { ThrowawayStore() }

    private fun studioc(vararg words: String): Pair<Int?, String> {
        val bytes = ByteArrayOutputStream()
        val code = panelCommand(arrayOf(*words), leaks, PrintStream(bytes, true, Charsets.UTF_8), store::environment)
        return code to bytes.toString(Charsets.UTF_8)
    }

    private fun trace(leak: Any) = studioc("trace", "$leak", "--book", "$file")

    private fun invite(vararg names: String): List<PanelGuest> {
        for (name in names) assertEquals(SUCCESS, studioc("panel", "invite", "$folder", "--name", name).first)
        return book.guests
    }

    private fun build(doors: Path = file): Path {
        val out = temporary.newFolder().toPath()
        val title = "${PracticeTitle.compiled()}"
        val rest = arrayOf("--out", "$out", "--draft", "a test")
        val (code, said) = studioc("seal", title, "--through", "s1/e01", "--doors", "$doors", *rest)
        assertEquals(SUCCESS, code, said)
        return out
    }

    /** [sure] is what he may build on when he speaks to somebody: every road has its own weak spot, and says it. */
    private fun assertNames(
        guest: PanelGuest,
        leak: Any,
        sure: String,
    ) {
        val (code, said) = trace(leak)
        assertEquals(SUCCESS, code, said)
        val first = said.lines().first()
        assertTrue(
            listOf(guest.door.mark, "door ${guest.door.number}", "${guest.door.day}", guest.name).all {
                it in
                    first
            },
            said,
        )
        assertTrue(sure in said.lines()[SURE], said)
        assertTrue("whose invitation this is, not whose hand" in said, said)
        assertFalse(guest.door.code in said, "the code itself is not said again")
    }

    private fun assertNobody(
        why: String,
        leak: Any,
    ) {
        val (code, said) = trace(leak)
        assertEquals(CONTENT_ERROR, code, said)
        assertTrue(said.startsWith("This names nobody.") && why in said, said)
        assertFalse(book.guests.any { it.name in said || it.door.mark in said }, said)
    }

    @Test
    fun aBuildForOneDoorIsTracedAsFolderAndAsApk() {
        val (_, basalt) = invite("Quartz", "Basalt")
        val doors = Files.writeString(folder.resolve("one.txt"), with(basalt.door) { "$number $mark $code" })
        val out = build(doors)
        assertNames(basalt, out, NOT_VERIFIED)
        assertNames(basalt, apk(out), NOT_VERIFIED)
        build(doors)
        assertNames(basalt, temporary.root, NOT_VERIFIED)
    }

    @Test
    fun aBuildWithThirtyDoorsNamesNobodyAndSaysWhy() {
        invite(*Array(PanelBook.CAP) { "Guest $it" })
        val out = build()
        for (leak in listOf(out, apk(out))) assertNobody("has 30 doors and is the same for all of them", leak)
        assertNobody("not sealed for anybody", Files.createDirectory(leaks.resolve("empty")))
        assertNobody("not sealed for anybody", apk(leaks.resolve("empty")))
    }

    /** Five pictures come as one archive as often as alone. "Not sealed for anybody" would send the owner home. */
    @Test
    fun aHeapOfPicturesIsNoBuildAndSaysWhatToDo() {
        invite("Quartz")
        val heap = Files.createDirectory(leaks.resolve("heap"))
        Files.copy(
            picture(
                book.guests
                    .single()
                    .door.mark
                    .let(BuildMark::of),
            ),
            heap.resolve("1.png"),
        )
        for (leak in listOf(heap, apk(heap))) assertNobody("trace each one alone", leak)
        Files.writeString(heap.resolve(SealStatement.FILE), "{")
        for (leak in listOf(heap, apk(heap))) assertNobody("seal of this build is damaged", leak)
    }

    @Test
    fun aPictureIsTracedByItsMark() {
        val (quartz, basalt) = invite("Quartz", "Basalt")
        assertNames(basalt, picture(BuildMark.of(basalt.door.mark)), COUNTED)
        assertNames(quartz, picture(BuildMark.of(quartz.door.mark)), COUNTED)
        assertNobody("No mark of this book", picture(BuildMark.of("0000-0000")))
        assertNobody("a picture of a black page names nobody", picture(null))
        val damaged = picture(null).let { Files.write(it, Files.readAllBytes(it).copyOf(HEAD)) }
        assertNobody("damaged", damaged)
    }

    @Test
    fun aPanelFileAndACodeAreTraced() {
        val (quartz, basalt) = invite("Quartz", "Basalt")
        val mark = checkNotNull(BuildMark.of(basalt.door.mark))
        val message = "look, code ${basalt.door.code} works"
        assertNames(basalt, Files.writeString(leaks.resolve("in.txt"), PanelFile(mark).text()), IN_CLEAR)
        assertNames(basalt, Files.writeString(leaks.resolve("chat.txt"), message), WHOLE)
        for (typed in listOf(message, basalt.door.code, basalt.door.code.lowercase())) {
            assertNames(basalt, typed, WHOLE)
        }
        assertNames(basalt, basalt.door.mark, IN_CLEAR)
        assertNobody("Of several codes trace each alone", "${quartz.door.code} or ${basalt.door.code}")
    }

    @Test
    fun whoeverIsNotInTheBookIsNotNamed() {
        val (quartz, basalt) = invite("Quartz", "Basalt")
        assertEquals(SUCCESS, studioc("panel", "leave", "$folder", "Quartz").first)
        assertNobody("is not in the book", quartz.door.mark)
        assertNobody("is not in the book", quartz.door.code)
        val mark = checkNotNull(BuildMark.of(quartz.door.mark))
        assertNobody("is not in the book", Files.writeString(leaks.resolve("in.txt"), PanelFile(mark).text()))
        // Neither a name nor the number of a door is a trace.
        for (typed in listOf(basalt.name, "${basalt.door.number}", "gone.png")) assertNobody("no such file", typed)
    }

    @Test
    fun withoutABookNothingIsSaid() {
        assertEquals(USAGE, studioc("trace", "x").first)
        for ((name, why) in listOf(
            "other.json" to "is called ${PanelFolder.BOOK}",
            PanelFolder.BOOK to "left as it is",
        )) {
            val (code, said) = studioc("trace", "x", "--book", "${Files.writeString(folder.resolve(name), "[]")}")
            assertEquals(CONTENT_ERROR to true, code to (why in said), said)
        }
    }

    private fun apk(build: Path): Path {
        val apk = leaks.resolve("leak.apk")
        ZipOutputStream(Files.newOutputStream(apk)).use { zip ->
            zip.putNextEntry(ZipEntry("classes.dex"))
            for (path in Files.walk(build).use { it.toList() }.filter(Files::isRegularFile)) {
                zip.putNextEntry(ZipEntry("assets/titles/" + build.relativize(path).joinToString("/")))
                zip.write(Files.readAllBytes(path))
            }
        }
        return apk
    }

    /** A screen of one colour with the tile of a mark over it, not smoothed, as a PNG. */
    private fun picture(mark: BuildMark?): Path {
        val tile = mark?.let(ScreenMark::tile)
        val image = ImageTypeSpecifier.createFromBufferedImageType(PLAIN).createBufferedImage(WIDE, TALL)
        repeat(TALL) { y ->
            repeat(WIDE) { x ->
                val light = tile?.get(y / CELL % ScreenMark.SIDE * ScreenMark.SIDE + x / CELL)?.and(FULL) == FULL
                image.setRGB(x, y, if (light) LIGHT else DARK)
            }
        }
        return leaks.resolve("leak.png").also { assertTrue(ImageIO.write(image, "png", it.toFile())) }
    }

    /** The panel commands ask for the folder and these for the book in it, and nobody remembers which. */
    @Test
    fun theFolderOfTheBookIsAsGoodAsTheBook() {
        val (_, second) = invite("Quartz", "Basalt")
        assertEquals(trace(second.door.code), studioc("trace", second.door.code, "--book", "$folder"))
        assertTrue(second.name in trace(second.door.code).second)
        val out = build(doors = folder)
        assertTrue("This build has 2 doors" in studioc("trace", "$out", "--book", "$folder").second)
        val empty = "${temporary.newFolder()}"
        assertEquals(CONTENT_ERROR, studioc("trace", second.door.code, "--book", empty).first)
    }

    private companion object {
        const val SURE = 1
        const val NOT_VERIFIED = "Its signature was not looked at."
        const val COUNTED = " signs in the picture agree, "
        const val IN_CLEAR = "whoever knew it could have written it."
        const val WHOLE = "The code is whole."
        const val CELL = 24
        const val WIDE = CELL * ScreenMark.SIDE
        const val TALL = 2 * WIDE
        const val FULL = 0xff
        const val HEAD = 60
        const val PLAIN = 1

        // Three steps down everywhere, and where the cell is light one of red and green and three of blue back.
        const val DARK = 0xf0f0f0
        const val LIGHT = 0xf1f1f3
    }
}
