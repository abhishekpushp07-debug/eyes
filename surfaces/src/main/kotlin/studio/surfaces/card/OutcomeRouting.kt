package studio.surfaces.card

/** Navigate from wherever the player wandered before revealing any item. */
internal sealed interface OutcomeRoute {
    data class Thread(
        val key: String,
    ) : OutcomeRoute

    data class AppMain(
        val key: String,
    ) : OutcomeRoute

    data object Scene : OutcomeRoute
}

internal class OutcomeRouting<Token : Any> {
    private data class Reveal<Token : Any>(
        val token: Token,
        val last: Long,
    )

    private var awaiting: Reveal<Token>? = null

    fun start(
        token: Token,
        context: OutcomeRoute,
        retryAfter: Long?,
        focus: (OutcomeRoute) -> Unit,
    ) {
        awaiting = retryAfter?.let { Reveal(token, it) }
        focus(context)
    }

    fun revealed(
        token: Token,
        through: Long,
        reopen: () -> Unit,
    ) {
        val reveal = awaiting ?: return
        if (reveal.token != token || through < reveal.last) return
        awaiting = null
        reopen()
    }
}
