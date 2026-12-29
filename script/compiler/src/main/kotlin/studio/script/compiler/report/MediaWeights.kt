package studio.script.compiler.report

import studio.script.compiler.emit.AssetFile

/** The larger and the smaller file of one film, by the end of its name. */
private const val SMALL = "-360"
private const val LARGE = "-540"
private val drawn = setOf("webp", "png", "jpg", "jpeg")
private val folders = listOf("/place/", "/film/", "/model/")

/** The bytes behind the ids of a title. A film has two sizes, everything else has one. */
internal class MediaWeights(
    private val files: List<AssetFile>,
) {
    fun small(id: String): Long = sum(id, SMALL)

    fun large(id: String): Long = sum(id, LARGE)

    /** The files that [row] cannot be shown without, better form and plain one, and that the folder does not hold. */
    fun absent(row: MediaRow): List<String> {
        val better =
            when (row.kind) {
                MediaKind.FILM, MediaKind.WALL -> row.rich.flatMap { listOf("$it$SMALL.mp4", "$it$LARGE.mp4") }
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

    private fun sum(
        id: String,
        size: String,
    ): Long {
        val own = files.filter { it.belongsTo(id) && !it.path.endsWith(".json") }
        return own.filter { it.id == id + size }.ifEmpty { own }.sumOf { it.size }
    }

    private fun AssetFile.belongsTo(name: String) = id == name || id == name + SMALL || id == name + LARGE
}
