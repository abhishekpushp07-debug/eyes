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
 * The titles of one archive that `studioc seal` wrote, checked without any key: what is signed, that every file is sealed
 * and is the one that was signed, and that none is missing or too many. The format is owned by :script:model (SealedPack,
 * SealStatement, PackSignature), which the build cannot use.
 */
internal class ReleaseSeals(
    private val titles: Set<String>,
) {
    private data class Sealed(
        val slot: String,
        val sha256: String,
    )

    private val open = titles.flatMap { id -> listOf(FILES, STATEMENT, SIGNATURE).map { "$TITLES$id/$it" } } + KEYS
    private val clear = mutableMapOf<String, ByteArray>()
    private val sealed = mutableMapOf<String, Sealed>()

    /** Everything in the folder of a sealed title, and the list of keys. Its bytes mean nothing to a scan. */
    private fun covers(name: String): Boolean =
        titles.any { name.startsWith("$TITLES$it/") } || (titles.isNotEmpty() && name == KEYS)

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
        if (!covers(name)) {
            if (titles.isNotEmpty() && name.endsWith(PACK)) reject("a plain pack beside a sealed title")
            return inspect()
        }
        val before = if (name in open) clear.put(name, bytes) else sealed.put(name, Sealed(slot(bytes), sha256(bytes)))
        if (before != null) reject("duplicate title payload")
    }

    fun verify() {
        if (titles.isEmpty()) return
        val keys = trustedKeys(held(KEYS).decodeToString())
        for (id in titles) verify("$TITLES$id/", id, keys)
    }

    private fun verify(
        root: String,
        id: String,
        keys: Map<String, PublicKey>,
    ) {
        val said = statement(root, id, keys)
        val episodes = (said["episodes"] as? List<*>).orEmpty().map { "$it" }
        val files = sealed.filterKeys { it.startsWith(root) }.mapKeys { it.key.removePrefix(root) }
        val list = files.toSortedMap().entries.joinToString("") { (path, file) -> "${file.sha256} $path\n" }
        if (list != held(root + FILES).decodeToString()) reject("other sealed files than were signed")
        if (said["index"] != files[INDEX]?.sha256) reject("a seal for another index")
        val packs = files.keys.filter(episodePath::matches).map { it.removeSuffix(PACK) }
        if (packs.sorted() != episodes.sorted()) reject("a seal for other episodes")
        for ((path, file) in files) {
            val slots =
                when {
                    path in ofTheTitle -> listOf(SLOT)
                    assetPath.matches(path) -> episodes + SLOT
                    episodePath.matches(path) -> listOf(path.removeSuffix(PACK))
                    else -> reject("an unexpected file in a sealed title")
                }
            if (file.slot !in slots) reject("a file sealed with the key of another")
        }
    }

    /** Nothing in the statement is believed before its signature. */
    private fun statement(
        root: String,
        id: String,
        keys: Map<String, PublicKey>,
    ): Map<*, *> {
        val statement = held(root + STATEMENT)
        if (!signed(statement, held(root + SIGNATURE), keys)) reject("a seal that no listed key has signed")
        val said = JsonSlurper().parse(statement) as? Map<*, *> ?: reject("an invalid seal")
        if (said["title"] != id) reject("a seal for another title")
        if (said["files"] != sha256(held(root + FILES))) reject("a seal for another list of files")
        if ((said["doors"] as? List<*>).isNullOrEmpty()) reject("a signed title that is not sealed")
        return said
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
        private const val FILES = "seal.files"
        internal const val STATEMENT = "seal.json"
        internal const val SIGNATURE = "seal.sig"
        private const val KEYS = "assets/seal/$KEY_LIST"
        private const val PACK = ".pack"
        private const val SLOT = "title"

        /** What belongs to the whole title. The writer's replies come in a sealed one only. */
        private val ofTheTitle = setOf(INDEX, "title.pack", "catalog.days", "panel.json")

        // SealedPack: magic, version, length of the slot, slot, nonce, and then pieces with a tag each.
        private const val VERSION: Byte = 2
        private val magic = "STSL".encodeToByteArray() + VERSION
        private val slotAt = magic.size + Byte.SIZE_BYTES
        private val slotName = Regex("""[a-z0-9]+(?:-[a-z0-9]+)*(?:/e[0-9]{2,})?""")
        private const val NO_SLOT = 0

        private fun slot(bytes: ByteArray): String {
            val length = bytes.getOrNull(magic.size)?.toInt() ?: NO_SLOT
            if (length < NO_SLOT || bytes.size < slotAt + length || magic.indices.any { bytes[it] != magic[it] }) {
                reject("a file of a sealed title that is not sealed")
            }
            val slot = String(bytes, slotAt, length, Charsets.US_ASCII)
            if (!slotName.matches(slot)) reject("a file sealed for no known slot")
            return slot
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
