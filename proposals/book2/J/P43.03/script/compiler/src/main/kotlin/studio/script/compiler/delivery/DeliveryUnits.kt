package studio.script.compiler.delivery

import studio.script.compiler.report.MediaBudget
import java.security.MessageDigest

internal data class Cut(val id: String, val episodes: List<Int>, val base: Boolean)
internal data class Season(
    val prefix: String,
    val packs: Map<Int, ByteArray>,
    val budget: MediaBudget,
    val media: Map<String, ByteArray>,
    val cuts: List<Cut>? = null,
)

internal data class Folder(val cut: Cut, val files: Map<String, ByteArray>, val bytes: Long)

private val packName = Regex("[a-z][a-z0-9_]*")
private val component = Regex("[a-z0-9_-]+")
private fun validPath(path: String): Boolean {
    val parts = path.split('/')
    val name = parts.last().split('.')
    return parts.dropLast(1).all(component::matches) && name.size > 1 && name.all(component::matches)
}
private const val LIMIT = 60_000_000L
private fun hash(data: ByteArray) = MessageDigest.getInstance("SHA-256").digest(data).toHexString()

/** Synthetic compiler input after parsing. The caller publishes only a complete, successful batch. */
internal fun deliveryUnits(build: List<Season>): Result<List<Folder>> = try {
    val ids = mutableSetOf<String>()
    val output = build.flatMap { season ->
        val episodes = season.packs.keys.sorted()
        require(episodes.isNotEmpty() && episodes == (1..episodes.size).toList() &&
            episodes == season.budget.rows.map { it.number }) { "DELIVERY_COVERAGE" }
        require(season.packs.values.all { it.size in 1..60_000 }) { "DELIVERY_PACK_SIZE" }
        require(!season.budget.fails(release = true)) { "DELIVERY_MEDIA_BUDGET" }
        val measured = season.budget.rows.flatMap { row -> row.assets.map { it.path } }.toSet()
        require(measured == season.media.keys.toHashSet()) { "DELIVERY_MEDIA_COVERAGE" }
        val cuts = season.cuts?.map { it.copy(episodes = it.episodes.toList()) } ?: episodes.map {
            Cut("${season.prefix}_e$it", listOf(it), it == episodes.first())
        }
        val seen = mutableSetOf<Int>()
        for (cut in cuts) {
            require(packName.matches(cut.id) && ids.add(cut.id)) { "DELIVERY_UNIT_ID" }
            require(ids.size <= 100) { "DELIVERY_UNIT_COUNT" }
            require(cut.episodes.isNotEmpty()) { "DELIVERY_EMPTY" }
            for (number in cut.episodes) {
                require(seen.add(number)) { "DELIVERY_EPISODE_TWICE" }
                require(number != episodes.first() || cut.base) { "DELIVERY_FIRST_NOT_INSTALLED" }
            }
        }
        require(seen == episodes.toSet()) { "DELIVERY_COVERAGE" }
        cuts.map { emit(season, it) }
    }
    Result.success(output)
} catch (invalid: IllegalArgumentException) {
    Result.failure(invalid)
}

private fun emit(season: Season, cut: Cut): Folder {
    val files = sortedMapOf<String, ByteArray>()
    var bytes = 0L
    fun add(path: String, data: ByteArray) {
        require(data.size <= LIMIT - bytes) { "DELIVERY_UNIT_SIZE" }
        files[path] = data.copyOf()
        bytes += data.size
    }
    for (episode in season.budget.rows.filter { it.number in cut.episodes }) {
        add("packs/e${episode.number}.pack", season.packs.getValue(episode.number))
        for (asset in episode.assets) {
            require(validPath(asset.path)) { "DELIVERY_ASSET_PATH" }
            val path = "media/${asset.path}"
            if (path in files) continue
            val data = requireNotNull(season.media[asset.path]) { "DELIVERY_MISSING" }
            require(data.size.toLong() == asset.size && hash(data) == asset.sha256) { "DELIVERY_CHANGED" }
            add(path, data)
        }
    }
    val manifest = buildString {
        for ((path, data) in files) {
            val row = "$path\t${data.size}\t${hash(data)}"
            require(row.length <= 4096) { "DELIVERY_MANIFEST_ROW" }
            appendLine(row)
        }
    }
    add("manifest.tsv", manifest.encodeToByteArray())
    return Folder(cut, files, bytes)
}
