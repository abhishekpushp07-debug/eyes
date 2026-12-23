import java.io.File
import java.nio.file.Files

/** Compare generated schemas to reviewed snapshots without including any payload in diagnostics. */
internal data class SeamEvidence(
    val name: String,
    val baseline: File,
    val current: File,
)

internal object SeamCheck {
    fun differences(
        expected: Set<String>,
        inputs: List<SeamEvidence>,
    ): List<String> {
        require(expected.isNotEmpty())
        val groups = inputs.groupBy { it.name }
        return (groups.keys + expected).sorted().mapNotNull { name ->
            val pair = groups[name]?.singleOrNull()
            when {
                name !in expected -> "$name has no registered seam"
                pair == null -> "$name needs exactly one comparison"
                !pair.baseline.isFile || !pair.current.isFile -> "$name is missing a snapshot"
                Files.isSameFile(pair.baseline.toPath(), pair.current.toPath()) -> "$name needs an independent output"
                else -> compare(pair)
            }
        }
    }

    private fun compare(pair: SeamEvidence): String? {
        val before = pair.baseline.readLines()
        val after = pair.current.readLines()
        if (before.none(String::isNotBlank) || after.none(String::isNotBlank)) return "${pair.name} has an empty dump"
        val differing = before.indices.firstOrNull { before[it] != after.getOrNull(it) }
        if (differing == null && before.size == after.size) return null
        return "${pair.name} changed at line ${(differing ?: before.size).inc()}"
    }
}
