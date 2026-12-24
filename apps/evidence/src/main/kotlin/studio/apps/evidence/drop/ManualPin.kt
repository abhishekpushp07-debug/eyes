package studio.apps.evidence.drop

/** A new presenter is scoped to one offer. Expiration wins over a stale long-press menu. */
internal class ManualPin<Source : Any>(
    private val offered: Source,
    private val allowHint: Boolean,
) {
    private var visibleSince: Long? = null
    private var shown = false
    private var active = true

    fun expire() {
        active = false
        visibleSince = null
    }

    fun glint(
        nowMs: Long,
        visible: Boolean,
    ): Boolean {
        if (!active || !allowHint || shown) return false
        if (!visible) {
            visibleSince = null
            return false
        }
        val start = visibleSince ?: nowMs.also { visibleSince = it }
        if (nowMs < start || nowMs - start < WAIT_MS) return false
        shown = true
        return true
    }

    fun save(
        source: Source,
        pinIt: (Source) -> Unit,
        savePlayerPin: (Source) -> Unit,
    ) {
        if (active && source == offered) {
            expire()
            pinIt(source)
        } else {
            savePlayerPin(source)
        }
    }

    private companion object {
        const val WAIT_MS = 8_000L
    }
}
