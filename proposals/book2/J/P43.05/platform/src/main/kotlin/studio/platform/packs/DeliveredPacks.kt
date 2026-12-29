package studio.platform.packs

import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.security.MessageDigest

public enum class Origin { Local, Delivered, Base }

public data class Edition(val title: String, val version: Int, val origin: Origin)

/** Select a whole title with the original local-first tie break. */
public fun selectEdition(title: String, complete: List<Edition>): Edition? =
    complete.filter { it.title == title && it.version > 0 }
        .minWithOrNull(compareByDescending<Edition> { it.version }.thenBy { it.origin })

public data class FileStamp(val bytes: Long, val sha256: String)

private fun digest(data: ByteArray) = MessageDigest.getInstance("SHA-256").digest(data).toHexString()

private inline fun <T> onDisk(action: () -> T): T? = try {
    action()
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null
}

/** Trusted catalogue facts pin one complete P43.03 manifest. Each installation gets a fresh generation. */
public class DeliveredPacks(
    private val store: Path,
    retained: Path,
    private val edition: Edition,
    season: String,
    unit: String,
    expected: Map<String, FileStamp>,
) {
    private val files = expected.toSortedMap()
    private val packs = files.filterKeys { it.matches(Regex("packs/e[1-9][0-9]*[.]pack")) }
    private val manifest = buildString {
        for ((path, stamp) in files) appendLine("$path\t${stamp.bytes}\t${stamp.sha256}")
    }.encodeToByteArray()
    public val hash: String = digest(manifest)
    private val folder: Path
    private val marker: Path

    init {
        require(edition.origin == Origin.Delivered && edition.version > 0 && packs.isNotEmpty())
        require(listOf(edition.title, season, unit).all { it.matches(Regex("[a-z0-9_-]+")) })
        require(files.all { (name, stamp) ->
            val parts = name.split('/')
            (name in packs || name.startsWith("media/")) &&
                parts.all { it != "." && it != ".." && it.matches(Regex("[a-z0-9_.-]+")) } &&
                stamp.bytes in 0..60_000_000 && stamp.sha256.matches(Regex("[a-f0-9]{64}"))
        })
        require(files.values.sumOf { it.bytes } + manifest.size <= 60_000_000)
        require(packs.values.all { it.bytes in 1..60_000 })
        val key = listOf(edition.title, season, edition.version, unit, hash).joinToString("\t")
        folder = retained.resolve(digest(key.encodeToByteArray()))
        marker = folder.resolve("verified")
    }

    /** Caller serializes verification and publication over an immutable, exclusively owned store tree. */
    public fun install(generation: Long, verify: (Path, String) -> Boolean): Boolean = onDisk {
        val prior = receipt()
        if (generation <= 0 || (prior != null && generation < kotlin.math.abs(prior))) return@onDisk false
        // A negative receipt keeps verified history while withdrawing access during any recheck.
        if (prior != null) publish(marker, (-generation).toString().encodeToByteArray())
        val root = store.resolve(generation.toString())
        if (!present(root) || !verify(root, hash)) return@onDisk false
        Files.createDirectories(folder)
        if (!Files.isDirectory(folder, NOFOLLOW_LINKS)) return@onDisk false
        for ((path, stamp) in packs) {
            val bytes = read(root.resolve(path), stamp.bytes) ?: return@onDisk false
            if (digest(bytes) != stamp.sha256) return@onDisk false
            publish(folder.resolve(path.substringAfter('/')), bytes)
        }
        publish(marker, generation.toString().encodeToByteArray())
        true
    } == true

    public fun installed(generation: Long): Edition? = onDisk {
        if (generation > 0 && receipt() == generation && present(store.resolve(generation.toString())) &&
            packs.keys.all { copyOf(it) != null }
        ) edition else null
    }

    /** Retained history never authorizes episode access. */
    public fun history(episode: Int): ByteArray? = onDisk {
        if (receipt() == null) null else copyOf("packs/e$episode.pack")
    }

    private fun receipt(): Long? {
        if (!Files.isDirectory(folder, NOFOLLOW_LINKS) || !Files.isRegularFile(marker, NOFOLLOW_LINKS)) return null
        if (Files.size(marker) !in 1..20) return null
        val text = Files.readString(marker)
        return text.toLongOrNull()?.takeIf { it != 0L && it != Long.MIN_VALUE && it.toString() == text }
    }

    private fun copyOf(path: String): ByteArray? {
        val stamp = packs[path] ?: return null
        return read(folder.resolve(path.substringAfter('/')), stamp.bytes)?.takeIf { digest(it) == stamp.sha256 }
    }

    private fun present(root: Path): Boolean {
        if (!Files.isDirectory(root, NOFOLLOW_LINKS)) return false
        val listing = read(root.resolve("manifest.tsv"), manifest.size.toLong()) ?: return false
        if (!listing.contentEquals(manifest)) return false
        return files.all { (name, stamp) ->
            val path = root.resolve(name)
            var parent = path.parent
            while (parent != root) {
                if (!Files.isDirectory(parent, NOFOLLOW_LINKS)) return false
                parent = parent.parent
            }
            Files.isRegularFile(path, NOFOLLOW_LINKS) && Files.size(path) == stamp.bytes
        }
    }

    private fun read(path: Path, size: Long): ByteArray? =
        if (Files.isRegularFile(path, NOFOLLOW_LINKS) && Files.size(path) == size) Files.readAllBytes(path) else null

    private fun publish(target: Path, bytes: ByteArray) {
        val temp = Files.createTempFile(folder, "pending-", ".tmp")
        try {
            Files.write(temp, bytes)
            Files.move(temp, target, ATOMIC_MOVE)
        } finally {
            Files.deleteIfExists(temp)
        }
    }
}
