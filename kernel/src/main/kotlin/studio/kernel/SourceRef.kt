package studio.kernel

/** One-based line and optional one-based column in a writer's source file. */
public data class SourceRef(
    val file: String,
    val line: Int,
    val column: Int? = null,
)
