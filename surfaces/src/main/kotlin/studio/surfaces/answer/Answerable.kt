package studio.surfaces.answer

/** Only the open interaction's accepted kinds are exposed. No option targets are consulted here. */
internal class Answerable<I : Any, K, T : Any>(
    private val kind: (T) -> K,
) {
    private var active: I? = null
    private var submitting = false
    private var accepted: Set<K> = emptySet()

    var pending: Confirmation<I, T>? = null
        private set

    fun update(
        interaction: I?,
        kinds: Set<K>,
    ) {
        if (interaction != active || accepted != kinds) pending = null
        active = interaction
        accepted = kinds.toSet()
    }

    fun offers(target: T): Boolean = !submitting && active != null && kind(target) in accepted

    fun select(target: T): Boolean {
        val interaction = active ?: return false
        if (!offers(target) || interaction != active) return false
        pending = Confirmation(interaction, target)
        return true
    }

    fun dismiss() {
        pending = null
    }

    fun confirm(
        selection: Confirmation<I, T>,
        submit: (I, T) -> Unit,
    ): Boolean {
        if (submitting || selection !== pending || selection.interaction != active) return false
        pending = null
        submitting = true
        try {
            submit(selection.interaction, selection.target)
        } finally {
            submitting = false
        }
        return true
    }
}

/** Identity, rather than structural equality, prevents a stale tap from confirming a later selection. */
internal class Confirmation<I, T>(
    val interaction: I,
    val target: T,
)
