package studio.desk

import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/** The one file the desk ever writes. A link in its place would lead somewhere else, so it is refused. */
internal class PenFile(
    private val file: Path,
    title: Path,
) {
    private val home = title.toRealPath().resolve(title.relativize(file.parent))

    /** Null while there is no such file. */
    fun read(): String? {
        if (!Files.exists(file, NOFOLLOW_LINKS)) return null
        if (!Files.isRegularFile(file, NOFOLLOW_LINKS)) throw IOException("${file.fileName} is no file of this title")
        return Files.readString(file)
    }

    /** Puts [new] in the place of [old]. False when the file reads otherwise by now: then nothing is written. */
    fun write(
        old: String?,
        new: String?,
    ): Boolean {
        if (file.parent.toRealPath() != home) throw IOException("${file.parent.fileName} lies outside the title")
        if (read() != old) return false
        if (new == null) {
            Files.delete(file)
        } else {
            // The game's own tools pass by a name that begins so. A power cut leaves the old file or the new one, never half.
            val fresh = file.resolveSibling("._${file.fileName}")
            Files.writeString(fresh, new)
            Files.move(fresh, file, ATOMIC_MOVE, REPLACE_EXISTING)
        }
        return true
    }
}
