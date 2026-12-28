package studio.platform.notify

/** Serial projection for a fake receiver. The budget owner alone retains the returned release callback. */
internal class SystemNotifierImpl(
    private val createChannel: () -> Unit,
    private val post: (ArrivalNotification) -> Unit,
    private val cancel: (String) -> Unit,
) {
    private var channel = false
    private val pending = mutableMapOf<String, ArrivalNotification>()

    fun schedule(arrival: ArrivalNotification): () -> Unit {
        if (!channel) {
            createChannel()
            channel = true
        }
        val title = arrival.titleId
        // Replacement must supersede the previous schedule even for the same object.
        val occurrence = arrival.copy()
        pending[title] = occurrence
        return {
            if (pending[title] === occurrence) {
                pending.remove(title)
                post(occurrence)
            }
        }
    }

    fun opened(title: String) {
        pending.remove(title)
        cancel(title)
    }
}
