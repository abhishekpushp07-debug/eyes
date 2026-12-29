package studio.engine.save

/** Validated opaque labels from the writer. Only the origin determines kinship. */
internal class Lineage(val origin: String, val lastWriter: String) {
    init {
        require(origin.isNotBlank() && lastWriter.isNotBlank())
    }
}
