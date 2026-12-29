import groovy.json.JsonException
import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.gradle.api.GradleException
import java.security.MessageDigest
import java.util.HexFormat

/** One inventory per ZIP. Compare the bytes observed in the same pass, in either entry order. */
internal class ReleaseTitleInventory(
    private val requested: Set<String>,
    private val seals: ReleaseSeals = ReleaseSeals(emptySet()),
) {
    private data class Payload(
        val size: Int,
        val sha256: String,
    )

    private val listed = mutableMapOf<String, Payload>()
    private val observed = mutableMapOf<String, Payload>()
    private val digest = MessageDigest.getInstance("SHA-256")

    // Check names before skipping empty directories. Mask only an approved title directory ID.
    fun checkEntryName(
        fullName: String,
        prefix: String,
        forbidden: List<String>,
    ) {
        val name = fullName.removePrefix(prefix)
        val relative = name.removePrefix(TITLES)
        val approved = name.startsWith(TITLES) && relative.substringBefore('/') in requested
        val path = if (approved) relative.substringAfter('/', "") else fullName
        if (forbidden.any { path.contains(it, true) }) reject("title vocabulary outside a pack")
    }

    // Only the exact identifiers emitted by StudioTitleAssets and writeTitle can be masked.
    fun scanContent(
        name: String,
        bytes: ByteArray,
    ): ByteArray {
        if (!name.startsWith(TITLES)) return bytes
        if (name == CATALOG) {
            val expected = requested.sorted().joinToString("\n", postfix = "\n")
            if (requested.isEmpty() ||
                !bytes.contentEquals(expected.encodeToByteArray())
            ) {
                reject("invalid title catalog")
            }
            return byteArrayOf()
        }
        val index = titleIndex.matchEntire(name)
        if (index != null) return readIndex(index.destructured.component1(), bytes)
        val payload = Payload(bytes.size, HexFormat.of().formatHex(digest.digest(bytes)))
        if (observed.put(name, payload) != null) reject("duplicate title payload")
        return bytes
    }

    private fun readIndex(
        id: String,
        bytes: ByteArray,
    ): ByteArray {
        if (id !in requested) reject("unexpected title directory")
        val payload = scanIndex(bytes, id)
        val files = payload["files"] as? List<*> ?: reject("missing file list")
        val fields = mutableListOf<Any?>()
        fields.collectFields(payload, indexKeys, "files")
        addFiles(files, id, fields)
        for (title in requested) {
            val token = Regex("(?i)(?<![a-z0-9_-])${Regex.escape(title)}(?![a-z0-9_-])")
            if (fields.repeatsId(token)) reject("repeated title ID")
        }
        return JsonOutput.toJson(payload).encodeToByteArray()
    }

    private fun addFiles(
        files: List<*>,
        id: String,
        fields: MutableList<Any?>,
    ) {
        for (row in files) {
            val file = row as? Map<*, *> ?: reject("invalid file entry")
            val path = file["path"] as? String ?: reject("missing file path")
            fields.collectFields(file, fileKeys, "path")
            val size = file["size"] as? Int ?: reject("invalid file size")
            val sha = file["sha256"] as? String ?: reject("missing file digest")
            if (!seals.allows(id, path)) checkIndexedPath(path, sha)
            if (listed.put("$TITLES$id/$path", Payload(size, sha)) != null) reject("duplicate indexed path")
        }
    }

    fun verify() {
        val (sealed, open) = listed.toList().partition { (name, _) -> seals.covers(name) }
        seals.verify(sealed.associate { (name, payload) -> name to payload.size })
        if (open.toMap() != observed) reject("title payloads inconsistent with the index")
    }
}

// Writer keys are structural only at the level where writeTitle emits them.
private val indexKeys = setOf("engineApi", "files", "title", "version")
private val fileKeys = setOf("path", "sha256", "size")

private fun MutableList<Any?>.collectFields(
    source: Map<*, *>,
    keys: Set<String>,
    handled: String,
) {
    for ((key, value) in source) {
        if (key !in keys) add(key)
        if (key != handled) add(value)
    }
}

private fun Any?.repeatsId(token: Regex): Boolean =
    when (this) {
        is Map<*, *> -> any { (key, value) -> key.repeatsId(token) || value.repeatsId(token) }
        is List<*> -> any { it.repeatsId(token) }
        is String -> token.containsMatchIn(this)
        else -> false
    }

private fun scanIndex(
    bytes: ByteArray,
    id: String,
): Map<*, *> {
    val index =
        try {
            JsonSlurper().parse(bytes) as? Map<*, *> ?: reject("invalid title index")
        } catch (_: JsonException) {
            reject("invalid title index")
        }
    // The compiler emits canonical JSON. A round trip also exposes duplicate keys collapsed by the parser.
    if (index["title"] != id || !bytes.contentEquals(JsonOutput.toJson(index).encodeToByteArray())) {
        reject("invalid title index")
    }
    return index.mapValues { if (it.key == "title") "" else it.value }
}

internal const val TITLES = "assets/titles/"
internal const val CATALOG = "${TITLES}catalog"

// Structural paths may contain an ordinary word that is also an ID. The forbidden vocabulary scan
// still receives these paths unmodified.
private val episodePath = Regex("""[a-z0-9]+(?:-[a-z0-9]+)*/e[0-9]{2,}\.pack""")
private val assetPath = Regex("""assets/[a-f0-9]{64}""")
private const val EPISODE_DIGITS = 2
private const val FIRST_EPISODE = 1
private const val MAX_SEASON_LENGTH = 48
private val titleIndex = Regex("""assets/titles/([^/]+)/index\.json""")

// A season can itself be named "assets". Only digest-named files use the asset rule.
private fun checkIndexedPath(
    path: String,
    sha: String,
) {
    if (path == "title.pack" || path == "catalog.days" || episodePath.matches(path)) return
    if (!assetPath.matches(path)) reject("unexpected indexed path")
    if (path != "assets/$sha") reject("unexpected asset digest")
}

internal fun checkPackDirectory(
    name: String,
    pack: Map<*, *>,
) {
    val id = name.removePrefix(TITLES).substringBefore('/')
    if (name == "$TITLES$id/title.pack") {
        val manifest = pack["manifest"] as? Map<*, *>
        val catalog = pack["catalog"] as? Map<*, *>
        if (manifest?.get("id") != id || catalog?.get("id") != id) reject("wrong root pack")
        if (pack["release"] != true) reject("development pack")
    } else {
        val header = pack["header"] as? Map<*, *>
        if (header?.get("title") != id) reject("wrong episode pack")
        if (header["release"] != true) reject("development pack")
        checkEpisodePath(name.removePrefix("$TITLES$id/"), header)
        if ("assetRefs" in header) checkReleaseMedia(header["assetRefs"])
    }
}

// Match PackReader's release rules even for a brief too short for the private text scan.
private fun checkReleaseMedia(value: Any?) {
    val refs = value as? List<*> ?: reject("invalid media references")
    for (item in refs) {
        val ref = item as? Map<*, *> ?: reject("invalid media reference")
        if (ref["placeholder"] != false || ref["hash"] !is String || ref["brief"] != null) reject("development media")
    }
}

// Use the same season and episode spelling as Emitter. A matching digest alone cannot prove the slot.
private fun checkEpisodePath(
    path: String,
    header: Map<*, *>,
) {
    val season = header["season"] as? String ?: reject("invalid season")
    val number = header["episode"] as? Int ?: reject("invalid episode number")
    if (season.length > MAX_SEASON_LENGTH || number < FIRST_EPISODE) reject("invalid episode coordinates")
    val digits = number.toString().padStart(EPISODE_DIGITS, '0')
    if (path != "$season/e$digits.pack") reject("wrong episode path")
}

private fun reject(category: String): Nothing = throw GradleException("Release contains $category")
