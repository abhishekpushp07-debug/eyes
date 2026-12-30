package studio.script.cli.story

import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.copyToRecursively
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.exists
import kotlin.io.path.moveTo
import kotlin.io.path.name

/**
 * Changes a folder as a whole. The new one is made complete beside the old one and then takes its place, so whatever goes
 * wrong, a full disk or a power cut, the writer has the old state or the new one.
 */
@OptIn(ExperimentalPathApi::class)
internal class Exchange(
    private val place: Path,
) {
    /** Where the new state grows. */
    val folder: Path = place.resolveSibling(".${place.name}.new")
    private val old = place.resolveSibling(".${place.name}.old")

    /** The folder to change: all that [place] holds. Ends first what an earlier one left behind. */
    fun open(): Path {
        settle()
        folder.createDirectories()
        if (place.exists()) place.copyToRecursively(folder, followLinks = false, overwrite = true)
        return folder
    }

    fun take() {
        if (place.exists()) place.moveTo(old, ATOMIC_MOVE)
        folder.moveTo(place, ATOMIC_MOVE)
        old.deleteRecursively()
    }

    fun drop(): Unit = folder.deleteRecursively()

    /** While the old folder stood in its place, the new one may be half made. */
    fun settle() {
        if (!place.exists() && old.exists()) (if (folder.exists()) folder else old).moveTo(place, ATOMIC_MOVE)
        folder.deleteRecursively()
        old.deleteRecursively()
    }
}
