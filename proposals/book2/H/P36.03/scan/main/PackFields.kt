package studio.script.compiler.report

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.StoryDate
import studio.script.compiler.assets.Provenance

private fun validEpisodeField(key: String, value: Any?): Boolean = when (key) {
    "formatMinor" -> value is Int
    "ops", "interactions", "pages", "pins", "assets", "infoPages" -> value is List<*>
    "header", "places", "direction" -> value is Map<*, *>
    else -> false
}

private fun validHeaderField(key: Any?, value: Any?): Boolean = when (key) {
    "title", "season", "name", "date", "logline", "contentHash", "structureHash" -> value is String
    "episode", "formatVersion", "engineApi" -> value is Int
    "release" -> value is Boolean
    "assetRefs" -> value is List<*>
    else -> false
}

// Only the direct, typed PackHeader.date is schema metadata. Keep every other subtree intact.
private fun episodeKeys(name: String, root: Map<String, *>): Sequence<String>? {
    if (root["ops"] !is List<*>) return null
    val header = root["header"] as? Map<*, *> ?: return null
    val season = header["season"] as? String ?: return null
    val number = header["episode"] as? Int ?: return null
    val date = header["date"] as? String ?: return null
    if (header["title"] !is String || header["name"] !is String || header["logline"] !is String) return null
    if (name != episodePath(season, number)) return null
    if (StoryDate.parse(date).getOrNull()?.format() != date) return null
    if (header.any { (key, value) -> !validHeaderField(key, value) }) return null
    if (root.any { (key, value) -> !validEpisodeField(key, value) }) return null
    return AssetsLedger.decodedKeys(sequenceOf(root + ("header" to (header - "date"))))
}

/** Require the independent manifest roster and a checked, lossless decoder using Kotlin scalars. */
internal fun AssetsLedger.scanPackFields(
    files: Map<String, ByteArray>,
    expectedEpisodes: Set<String>,
    boundFiles: Map<String, Map<Int, FileGrant>> = emptyMap(),
    evidence: Map<String, EpisodeEvidence> = emptyMap(),
    decode: (String, ByteArray) -> Map<String, *>?,
): List<Problem> {
    fun error(message: String) = Problem(ProblemCode.PACK_PRIVATE_TEXT, Severity.ERROR, message)
    if (expectedEpisodes.isEmpty() || "title.pack" in expectedEpisodes || files.keys != expectedEpisodes + "title.pack") {
        return listOf(error("Cannot verify pack roster"))
    }
    if (!expectedEpisodes.containsAll(boundFiles.keys)) return listOf(error("Cannot verify file bindings"))
    if (!expectedEpisodes.containsAll(evidence.keys)) return listOf(error("Cannot verify episode evidence"))
    val ids = mutableSetOf<String>()
    return (listOf("title.pack") + expectedEpisodes).mapNotNull { name ->
        val bytes = files.getValue(name)
        val label = if (name == "title.pack") "title.pack" else "episode pack"
        try {
            val root = decode(name, bytes)
            val keys = when {
                root.isNullOrEmpty() -> null
                name == "title.pack" -> titleKeys(root, expectedEpisodes, ids)
                else -> {
                    val bound = checkedDirection(root, boundFiles[name].orEmpty(), ids)
                    episodeKeys(name, evidence[name]?.let { checkedEpisode(bound, it) } ?: bound)
                }
            }
            when {
                keys == null -> error("Cannot verify $label")
                Provenance.forbiddenKey(keys) -> error("Private asset field in $label")
                else -> null
            }
        } catch (_: RuntimeException) {
            error("Cannot verify $label")
        }
    }
}
