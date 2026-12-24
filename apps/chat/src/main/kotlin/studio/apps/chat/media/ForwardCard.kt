package studio.apps.chat.media

internal data class ForwardTarget(
    val thread: String,
    val firstSeq: Long?,
)

internal sealed interface ForwardCard {
    data class Bundle(
        val sourceName: String,
        val count: Int,
        val source: ForwardTarget?,
    ) : ForwardCard {
        /** Never evaluate hidden text. Missing bindings can still open the latest visible row. */
        fun visible(
            threadVisible: Boolean,
            readPreview: () -> Sequence<String>,
        ): ForwardPreview {
            if (!threadVisible || source == null) return ForwardPreview(null, emptyList())
            val lines = readPreview().flatMap { it.lineSequence() }.take(PREVIEW_LINES).toList()
            return ForwardPreview(source, lines)
        }

        private companion object {
            const val PREVIEW_LINES = 2
        }
    }

    data class Items(
        val titles: List<String>,
    ) : ForwardCard
}

internal data class ForwardPreview(
    val target: ForwardTarget?,
    val lines: List<String>,
)
