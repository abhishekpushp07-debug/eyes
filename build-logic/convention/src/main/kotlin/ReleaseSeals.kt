import groovy.json.JsonSlurper
import org.gradle.api.GradleException
import java.io.InputStream
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.HexFormat
import java.util.zip.ZipFile

/**
 * The titles of one archive that `studioc seal` wrote, checked without any key: what is signed, that every file is sealed,
 * and that none is missing or too many. The format is owned by :script:model (SealedPack, SealStatement, PackSignature),
 * which the build cannot use.
 */
internal class ReleaseSeals(
    private val titles: Set<String>,
) {
    private class Sealed(
        val slot: String,
        val length: Int,
    )

    private val open = titles.flatMap { id -> listOf(INDEX, STATEMENT, SIGNATURE).map { "$TITLES$id/$it" } } + KEYS
    private val clear = mutableMapOf<String, ByteArray>()
    private val sealed = mutableMapOf<String, Sealed>()

    /** Everything in the folder of a sealed title but its index, and the list of keys. Its bytes mean nothing to a scan. */
    fun covers(name: String): Boolean =
        titles.any { name.startsWith("$TITLES$it/") && name != "$TITLES$it/$INDEX" } ||
            (titles.isNotEmpty() && name == KEYS)

    /** The writer's replies stand in the index of a sealed title only. */
    fun allows(
        id: String,
        path: String,
    ): Boolean = id in titles && path == REPLIES

    /** A sealed film may be longer than any plain pack. */
    fun read(
        name: String,
        entry: InputStream,
    ): ByteArray = if (covers(name)) entry.readBytes() else entry.readReleaseEntry(name)

    /** Keeps what [verify] needs. The other rules [inspect] only what can be read without a key. */
    fun hold(
        name: String,
        bytes: ByteArray,
        inspect: () -> Unit,
    ) {
        if (titles.isEmpty()) return inspect()
        val covered = covers(name)
        if (!covered && name.endsWith(".pack")) reject("a plain pack beside a sealed title")
        val before =
            when {
                name in open -> clear.put(name, bytes)
                covered -> sealed.put(name, header(bytes))
                else -> null
            }
        if (before != null) reject("duplicate title payload")
        if (!covered) inspect()
    }

    /** [listed] is every file the indexes name, with its plain length. */
    fun verify(listed: Map<String, Int>) {
        if (titles.isEmpty()) return
        val keys = trustedKeys(held(KEYS).decodeToString())
        if (listed.keys != sealed.keys) reject("sealed files inconsistent with the index")
        for (id in titles) verify(id, keys, listed)
    }

    private fun verify(
        id: String,
        keys: Map<String, PublicKey>,
        listed: Map<String, Int>,
    ) {
        val root = "$TITLES$id/"
        val episodes = episodes(root, id, keys)
        val files = listed.filterKeys { it.startsWith(root) }.mapKeys { it.key.removePrefix(root) }
        val packs = files.keys.filter { it.endsWith(PACK) && it != ROOT_PACK }.map { it.removeSuffix(PACK) }
        if (packs.sorted() != episodes.sorted()) reject("a seal for other episodes")
        for ((path, size) in files) {
            val file = sealed.getValue(root + path)
            if (!file.fits(path, episodes)) reject("a file sealed with the key of another")
            if (file.length != sealedSize(size, file.slot)) reject("a sealed file of another length")
        }
    }

    private fun Sealed.fits(
        path: String,
        episodes: List<String>,
    ): Boolean =
        when {
            path.startsWith("assets/") && !path.endsWith(PACK) -> slot == TITLE_SLOT || slot in episodes
            path.endsWith(PACK) && path != ROOT_PACK -> slot == path.removeSuffix(PACK)
            else -> slot == TITLE_SLOT
        }

    /** Nothing in the statement is believed before its signature. */
    private fun episodes(
        root: String,
        id: String,
        keys: Map<String, PublicKey>,
    ): List<String> {
        val statement = held(root + STATEMENT)
        if (!signed(statement, held(root + SIGNATURE), keys)) reject("a seal that no listed key has signed")
        val said = JsonSlurper().parse(statement) as? Map<*, *> ?: reject("an invalid seal")
        if (said["title"] != id || said["index"] != sha256(held(root + INDEX))) reject("a seal for another index")
        if ((said["doors"] as? List<*>).isNullOrEmpty()) reject("a signed title that is not sealed")
        return (said["episodes"] as? List<*>).orEmpty().map { "$it" }
    }

    private fun held(name: String): ByteArray =
        clear[name] ?: reject("a sealed title without ${name.substringAfterLast('/')}")

    companion object {
        fun of(
            archive: ZipFile,
            prefix: String,
            requested: Set<String>,
            sealedBuild: Boolean,
        ): ReleaseSeals {
            val titles = requested.filter { archive.getEntry("$prefix$TITLES$it/$STATEMENT") != null }.toSet()
            // The closed track of a store takes a bundle too. A sealed title gets there by intention and never by accident.
            if (titles.isNotEmpty() && prefix.isNotEmpty() && !sealedBuild) reject("a sealed title in a public bundle")
            if (sealedBuild && titles != requested) reject("an open title in a sealed build")
            return ReleaseSeals(titles)
        }

        private const val INDEX = "index.json"
        internal const val STATEMENT = "seal.json"
        internal const val SIGNATURE = "seal.sig"
        private const val KEYS = "assets/seal/$KEY_LIST"
        private const val REPLIES = "panel.json"
        private const val ROOT_PACK = "title.pack"
        private const val PACK = ".pack"
        private const val TITLE_SLOT = "title"

        // SealedPack: magic, version, length of the slot, slot, nonce, and then pieces with a tag each.
        private const val VERSION: Byte = 2
        private val magic = "STSL".encodeToByteArray() + VERSION
        private val slotAt = magic.size + Byte.SIZE_BYTES
        private val slotName = Regex("""[a-z0-9]+(?:-[a-z0-9]+)*(?:/e[0-9]{2,})?""")
        private const val NONCE = 12
        private const val TAG = 16
        private const val PIECE = 65_536
        private const val ONE_PIECE = 1
        private const val NO_SLOT = 0

        /** The one place that knows how long a sealed file is. An empty one has a piece too. */
        private fun sealedSize(
            size: Int,
            slot: String,
        ): Int = slotAt + slot.length + NONCE + size + TAG * ((size + PIECE).dec() / PIECE).coerceAtLeast(ONE_PIECE)

        private fun header(bytes: ByteArray): Sealed {
            val length = bytes.getOrNull(magic.size)?.toInt() ?: NO_SLOT
            if (length < NO_SLOT || bytes.size < slotAt + length || magic.indices.any { bytes[it] != magic[it] }) {
                reject("a file of a sealed title that is not sealed")
            }
            val slot = String(bytes, slotAt, length, Charsets.US_ASCII)
            if (!slotName.matches(slot)) reject("a file sealed for no known slot")
            return Sealed(slot, bytes.size)
        }

        /** The fixed beginning of a P-256 key in its X.509 form. The app refuses the whole list for one other line. */
        private const val CURVE = "3059301306072a8648ce3d020106082a8648ce3d03010703420004"
        private const val KEY_SIZE = 91
        private const val NAME = 16
        private val signatureLine = Regex("""([0-9a-f]{$NAME}) ([A-Za-z0-9+/]{80,120}={0,2})\n""")

        private fun trustedKeys(text: String): Map<String, PublicKey> {
            val lines = text.lines().map { it.substringBefore('#').trim() }.filter(String::isNotEmpty)
            if (lines.isEmpty()) reject("an empty list of keys")
            return try {
                lines.associate { line ->
                    val key = Base64.getDecoder().decode(line)
                    if (key.size != KEY_SIZE || !HexFormat.of().formatHex(key).startsWith(CURVE)) reject(BAD_KEYS)
                    sha256(key).take(NAME) to KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(key))
                }
            } catch (_: IllegalArgumentException) {
                reject(BAD_KEYS)
            } catch (_: GeneralSecurityException) {
                reject(BAD_KEYS)
            }
        }

        private const val BAD_KEYS = "a list of keys the app cannot read"

        private fun signed(
            statement: ByteArray,
            signature: ByteArray,
            keys: Map<String, PublicKey>,
        ): Boolean {
            val (name, body) = signatureLine.matchEntire(signature.decodeToString())?.destructured ?: return false
            return try {
                Signature.getInstance("SHA256withECDSA").run {
                    initVerify(keys[name] ?: return false)
                    update(statement)
                    verify(Base64.getDecoder().decode(body))
                }
            } catch (_: IllegalArgumentException) {
                false
            } catch (_: GeneralSecurityException) {
                false
            }
        }

        private fun sha256(bytes: ByteArray): String =
            HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
    }
}

private fun reject(category: String): Nothing = throw GradleException("Release contains $category")
