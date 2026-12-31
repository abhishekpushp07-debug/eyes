package studio.script.cli

import studio.panel.PanelBook
import studio.panel.PanelFile
import studio.panel.ScreenMark
import studio.panel.ScreenPicture
import studio.script.model.seal.BuildMark
import studio.script.model.seal.Invitation
import studio.script.model.seal.SealStatement
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import java.util.zip.ZipException
import java.util.zip.ZipFile
import javax.imageio.ImageIO
import kotlin.io.path.name

/** What a leak says by itself, before anybody looks into the book. */
private sealed interface Trail {
    /** A mark or a code, and what makes sure that it is the right one. */
    class Sign(
        val sign: String,
        val sure: String,
    ) : Trail

    class Cold(
        val why: String,
    ) : Trail
}

/** `studioc trace <apk|folder|picture|panel file|code> --book <file>` */
internal fun traceCommand(call: PanelCall): Int {
    val file = call.options(BOOK)[BOOK]
    val leak = call.operands.singleOrNull()
    if (file == null || leak == null) {
        call.output.appendLine("Usage: studioc trace <apk|folder|picture|panel file|code> $BOOK <the panel book>")
        return USAGE
    }
    val book = book(call.privateBook(file))
    val trail = trail(call.file(leak), leak, book.guests.mapNotNull { BuildMark.of(it.door.mark) })
    if (trail is Trail.Cold) refuse("This names nobody. ${trail.why}")
    trail as Trail.Sign
    val guest =
        book.guests.find { it.door.mark == trail.sign || it.door.code == trail.sign }
            ?: refuse("This names nobody. ${trail.sign} is not in the book: somebody who left, or another season")
    call.output.appendLine("${guest.door.mark}\tdoor ${guest.door.number}\tinvited ${guest.door.day}\t${guest.name}")
    call.output.appendLine(trail.sure)
    call.output.appendLine(NOT_WHOSE_HAND)
    return SUCCESS
}

private fun book(file: Path): PanelBook {
    if (file.name != PanelFolder.BOOK) refuse("The panel book is called ${PanelFolder.BOOK}")
    return PanelFolder(file.parent).book()
}

private fun trail(
    path: Path,
    typed: String,
    known: List<BuildMark>,
): Trail =
    when {
        Files.isDirectory(path) -> build(statementsBelow(path))
        !Files.isRegularFile(path) -> written(typed)
        else -> archived(path)?.let(::build) ?: picture(path, known) ?: written(start(path))
    }

/** A panel file of years is far shorter. Whatever is longer is something else. */
private fun start(path: Path): String = Files.newInputStream(path).use { it.readNBytes(LONGEST_TEXT) }.decodeToString()

private fun statementsBelow(folder: Path): List<ByteArray> =
    Files.walk(folder).use { all ->
        all.filter { it.endsWith(SealStatement.FILE) && Files.isRegularFile(it) }.toList().map(Files::readAllBytes)
    }

/** Null for a file that is no archive. */
private fun archived(path: Path): List<ByteArray>? =
    try {
        ZipFile(path.toFile()).use { zip ->
            val seals = zip.entries().asSequence().filter { it.name.substringAfterLast('/') == SealStatement.FILE }
            seals.map { zip.getInputStream(it).use { seal -> seal.readNBytes(LONGEST_SEAL) } }.toList()
        }
    } catch (_: ZipException) {
        null
    }

/** Everybody holds the same build. Only one that was made for a single door says whose it is. */
private fun build(statements: List<ByteArray>): Trail {
    val read = statements.map(SealStatement::read)
    val doors = read.filterNotNull().flatMap { it.doors }.distinctBy { it.mark }
    val only = doors.singleOrNull()?.let { BuildMark.of(it.mark) }
    return when {
        null in read -> Trail.Cold("The seal of this build is damaged")
        only != null -> Trail.Sign(only.shown, ONE_DOOR)
        read.isEmpty() -> Trail.Cold(NO_SEAL)
        doors.isEmpty() -> Trail.Cold("There is no door in this build, so it was not sealed for anybody")
        else -> Trail.Cold("This build has ${doors.size} doors and is the same for all of them. $ASK_FOR_MORE")
    }
}

/** Null for a file that is no picture. */
private fun picture(
    path: Path,
    known: List<BuildMark>,
): Trail? {
    val image =
        try {
            ImageIO.read(path.toFile()) ?: return null
        } catch (_: IOException) {
            return Trail.Cold(DAMAGED)
        } catch (_: IllegalArgumentException) {
            return Trail.Cold(DAMAGED)
        }
    val points = image.getRGB(START, START, image.width, image.height, null, START, image.width)
    val seen =
        ScreenMark.find(ScreenPicture(image.width, image.height, points), known)
            ?: return Trail.Cold(NO_MARK)
    val sure = "%.1f".format(Locale.ROOT, seen.sure)
    return Trail.Sign(
        seen.mark.shown,
        "${seen.agree} of ${seen.of} signs in the picture agree, $sure deviations above chance. Under 8 nobody is named.",
    )
}

/** A panel file, a mark, or a code with whatever was written around it. */
private fun written(text: String): Trail {
    PanelFile.read(text)?.let { return Trail.Sign(it.mark.shown, IN_CLEAR) }
    (Invitation.of(text) ?: Invitation.find(text))?.let { return Trail.Sign(it.shown, WHOLE_CODE) }
    BuildMark.of(text)?.let { return Trail.Sign(it.shown, IN_CLEAR) }
    return Trail.Cold(NO_SIGN)
}

internal const val NOT_WHOSE_HAND = "It says whose invitation this is, not whose hand it was in."
private const val ONE_DOOR =
    "The build has this one door only, so it was made for one person. Its signature was not looked at."
private const val NO_MARK =
    "No mark of this book can be read in the picture. That does not clear anybody: a picture of a black page names nobody"
private const val NO_SIGN =
    "There is no build, picture, panel file, mark or single code in it, and no such file. Of several codes trace each alone"
private const val NO_SEAL =
    "No seal lies in it, so it is no build of a round, or one that was not sealed for anybody. If pictures or panel files lie in it, trace each one alone"
private const val DAMAGED = "The picture is damaged"
private const val IN_CLEAR = "The mark stands there in clear, so whoever knew it could have written it."
private const val WHOLE_CODE = "The code is whole. Nobody comes upon one by chance."
private const val ASK_FOR_MORE = "Look for what came with it: a code, a picture of the screen or a panel file"
private const val BOOK = "--book"
private const val LONGEST_SEAL = 1 shl 20
private const val LONGEST_TEXT = 1 shl 24
private const val START = 0
