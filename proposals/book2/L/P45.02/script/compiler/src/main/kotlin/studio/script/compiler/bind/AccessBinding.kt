package studio.script.compiler.bind

data class Pass(
    val id: String,
    val storeId: String,
    val nameKey: String,
    val descriptionKey: String,
    val episodes: Set<Int>,
)

class AccessBinding private constructor(val free: Set<Int>, val passes: List<Pass>, episodes: Set<Int>) {
    val coverage: Map<Int, Set<String>> = episodes.associateWith { episode ->
        if (episode in free) emptySet()
        else passes.filter { episode in it.episodes }.mapTo(mutableSetOf()) { it.storeId }
            .also { require(it.isNotEmpty()) { "ACCESS_EPISODE_UNCOVERED" } }
    }

    companion object {
        private val keys = setOf("kind", "id", "store_id", "name_key", "description_key", "season", "episodes")

        // Structural checks for callers that don't resolve title text, including the story boundary scan.
        fun bind(data: Map<String, *>?, seasonByEpisode: Map<Int, Int>): Result<AccessBinding> = try {
            Result.success(parse(data, seasonByEpisode))
        } catch (bad: IllegalArgumentException) {
            Result.failure(bad)
        }

        // Pass the current title's declared keys only. Null data means the file is absent.
        fun bind(
            data: Map<String, *>?,
            seasonByEpisode: Map<Int, Int>,
            titleTextKeys: Set<String>,
        ): Result<AccessBinding> {
            val result = bind(data, seasonByEpisode)
            val access = result.getOrNull() ?: return result
            if (access.passes.any { it.nameKey !in titleTextKeys || it.descriptionKey !in titleTextKeys }) {
                return Result.failure(IllegalArgumentException("ACCESS_UNKNOWN_TEXT_KEY"))
            }
            return result
        }

        private fun parse(data: Map<String, *>?, seasonByEpisode: Map<Int, Int>): AccessBinding {
            val episodes = seasonByEpisode.keys.toSet()
            require(1 in episodes && episodes.all { it > 0 }) { "ACCESS_UNKNOWN_EPISODE" }
            if (data == null) return AccessBinding(episodes, emptyList(), episodes)
            require(data.keys.all { it == "free" || it == "products" }) { "ACCESS_UNKNOWN_KEY" }
            fun number(value: Any?): Int = when (value) {
                is Int -> value
                is Long -> value.toInt().also { require(it.toLong() == value) { "ACCESS_NUMBER" } }
                else -> throw IllegalArgumentException("ACCESS_NUMBER")
            }
            fun list(value: Any?) = value as? List<*> ?: throw IllegalArgumentException("ACCESS_LIST")
            fun selected(value: Any?) = list(value).map(::number).toSet().also {
                require(episodes.containsAll(it)) { "ACCESS_UNKNOWN_EPISODE" }
            }
            val free = if ("free" in data) selected(data["free"]) else emptySet()
            require(1 in free) { "ACCESS_FIRST_NOT_FREE" }
            val products = if ("products" in data) list(data["products"]) else emptyList<Any>()
            val passes = products.map { raw ->
                val row = raw as? Map<*, *> ?: throw IllegalArgumentException("ACCESS_PRODUCT")
                require(row.keys.all { it in keys }) { "ACCESS_UNKNOWN_KEY" }
                require(row["kind"] == "pass") { "ACCESS_KIND" }
                fun text(key: String) = (row[key] as? String)?.takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("ACCESS_TEXT")
                require(("season" in row) xor ("episodes" in row)) { "ACCESS_TARGET" }
                val covered = if ("episodes" in row) selected(row["episodes"]) else {
                    val season = number(row["season"])
                    seasonByEpisode.filterValues { it == season }.keys.toSet()
                }
                require(covered.any { it !in free }) { "ACCESS_EMPTY_PASS" }
                Pass(text("id"), text("store_id"), text("name_key"), text("description_key"), covered)
            }
            require(passes.distinctBy { it.id }.size == passes.size &&
                passes.distinctBy { it.storeId }.size == passes.size) { "ACCESS_DUPLICATE_PRODUCT" }
            return AccessBinding(free, passes, episodes)
        }
    }
}
