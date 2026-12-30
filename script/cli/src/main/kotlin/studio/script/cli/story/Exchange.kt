package studio.script.cli.story

import java.io.File
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.READ
import java.nio.file.StandardOpenOption.WRITE
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.FileTime
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.copyToRecursively
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.deleteRecursively
import kotlin.io.path.exists
import kotlin.io.path.isDirectory
import kotlin.io.path.isSymbolicLink
import kotlin.io.path.moveTo
import kotlin.io.path.name
import kotlin.io.path.relativeTo
import kotlin.io.path.writeBytes

/** What an [Exchange] asks of the disk. A test looks on, or lets it fail. */
@OptIn(ExperimentalPathApi::class)
internal open class Disk {
    open fun write(
        file: Path,
        bytes: ByteArray,
    ): Unit = file.writeBytes(bytes)

    /** Returns when [path] would outlive a power cut. Of a folder that is the names in it, and Windows has no way to ask for them. */
    open fun force(path: Path) {
        val windows = File.separatorChar == '\\'
        if (windows && path.isDirectory()) return
        FileChannel.open(path, if (windows) WRITE else READ).use { it.force(true) }
    }

    open fun move(
        from: Path,
        to: Path,
    ) {
        from.moveTo(to, ATOMIC_MOVE)
    }

    open fun delete(path: Path): Unit = path.deleteRecursively()
}

/**
 * Changes a folder as a whole. The new one is made complete beside the old one and then takes its place, so whatever goes
 * wrong, a full disk or a power cut, the writer has the old state or the new one.
 */
@OptIn(ExperimentalPathApi::class)
internal class Exchange(
    private val place: Path,
    private val disk: Disk = Disk(),
) {
    /** Where the new state grows. */
    val folder: Path = place.resolveSibling(".${place.name}.new")
    private val old = place.resolveSibling(".${place.name}.old")
    private val lock = place.resolveSibling(".${place.name}.lock")
    private var copied: Map<String, Pair<Long, FileTime>> = emptyMap()

    /** Does [work] while no second one does: she may have typed it twice. A lock ends with its program, whatever happens. */
    fun <T> alone(work: () -> T): T =
        FileChannel.open(lock, CREATE, WRITE).use { channel ->
            channel.tryLock() ?: throw IOException("Another one is at work")
            try {
                work()
            } finally {
                lock.deleteIfExists()
            }
        }

    /** The folder to change: all that [place] holds. Ends first what an earlier one left behind. */
    fun open(): Path {
        settle()
        // The copy of a link leads to the same place, and then nothing could be taken back.
        if (place.isSymbolicLink()) throw IOException("A link is no folder of its own")
        copied = place.files()
        folder.createDirectories()
        if (place.exists()) place.copyToRecursively(folder, followLinks = false, overwrite = true)
        return folder
    }

    /** The old folder goes last, when no power cut can take the new one away any more. */
    fun take() {
        // A folder after what is in it.
        val all = Files.walk(folder).use { it.toList() }.asReversed()
        all.filterNot { it.isSymbolicLink() }.forEach(disk::force)
        try {
            if (place.exists()) put(place, old)
            // Whatever was saved into it since [open] is not in the new one.
            if (old.files() != copied) throw IOException("Somebody has changed it in the meantime")
            put(folder, place)
        } catch (fault: IOException) {
            if (place.exists() && !folder.exists()) disk.move(place, folder)
            if (old.exists()) disk.move(old, place)
            throw fault
        }
        try {
            disk.delete(old)
        } catch (_: IOException) {
            // The new one stands. What is left of the old one goes with the next [settle].
        }
    }

    fun drop(): Unit = disk.delete(folder)

    /** The old folder leaves its place only when the new one is whole and on the disk. */
    fun settle() {
        if (old.exists()) {
            if (!place.exists()) disk.move(if (folder.exists()) folder else old, place)
            disk.force(place.parent)
        }
        disk.delete(folder)
        disk.delete(old)
    }

    /** Every file with its size and its hour. */
    private fun Path.files(): Map<String, Pair<Long, FileTime>> =
        if (exists()) {
            Files.walk(this).use { all -> all.toList().filterNot { it.isDirectory() } }.associate {
                val facts = Files.readAttributes(it, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
                "${it.relativeTo(this)}" to (facts.size() to facts.lastModifiedTime())
            }
        } else {
            emptyMap()
        }

    private fun put(
        from: Path,
        to: Path,
    ) {
        disk.move(from, to)
        disk.force(to.parent)
    }
}
