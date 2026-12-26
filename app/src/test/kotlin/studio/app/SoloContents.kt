package studio.app

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import studio.kernel.Hash
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Properties
import java.util.zip.GZIPInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

// AGP supplies the exact resource archive for this unit-test variant. Never pick a nearby build output.
internal fun Class<*>.unitResourceArchive(): File {
    val config = Properties()
    checkNotNull(getResourceAsStream("/com/android/tools/test_config.properties")).use { config.load(it) }
    val file = File(checkNotNull(config.getProperty("android_resource_apk")))
    check(file.isFile)
    return file
}

// AAPT omits ZIP directory entries. Inspect every member and bind each leaf to its mounted bytes.
internal fun verifySoloContents(
    archive: File,
    selected: String,
    mounted: (String) -> InputStream,
): Pair<ByteArray, ByteArray> =
    ZipFile(archive).use { zip ->
        val prefix = "$ROOT$selected/"
        val title = prefix + "title.pack"
        val index = prefix + "index.json"
        val names = zip.soloNames(prefix)
        val files = sortedMapOf<String, JsonObject>()
        var pack: ByteArray? = null
        for (name in names) {
            if (name == CATALOG || name == index || name.endsWith('/')) continue
            val path = name.removePrefix(prefix)
            val live = zip.mountedBytes(name, mounted)
            files[path] = payload(path, live)
            if (name == title) pack = live
        }
        zip.mountedBytes(index, mounted).verifyIndex(selected, files.values.toList())
        zip.mountedBytes(CATALOG, mounted) to checkNotNull(pack)
    }

private fun ZipFile.mountedBytes(
    name: String,
    mounted: (String) -> InputStream,
): ByteArray {
    val entry = checkNotNull(getEntry(name)) { "Missing solo asset" }
    check(!entry.isDirectory) { "Invalid solo asset" }
    val live = mounted(name.removePrefix("assets/")).use { it.readBytes() }
    check(getInputStream(entry).use { live.contentEquals(it.readBytes()) }) { "Solo asset mismatch" }
    return live
}

private fun ZipFile.soloNames(prefix: String): Set<String> {
    val names = mutableSetOf<String>()
    for (entry in entries()) {
        val name = entry.name
        checkEnvelope(entry)
        if (!name.startsWith(ROOT)) {
            check(ROOT !in name && !name.endsWith(".pack", ignoreCase = true)) { "Misplaced solo content" }
            continue
        }
        check(names.add(name)) { "Duplicate entry in solo assets" }
        if (name != ROOT && name != CATALOG && name != prefix) checkMember(name, prefix)
    }
    check(prefix + "catalog.days" in names)
    check(names.any { episode.matches(it.removePrefix(prefix)) })
    return names
}

private fun ZipFile.checkEnvelope(entry: ZipEntry) {
    if (!entry.isDirectory && !entry.name.endsWith(".pack")) {
        check(!getInputStream(entry).use { it.hasPackEnvelope() }) { "Disguised pack in solo archive" }
    }
}

// Match the compiler's sorted index against every observed leaf, including asset digest paths.
private fun payload(
    path: String,
    bytes: ByteArray,
): JsonObject {
    val digest = Hash.sha256(bytes).hex
    check(path == "title.pack" || path == "catalog.days" || episode.matches(path) || path == "assets/$digest") {
        "Unexpected file in solo package"
    }
    return buildJsonObject {
        put("path", path)
        put("sha256", digest)
        put("size", bytes.size)
    }
}

private fun ByteArray.verifyIndex(
    selected: String,
    files: List<JsonObject>,
) {
    val root =
        try {
            Json.parseToJsonElement(decodeToString()) as? JsonObject
        } catch (_: IllegalArgumentException) {
            null
        }
    checkNotNull(root) { "Malformed solo index" }
    val expected =
        buildJsonObject {
            put("engineApi", checkNotNull((root["engineApi"] as? JsonPrimitive)?.intOrNull))
            put("files", JsonArray(files))
            put("title", selected)
            put("version", checkNotNull((root["version"] as? JsonPrimitive)?.intOrNull))
        }
    check(contentEquals(expected.toString().encodeToByteArray())) { "Unexpected solo index inventory" }
}

private fun InputStream.hasPackEnvelope(): Boolean {
    val start = magic.size.inc() // Skip the version byte.
    val bytes = readNBytes(start + Short.SIZE_BYTES)
    return bytes.size == start + Short.SIZE_BYTES && magic.indices.all { bytes[it] == magic[it] } &&
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).getShort(start) == GZIPInputStream.GZIP_MAGIC.toShort()
}

private fun checkMember(
    name: String,
    prefix: String,
) {
    check(name.startsWith(prefix)) { "Unexpected title in solo archive" }
    val path = name.removePrefix(prefix).removeSuffix("/")
    check('\\' !in path && path.split('/').none { it.isEmpty() || it == "." || it == ".." })
}

private const val ROOT = "assets/titles/"
private const val CATALOG = ROOT + "catalog"
private val episode = Regex("""[a-z0-9]+(?:-[a-z0-9]+)*/e[0-9]{2,}\.pack""")
private val magic = "STPK".encodeToByteArray()
