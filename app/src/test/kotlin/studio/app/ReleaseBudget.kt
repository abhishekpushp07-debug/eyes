package studio.app

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.util.zip.ZipFile

// SizeBudgetTask writes the two identities first, followed only by integer metrics.
internal fun matchesBudget(
    report: String,
    bundle: String,
    native: String,
    measurements: String,
): Boolean {
    val prefix = """{"bundleSha256":"$bundle","nativeSha256":"$native","""
    val text = report.trimEnd()
    if (!text.startsWith(prefix) || !text.endsWith('}')) return false
    val fields = text.removePrefix(prefix).removeSuffix("}").split(',')
    val metrics =
        setOf(
            "baseBytes",
            "stackBytes",
            "largestEpisodeBytes",
            "episodeCount",
            "baselineRules",
            "profileBytes",
            "codeBytes",
            "resourcesBytes",
            "nativeBytes",
            "studio_assetsBytes",
            "title_packsBytes",
        )
    val metric = Regex(""""([a-zA-Z_]+)":(-?(?:0|[1-9]\d*))""")
    val values = mutableMapOf<String, Long>()
    for (field in fields) {
        val (name, raw) = metric.matchEntire(field)?.destructured ?: return false
        if (values.put(name, raw.toLongOrNull() ?: return false) != null) return false
    }
    if (values.keys != metrics) return false
    return matchesDownloads(measurements, values)
}

private fun matchesDownloads(
    measurements: String,
    values: Map<String, Long>,
): Boolean {
    val rows = measurements.lineSequence().toList()
    val download = Regex("""download bytes before=([1-9]\d*) after=([1-9]\d*) delta=(-?\d+)""")
    for (abi in listOf("arm64-v8a", "armeabi-v7a")) {
        val row = rows.singleOrNull { it.startsWith("$abi ") } ?: return false
        val (before, after, delta) = download.matchEntire(row.substringAfter(' '))?.destructured ?: return false
        val bytes = after.toLongOrNull() ?: return false
        val growth = bytes - (before.toLongOrNull() ?: return false)
        if (growth != delta.toLongOrNull()) return false
        if (abi == "arm64-v8a" && (bytes to growth) != (values["baseBytes"] to values["stackBytes"])) return false
    }
    return true
}

internal fun samePayload(
    bundle: File,
    apk: File,
): Boolean {
    val expected = payloadHashes(bundle, "base/")
    return expected.keys.any { it.endsWith(".so") } && expected == payloadHashes(apk, "")
}

private fun payloadHashes(
    archive: File,
    prefix: String,
): Map<String, String> =
    ZipFile(archive).use { zip ->
        val hashes = mutableMapOf<String, String>()
        for (entry in zip.entries()) {
            val name = entry.name
            val title = !entry.isDirectory && name.startsWith("${prefix}assets/titles/")
            if (!title && !name.endsWith(".so") && !name.endsWith(".pack")) continue
            check(name.startsWith(prefix))
            val key = name.removePrefix(prefix)
            check(hashes.put(key, zip.getInputStream(entry).use(::sha256)) == null)
        }
        hashes
    }

internal fun sha256(input: InputStream): String {
    val digest = MessageDigest.getInstance("SHA-256")
    DigestOutputStream(OutputStream.nullOutputStream(), digest).use { input.copyTo(it) }
    return digest.digest().toHexString()
}
