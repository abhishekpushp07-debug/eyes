package studio.script.compiler.report

import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryDate

/** Project only season.id and episode.number from the independent source manifest. */
internal fun episodeRoster(episodes: Iterable<Pair<String, Int>>): Set<String> = buildSet {
    for ((season, number) in episodes) {
        require(SeasonId.of(season).getOrNull() != null && number > 0)
        require(add(episodePath(season, number)))
    }
}

internal fun episodePath(season: String, number: Int) = "$season/e${number.toString().padStart(2, '0')}.pack"

private fun validOrigin(value: Any?, roster: Set<String>): Boolean {
    val origin = value as? Map<*, *> ?: return false
    val season = origin["season"] as? String ?: return false
    val episode = origin["episode"] as? Int ?: return false
    return origin.size == 2 && episodePath(season, episode) in roster
}

private fun validContent(source: Map<*, *>, roster: Set<String>): Boolean {
    val id = source["id"] as? String ?: return false
    if (id.isBlank()) return false
    return when (source["type"]) {
        "document" -> source.size == 4 && validOrigin(source["origin"], roster) &&
            (source["lineCount"] as? Int ?: 0) > 0
        "log" -> source.size == 3 && validOrigin(source["origin"], roster)
        "image", "old-chat" -> source.size == 2 && AssetId.of(id).getOrNull() != null
        else -> false
    }
}

private fun validVisibility(value: Any?, roster: Set<String>): Boolean {
    val visibility = value as? Map<*, *> ?: return false
    return when (visibility["type"]) {
        "always" -> visibility.size == 1
        "pin" -> visibility.size == 3 && PinId.of(visibility["pin"] as String).getOrNull() != null &&
            SeasonId.of(visibility["season"] as String).getOrNull() != null
        "anchor" -> visibility.size == 3 && validOrigin(visibility["origin"], roster) &&
            (visibility["pc"] as? Int ?: -1) >= 0
        else -> false
    }
}

// Scan all original children, including the source subtree, without modifying the input.
internal fun titleKeys(root: Map<String, *>, roster: Set<String>, ids: MutableSet<String>): Sequence<String> {
    if ("files" !in root) return AssetsLedger.decodedKeys(sequenceOf(root))
    val directory = root["files"] as Map<*, *>
    val folders = (directory["folders"] as List<*>).map { folder ->
        val record = folder as Map<*, *>
        require(record["name"] is String)
        record["id"] as String
    }.toSet()
    val rows = (directory["files"] as List<*>).map {
        val row = it as Map<*, *>
        val id = row["id"] as String
        require(AssetId.of(id).getOrNull() != null && ids.add(id))
        val details = row["details"] as Map<*, *>
        val date = details["date"] as String
        require(details["folder"] in folders && details["name"] is String)
        require(StoryDate.parse(date).getOrNull()?.format() == date)
        val source = row["source"] as Map<*, *>
        require(validContent(source, roster) && validVisibility(row["visibleFrom"], roster))
        listOf(row - "source" - "details", details - "date", source)
    }
    return AssetsLedger.decodedKeys(sequenceOf(root + ("files" to listOf(directory - "files", rows))))
}

internal fun checkedDirection(root: Map<String, *>, bindings: Map<Int, FileGrant>, ids: Set<String>): Map<String, *> {
    if (bindings.isEmpty()) return root
    val ops = root["ops"] as List<*>
    val direction = (root["direction"] as Map<*, *>).toMutableMap()
    for ((pc, expected) in bindings) {
        val (id, pinId, mode) = expected
        require(pc in ops.indices && id in ids)
        val key = "pin.$pc"
        val pin = direction[key] as Map<*, *>
        val op = ops[pc] as Map<*, *>
        require(PinId.of(pinId).getOrNull() != null && (mode == "MANUAL" || mode == "AUTO"))
        require(op["type"] == "grant" && op["pin"] == pinId && op["mode"] == mode)
        require(pin["id"] == pinId && pin["grant"] == mode.lowercase())
        require(pin["source"] == "file($id)")
        direction[key] = pin - "source"
    }
    return root + ("direction" to direction)
}
