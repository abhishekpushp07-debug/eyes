package studio.script.compiler.emit

public data class AssetFile(
    val path: String,
    val kind: String,
    val size: Long,
    val sha256: String,
    val facts: AssetFacts,
) {
    /** The large size of a film. It is never installed with the game. */
    internal val large: Boolean get() = kind == "clip" && path.endsWith(".large.mp4")

    public val id: String get() = path.substringAfterLast('/').substringBeforeLast('.')

    public fun matches(name: String): Boolean = name == id || name == path || name == path.substringAfterLast('/')

    /** What nobody names, because it comes with a thing of this [kind]: a large film, the views of a room, a depth map. */
    internal fun isPartOf(
        kind: String,
        name: String,
    ): Boolean =
        when (this.kind) {
            "clip" -> kind == "clip" && id == name + LARGE
            "view" -> kind == "place" && id.startsWith("$name-")
            "depth" -> kind == "image" && id == "$name.depth"
            else -> false
        }

    /** Whoever names a thing uses its parts as well. */
    internal fun serves(name: String): Boolean = matches(name) || wholes.any { isPartOf(it, name) }
}

/** The large size of a film has the name of the film and this. */
internal const val LARGE: String = ".large"

private val wholes = listOf("clip", "place", "image")

/**
 * A thing with every file of it that comes to a phone: a room with its views, a photo with its depth map. The one that was
 * asked for comes first, the others by their names.
 */
public fun List<AssetFile>.thing(
    kind: String,
    name: String,
): List<AssetFile> {
    val main = firstOrNull { it.kind == kind && it.matches(name) } ?: return emptyList()
    return listOf(main) + filter { it.isPartOf(kind, main.id) && !it.large }.sortedBy { it.id }
}

/** What the owner says yes to. A thing of several files has one digest over all of them, so none can be exchanged alone. */
public fun List<AssetFile>.digest(): String? {
    if (isEmpty()) return null
    val all = joinToString("\n") { "${it.id} ${it.sha256}" }
    return singleOrNull()?.sha256 ?: digest(all.encodeToByteArray())
}
