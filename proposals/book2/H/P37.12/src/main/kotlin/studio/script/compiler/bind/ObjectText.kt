package studio.script.compiler.bind

/** Validate one resolved model before adding any of its region text to the index. */
internal object ObjectText {
    data class Entry(val region: String, val words: String)

    sealed interface Result
    enum class Error : Result { BIND_MODEL_REGION_MISSING, BIND_OBJECT_TEXT_NOT_IN_SCRIPT }

    class Bound(
        private val pin: String,
        private val entries: List<Entry>,
        val warnMissingText: Boolean,
    ) : Result {
        fun forIndex(heldPins: Set<String>): List<Entry> = if (pin in heldPins) entries else emptyList()
    }

    fun bind(
        pin: String,
        regions: Set<String>,
        description: String?,
        scriptLines: List<String>,
        stillsCarryWriting: Boolean,
        entries: List<Entry>,
    ): Result {
        val checked = buildList {
            for (entry in entries) {
                val (region, words) = entry
                if (region.isBlank() || region !in regions) return Error.BIND_MODEL_REGION_MISSING
                if (words.isBlank() || words !in description.orEmpty() && scriptLines.none { words in it }) {
                    return Error.BIND_OBJECT_TEXT_NOT_IN_SCRIPT
                }
                add(entry)
            }
        }
        return Bound(pin, checked, stillsCarryWriting && checked.isEmpty())
    }
}
