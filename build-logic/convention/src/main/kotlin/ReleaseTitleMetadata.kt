import groovy.json.JsonException
import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.gradle.api.GradleException

// Only the exact identifiers emitted by StudioTitleAssets and writeTitle may repeat a forbidden title word.
internal fun scanContent(
    name: String,
    bytes: ByteArray,
    requested: Set<String>,
): ByteArray {
    if (name == CATALOG) {
        val expected = requested.sorted().joinToString("\n", postfix = "\n")
        if (requested.isEmpty() || !bytes.contentEquals(expected.encodeToByteArray())) reject("invalid title catalog")
        return byteArrayOf()
    }
    val (id) = titleIndex.matchEntire(name)?.destructured ?: return bytes
    if (id !in requested) reject("unexpected title directory")
    val payload = scanIndex(bytes, id)
    val values = payload.withoutCompilerPaths()
    for (title in requested) {
        val token = Regex("(?i)(?<![a-z0-9_-])${Regex.escape(title)}(?![a-z0-9_-])")
        if (values.repeatsId(token)) reject("repeated title ID")
    }
    return JsonOutput.toJson(payload).encodeToByteArray()
}

private fun Map<*, *>.withoutCompilerPaths(): Map<*, *> {
    val files = this["files"] as? List<*> ?: return this
    val values =
        files.map { item ->
            val file = item as? Map<*, *> ?: return@map item
            val path = file["path"] as? String ?: return@map file
            if (compilerPath.matches(path)) file.filterKeys { it != "path" } else file
        }
    return mapValues { if (it.key == "files") values else it.value }
}

private fun Any?.repeatsId(token: Regex): Boolean =
    when (this) {
        is Map<*, *> -> values.any { it.repeatsId(token) }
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
private val compilerPath =
    Regex("""title\.pack|catalog\.days|[a-z0-9]+(?:-[a-z0-9]+)*/e[0-9]{2,}\.pack|assets/[a-f0-9]{64}""")
private val titleIndex = Regex("""assets/titles/([^/]+)/index\.json""")

internal fun checkPackDirectory(
    name: String,
    pack: Map<*, *>,
) {
    if (!name.startsWith(TITLES)) return
    val id = name.removePrefix(TITLES).substringBefore('/')
    if (name == "$TITLES$id/title.pack") {
        val manifest = pack["manifest"] as? Map<*, *>
        val catalog = pack["catalog"] as? Map<*, *>
        if (manifest?.get("id") != id || catalog?.get("id") != id) reject("wrong root pack")
    } else {
        val header = pack["header"] as? Map<*, *>
        if (header?.get("title") != id) reject("wrong episode pack")
    }
}

private fun reject(category: String): Nothing = throw GradleException("Release contains $category")
