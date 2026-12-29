package studio.services.core.delivery

import java.io.IOException
import java.io.InputStream
import java.io.UncheckedIOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.security.DigestInputStream
import java.security.MessageDigest

private const val LIMIT = 60_000_000L
private val pack = Regex("packs/e([1-9][0-9]*)[.]pack")
private val segment = Regex("[a-z0-9_-]+")
private val hex = Regex("[a-f0-9]{64}")

/** Run on the owning IO worker. The pack reader validates the complete envelope and returns its engine API. */
public fun verifyUnit(
    root: Path,
    expectedHash: String,
    supported: IntRange,
    inspect: (Int, InputStream) -> Int?,
): DeliveryFailure? = try {
    val valid = Files.isDirectory(root, NOFOLLOW_LINKS) && hex.matches(expectedHash) &&
        verifyManifest(root, expectedHash, supported, inspect)
    if (valid) null else DeliveryFailure.Integrity
} catch (_: IOException) {
    DeliveryFailure.Store
} catch (_: UncheckedIOException) {
    DeliveryFailure.Store
} catch (_: SecurityException) {
    DeliveryFailure.Store
}

private fun verifyManifest(
    root: Path,
    expectedHash: String,
    supported: IntRange,
    inspect: (Int, InputStream) -> Int?,
): Boolean {
    val count = countFiles(root)
    val manifest = root.resolve("manifest.tsv")
    if (count < 2 || !Files.isRegularFile(manifest, NOFOLLOW_LINKS)) return false
    var total = Files.size(manifest)
    if (total !in 1..LIMIT) return false
    val buffer = ByteArray(64 * 1024)
    val digest = MessageDigest.getInstance("SHA-256")
    var previous = ""
    var hasPack = false
    var checked = 1L
    DigestInputStream(Files.newInputStream(manifest), digest).buffered().use { input ->
        while (true) {
            val row = readRow(input) ?: break
            val fields = row.split('\t')
            if (fields.size != 3) return false
            val (path, amount, hash) = fields
            val bytes = amount.toLongOrNull() ?: return false
            if (bytes !in 0..(LIMIT - total) || bytes.toString() != amount || !hex.matches(hash)) return false
            if (path <= previous || !validPath(path)) return false
            val episode = pack.matchEntire(path)?.groupValues?.get(1)?.toIntOrNull()
            if (path.startsWith("packs/") && (episode == null || bytes !in 1..60_000)) return false
            val file = root.resolve(path)
            if (!Files.isRegularFile(file, NOFOLLOW_LINKS) || Files.size(file) != bytes) return false
            if (!verifyFile(file, hash, episode, buffer, supported, inspect)) return false
            hasPack = hasPack || episode != null
            previous = path
            total += bytes
            checked++
        }
    }
    return hasPack && checked == count && digest.digest().toHexString() == expectedHash
}

private fun countFiles(root: Path): Long = Files.walk(root).use { entries ->
    var count = 0L
    for (file in entries.iterator()) {
        if (Files.isDirectory(file, NOFOLLOW_LINKS)) continue
        if (!Files.isRegularFile(file, NOFOLLOW_LINKS)) return -1L
        count++
    }
    count
}

private fun validPath(path: String): Boolean {
    if (pack.matches(path)) return true
    if (!path.startsWith("media/")) return false
    val parts = path.split('/')
    val name = parts.last().split('.')
    return parts.dropLast(1).all(segment::matches) && name.size > 1 && name.all(segment::matches)
}

/** Only a clean EOF ends the table. Bad rows produce an empty, invalid field. */
private fun readRow(input: InputStream): String? {
    val row = StringBuilder()
    while (row.length <= 4096) {
        when (val next = input.read()) {
            -1 -> return if (row.isEmpty()) null else ""
            10 -> return row.toString()
            9, in 32..126 -> row.append(next.toChar())
            else -> return ""
        }
    }
    return ""
}

private fun verifyFile(
    file: Path,
    hash: String,
    episode: Int?,
    buffer: ByteArray,
    supported: IntRange,
    inspect: (Int, InputStream) -> Int?,
): Boolean {
    val digest = MessageDigest.getInstance("SHA-256")
    DigestInputStream(Files.newInputStream(file), digest).use { input ->
        if (episode == null) {
            while (input.read(buffer) != -1) continue
        } else {
            val api = inspect(episode, input) ?: return false
            if (api !in supported || input.read() != -1) return false
        }
    }
    return digest.digest().toHexString() == hash
}
