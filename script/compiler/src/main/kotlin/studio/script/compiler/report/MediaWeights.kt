package studio.script.compiler.report

import studio.script.compiler.emit.AssetFile

/** A film has a second file for large phones: `cart.mp4` and `cart.large.mp4`. */
private const val LARGE = ".large"
private val drawn = setOf("webp", "png", "jpg", "jpeg")
private val folders = listOf("/place/", "/clip/", "/model/")

/** The bytes behind the ids of a title. A film has two sizes, everything else has one. */
internal class MediaWeights(
    private val files: List<AssetFile>,
) {
    /** Whether the file with these contents was among those that were weighed. */
    fun holds(sha256: String): Boolean = files.any { it.sha256 == sha256 }

    fun small(id: String): Long = sum(id)

    fun large(id: String): Long = files.find { it.id == id + LARGE }?.size ?: small(id)

    fun hasLarge(id: String): Boolean = files.any { it.id == id + LARGE }

    /** What lies on every phone. The large films do not, and what the binding reads never leaves the workshop. */
    fun installed(): Long = files.filterNot { it.id.endsWith(LARGE) || it.path.endsWith(".json") }.sumOf { it.size }

    /** The files that [row] cannot be shown without, better form and plain one, and that the folder does not hold. */
    fun absent(row: MediaRow): List<String> {
        val better =
            when (row.kind) {
                MediaKind.FILM, MediaKind.WALL -> row.rich.map { "$it.mp4" }
                MediaKind.MODEL, MediaKind.PLACE -> listOf("${row.item}.glb")
            }.filter { name -> files.none { it.path.endsWith("/$name") } }
        val pictures = row.plain.files + if (row.kind == MediaKind.PLACE) row.rich - row.item else emptySet()
        return better + pictures.filter { id -> files.none { it.id == id && it.path.substringAfterLast('.') in drawn } }
    }

    /** Rooms, films and models in the folder that no [shown] id asks for. What a script wrote for the binding is not media. */
    fun idle(shown: Set<String>): List<String> =
        files
            .filter { file -> folders.any { it in "/${file.path}" } && !file.path.endsWith(".json") }
            .filter { file -> shown.none { file.belongsTo(it) } }
            .map { it.path }
            .sorted()

    private fun sum(id: String): Long = files.filter { it.id == id && !it.path.endsWith(".json") }.sumOf { it.size }

    private fun AssetFile.belongsTo(name: String) = id == name || id == name + LARGE
}
