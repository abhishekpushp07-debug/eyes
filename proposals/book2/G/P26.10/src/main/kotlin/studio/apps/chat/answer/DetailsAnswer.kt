package studio.apps.chat.answer

/** Resolve only the exact, uniquely revealed item while this panel is open on the UI thread. */
internal class DetailsAnswer(
    private val useLabel: String,
    private val current: (Details) -> Offer?,
    private val act: (Attempt, Details) -> Boolean,
    private val submit: (Attempt, Details) -> Boolean,
) {
    sealed interface Panel {
        data class Photo(val asset: String) : Panel
        data class Message(val thread: String, val sequence: Long, val displayed: String) : Panel
    }

    data class Details(val item: Panel)
    enum class Route { ACT, CONFIRM }
    data class Offer(val attempt: Attempt, val target: Details, val route: Route)

    /** Share the same instance across panels, reopening and owner replacement until a real retry. */
    class Attempt {
        var available = true
            private set
        var dispatches = 0L
            private set

        internal fun dispatch(target: Details, send: (Attempt, Details) -> Boolean): Boolean {
            if (!available) return false
            dispatches++
            available = false
            // An exception can follow a write. Wait for host reconciliation in that case.
            val accepted = send(this, target)
            available = !accepted
            return accepted
        }
    }

    private var opening: Any? = null

    fun dismiss() {
        opening = null
    }

    private fun live(token: Any, offer: Offer): Boolean {
        val attempt = offer.attempt
        if (opening !== token || !attempt.available) return false
        val before = attempt.dispatches
        return current(offer.target) == offer && opening === token &&
            attempt.available && before == attempt.dispatches
    }

    /** Call on every opening, including ordinary panels with no offered answer. */
    fun open(panel: Panel, offer: Offer?): Confirmation? {
        val token = Any()
        opening = token
        if (offer == null || offer.target.item != panel) return null
        when (panel) {
            is Panel.Photo -> if (panel.asset.isBlank()) return null
            is Panel.Message -> if (panel.thread.isBlank() || panel.displayed.isBlank()) return null
        }
        if (!live(token, offer)) return null
        if (offer.route == Route.ACT) {
            offer.attempt.dispatch(offer.target, act)
            return null
        }
        return Confirmation(token, offer)
    }

    inner class Confirmation internal constructor(private val token: Any, private val offer: Offer) {
        val label = useLabel
        private val issued = offer.attempt.dispatches
        private var used = false

        fun dismiss() {
            if (opening === token) opening = null
        }

        fun confirm(): Boolean {
            if (used) return false
            used = true
            return issued == offer.attempt.dispatches && live(token, offer) &&
                offer.attempt.dispatch(offer.target, submit)
        }
    }

    companion object {
        /** Localized rows come from the photo binding. Offers never change these rows. */
        fun photoRows(taken: String?, sent: String?, device: String?, noCapture: String): List<String> =
            listOfNotNull(taken, sent, device).filter { it.isNotBlank() }.ifEmpty { listOf(noCapture) }
    }
}
