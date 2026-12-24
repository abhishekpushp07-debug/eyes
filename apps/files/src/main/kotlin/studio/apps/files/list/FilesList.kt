package studio.apps.files.list

/** Snapshot after reveal projection. Hidden names and empty hidden folders never enter the list. */
internal class FilesList<Id, F : Any> private constructor(
    private val visible: Map<Id, F>,
) {
    val entries: List<F> get() = visible.values.toList()

    fun find(id: Id): F? = visible[id]

    fun search(
        query: String,
        matches: (String, Set<Id>) -> Iterable<Id>,
    ): List<F> {
        // Empty filters mean unrestricted search in the shared index. Never issue one for an empty archive.
        if (visible.isEmpty() || query.isBlank()) return entries
        return matches(query, visible.keys.toSet())
            .asSequence()
            .filter(visible::containsKey)
            .distinct()
            .map(visible::getValue)
            .toList()
    }

    companion object {
        fun <Id, F : Any> project(
            files: Iterable<F>,
            id: (F) -> Id,
            isRevealed: (F) -> Boolean,
        ): FilesList<Id, F> = FilesList(files.filter(isRevealed).associateBy(id))
    }
}
