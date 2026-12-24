package studio.surfaces.card

import java.util.concurrent.atomic.AtomicBoolean

/** One gate per published question. Only a new engine view can supply the next hint or count. */
internal class HintSheet(
    val remaining: Int,
    val text: String? = null,
) {
    private val pending = AtomicBoolean(false)

    val canRequest: Boolean get() = remaining > NONE && !pending.get()

    fun request(send: () -> Unit) {
        if (remaining > NONE && pending.compareAndSet(false, true)) send()
    }

    fun rejected() {
        pending.set(false)
    }

    private companion object {
        const val NONE = 0
    }
}
