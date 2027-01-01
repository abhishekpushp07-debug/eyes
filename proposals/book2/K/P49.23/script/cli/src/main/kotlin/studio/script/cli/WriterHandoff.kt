package studio.script.cli

import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** In-memory preview of synthetic writer IDs only. Never opens the target or reads any payload. */
internal fun Handoff.writerInventory(destination: Handoff.Destination): ByteArray? {
    // A sibling can itself be a checkout. Check its branch only, without opening Git metadata.
    val markers = try {
        destination.inspect(Handoff.Audience.WRITER)
        generateSequence(destination.build) { it.parent }
            .takeWhile { !destination.checkout.startsWith(it) }
            .map { it.resolve(".git") }.toList()
    } catch (_: Exception) {
        return null
    }
    fun clear() = try {
        markers.all { Files.notExists(it, NOFOLLOW_LINKS) }
    } catch (_: SecurityException) {
        false
    }
    if (!clear()) return null
    val snapshot = index(listOf("--to", "writer"), destination, ::clear) ?: return null
    val files = snapshot.lists.mapKeys { (kind, _) -> "${kind.name.lowercase()}.txt" }
    val bytes = ByteArrayOutputStream()
    ZipOutputStream(bytes).use { zip ->
        fun entry(name: String, rows: List<String>) {
            zip.putNextEntry(ZipEntry(name).apply { timeLocal = destination.day.atStartOfDay() })
            for (row in rows) zip.write("$row\n".encodeToByteArray())
            zip.closeEntry()
        }
        entry("index.tsv", listOf("file\tcount") + files.map { (name, ids) -> "$name\t${ids.size}" })
        for ((name, ids) in files) entry(name, ids)
    }
    return bytes.toByteArray()
}
