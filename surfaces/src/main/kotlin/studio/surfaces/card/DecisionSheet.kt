package studio.surfaces.card

import java.util.Collections

internal data class DecisionPrompt(
    val label: String?,
    val text: String,
) {
    companion object {
        private const val SEPARATOR = " · "

        fun parse(
            prompt: String,
            toolKeywords: Set<String>,
        ): DecisionPrompt {
            val keyword = prompt.substringBefore(SEPARATOR)
            val text = prompt.substringAfter(SEPARATOR, "")
            return if (keyword in toolKeywords && text.isNotBlank()) {
                DecisionPrompt(keyword, text)
            } else {
                DecisionPrompt(null, prompt)
            }
        }
    }
}

/** The sheet consumes only the visible labels and the host's opaque choice handles. */
internal data class DecisionRow<Id : Any>(
    val id: Id,
    val text: String,
    val enabled: Boolean = true,
)

internal class DecisionSheet<Id : Any>(
    val prompt: DecisionPrompt,
    options: List<DecisionRow<Id>>,
) {
    private val original = options.toList()

    init {
        require(original.isNotEmpty() && original.distinctBy { it.id }.size == original.size)
    }

    var rows: List<DecisionRow<Id>> = Collections.unmodifiableList(original)
        private set
    var visible: Boolean = true
        private set
    private var pending: Id? = null

    fun choose(
        id: Id,
        send: (Id) -> Unit,
    ): Boolean {
        if (!visible || rows.none { it.id == id && it.enabled }) return false
        pending = id
        visible = false
        send(id)
        return true
    }

    /** Called with the matching interaction's projected attempts after the final reveal. */
    fun retry(tried: Set<Id>): Boolean {
        val chosen = pending ?: return false
        if (chosen !in tried) return false
        rows = Collections.unmodifiableList(rows.map { if (it.id in tried) it.copy(enabled = false) else it })
        pending = null
        visible = true
        return true
    }
}
