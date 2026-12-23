package studio.surfaces.card

/** Unrevealed hints never enter the sheet. Wait for the engine to acknowledge each tap. */
internal class HintSheet(
    total: Int,
) {
    private companion object {
        const val NONE = 0
    }

    var remaining = total.coerceAtLeast(NONE)
        private set
    var text: String? = null
        private set
    private var requested = false
    val canRequest: Boolean get() = !requested && remaining > NONE

    fun request(hint: () -> Unit) {
        if (!canRequest) return
        requested = true
        hint()
    }

    fun revealed(
        message: String,
        left: Int,
    ) {
        if (!requested || left != remaining.dec()) return
        text = message
        remaining = left
        requested = false
    }
}
