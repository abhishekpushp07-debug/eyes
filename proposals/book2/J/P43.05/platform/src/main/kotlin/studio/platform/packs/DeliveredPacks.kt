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
    private val journal: Path
    private enum class State { Pending, History, Ready }
    private data class Receipt(val generation: Long, val state: State)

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
        journal = folder.resolve("checking")
    }

    /** Caller serializes verification and publication over an immutable, exclusively owned store tree. */
    public fun install(generation: Long, verify: (Path, String) -> Boolean): Boolean = onDisk {
        if (generation <= 0) return@onDisk false
        val prior = receipt() ?: resume(generation)
        if (prior == null) {
            if (!Files.notExists(folder, NOFOLLOW_LINKS)) return@onDisk false
            Files.createDirectories(folder)
        } else if (generation < prior.generation) return@onDisk false
        // Persist the generation floor before verification, even on the first attempt.
        val pending = if (prior == null || prior.state == State.Pending) State.Pending else State.History
        publish(journal, encode(generation, pending))
        if (prior?.state == State.Ready) Files.delete(marker)
        val root = store.resolve(generation.toString())
        if (!present(root) || !verify(root, hash)) return@onDisk false
        for ((path, stamp) in packs) {
            val bytes = read(root.resolve(path), stamp.bytes) ?: return@onDisk false
            if (digest(bytes) != stamp.sha256) return@onDisk false
            publish(folder.resolve(path.substringAfter('/')), bytes)
        }
        publish(marker, encode(generation, State.Ready))
        Files.delete(journal)
        true
    } == true

    public fun installed(generation: Long): Edition? = onDisk {
        if (generation > 0 && receipt() == Receipt(generation, State.Ready) &&
            present(store.resolve(generation.toString())) &&
            packs.keys.all { copyOf(it) != null }
        ) edition else null
    }

    /** Retained history never authorizes episode access. */
    public fun history(episode: Int): ByteArray? = onDisk {
        when (receipt()?.state) {
            State.History, State.Ready -> copyOf("packs/e$episode.pack")
            State.Pending, null -> null
        }
    }

    private fun encode(generation: Long, state: State): ByteArray {
        val record = "$generation\t$state"
        val check = digest("${folder.fileName}\t$record".encodeToByteArray())
        return "$record\t$check".encodeToByteArray()
    }

    /** Only the serialized installer can recover a transition, never a reader. */
    private fun resume(generation: Long): Receipt? {
        if (!Files.isDirectory(folder, NOFOLLOW_LINKS)) return null
        val checking = decode(journal) ?: return null
        val ready = decode(marker) ?: return null
        if (generation < checking.generation || ready.generation > checking.generation) return null
        // Pending can overlap only the first publication. History can overlap an older marker too.
        if (checking.state == State.Pending && ready.generation != checking.generation) return null
        Files.delete(marker)
        return checking
    }

    private fun receipt(): Receipt? {
        if (!Files.isDirectory(folder, NOFOLLOW_LINKS)) return null
        // A reader must never infer readiness from a pair of records.
        val file = when {
            Files.notExists(journal, NOFOLLOW_LINKS) -> marker
            Files.notExists(marker, NOFOLLOW_LINKS) -> journal
            else -> return null
        }
        return decode(file)
    }

    private fun decode(file: Path): Receipt? {
        if (!Files.isRegularFile(file, NOFOLLOW_LINKS) || Files.size(file) !in 1..92) return null
        val raw = Files.readAllBytes(file)
        val fields = raw.decodeToString().split('\t')
        if (fields.size != 3) return null
        val generation = fields[0].toLongOrNull()?.takeIf { it > 0 } ?: return null
        val state = State.entries.find { it.name == fields[1] } ?: return null
        if ((state == State.Ready) != (file == marker)) return null
        if (!raw.contentEquals(encode(generation, state))) return null
        return Receipt(generation, state)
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
