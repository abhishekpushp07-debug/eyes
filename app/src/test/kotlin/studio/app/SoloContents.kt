package studio.app

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import studio.kernel.Hash
import studio.kernel.TitleId
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack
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

internal fun verifySoloEpisodes(
    archive: File,
    selected: TitleId,
    mounted: (String) -> InputStream,
): ByteArray =
    verifySoloArchive(archive, selected.value, mounted) { bytes ->
        checkNotNull(PackReader.readTitle(bytes, selected).getOrNull()) { "Invalid solo title pack" }
    }.first

// Archive-only fixtures exercise the inventory without decoding their synthetic bytes.
internal fun verifySoloContents(
    archive: File,
    selected: String,
    mounted: (String) -> InputStream,
): Pair<ByteArray, ByteArray> = verifySoloArchive(archive, selected, mounted) { null }

// AAPT omits ZIP directory entries. Inspect every member and bind each leaf to its mounted bytes.
private fun verifySoloArchive(
    archive: File,
    selected: String,
    mounted: (String) -> InputStream,
    decode: (ByteArray) -> TitlePack?,
): Pair<ByteArray, ByteArray> =
    ZipFile(archive).use { zip ->
        val prefix = "$ROOT$selected/"
        val title = prefix + "title.pack"
        val index = prefix + "index.json"
        val names = zip.soloNames(prefix)
        val pack = zip.mountedBytes(title, mounted)
        val root = decode(pack)
        val slots = root?.episodeSlots()
        val files = sortedMapOf("title.pack" to payload("title.pack", pack))
        for (name in names) {
            if (name == CATALOG || name == index || name == title || name.endsWith('/')) continue
            val path = name.removePrefix(prefix)
            val live = zip.mountedBytes(name, mounted)
            files[path] = payload(path, live)
            slots?.verifyEpisode(path, live)
        }
        check(slots.isNullOrEmpty()) { "Missing declared solo episode" }
        zip.mountedBytes(index, mounted).verifyIndex(selected, files.values.toList(), root)
        zip.mountedBytes(CATALOG, mounted) to pack
    }

private fun TitlePack.episodeSlots(): MutableMap<String, PackExpectation> {
    val slots = mutableMapOf<String, PackExpectation>()
    for (season in manifest.seasons) {
        for (entry in season.episodes) {
            val number = entry.number.toString().padStart(DIGITS, '0')
            val path = "${season.id.value}/e$number.pack"
            val expected = PackExpectation(manifest.id, season.id, entry.number, cast)
            check(slots.put(path, expected) == null) { "Duplicate solo episode slot" }
        }
    }
    return slots
}

private fun MutableMap<String, PackExpectation>.verifyEpisode(
    path: String,
    bytes: ByteArray,
) {
    if (!episode.matches(path)) return
    val expected = checkNotNull(remove(path)) { "Unexpected solo episode" }
    check(PackReader.read(bytes, expected).getOrNull() != null) { "Invalid solo episode pack" }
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
    title: TitlePack?,
) {
    val root =
        try {
            Json.parseToJsonElement(decodeToString()) as? JsonObject
        } catch (_: IllegalArgumentException) {
            null
        }
    checkNotNull(root) { "Malformed solo index" }
    val api = checkNotNull((root["engineApi"] as? JsonPrimitive)?.intOrNull)
    val version = checkNotNull((root["version"] as? JsonPrimitive)?.intOrNull)
    if (title != null) {
        check(api == title.manifest.engineApi && version == title.manifest.version) { "Solo index version mismatch" }
    }
    val expected =
        buildJsonObject {
            put("engineApi", api)
            put("files", JsonArray(files))
            put("title", selected)
            put("version", version)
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

private const val DIGITS = 2
private const val ROOT = "assets/titles/"
private const val CATALOG = ROOT + "catalog"
private val episode = Regex("""[a-z0-9]+(?:-[a-z0-9]+)*/e[0-9]{2,}\.pack""")
private val magic = "STPK".encodeToByteArray()
