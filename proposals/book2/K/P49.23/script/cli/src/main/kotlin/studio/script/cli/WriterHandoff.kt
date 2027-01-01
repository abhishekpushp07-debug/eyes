package studio.script.cli

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** In-memory preview of synthetic writer IDs only. Never opens the target or reads any payload. */
internal fun Handoff.writerInventory(destination: Handoff.Destination): ByteArray? {
    val snapshot = index(listOf("--to", "writer"), destination) ?: return null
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
