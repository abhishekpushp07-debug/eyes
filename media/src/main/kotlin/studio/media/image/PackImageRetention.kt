package studio.media.image

import coil3.memory.MemoryCache

/** Main-thread entry points for the host's viewer and trim callbacks. No second bitmap cache. */
internal class PackImageRetention(
    private val cache: MemoryCache,
    private val schedule: (Long, () -> Unit) -> Unit,
) {
    private var active: MemoryCache.Key? = null
    private var open = false
    private var ticket = START

    fun viewerOpened(key: MemoryCache.Key) {
        ticket++
        active?.takeIf { it != key }?.let(cache::remove)
        active = key
        open = true
    }

    fun viewerClosed() {
        val held = active ?: return
        if (!open) return
        open = false
        val pending = ++ticket
        schedule(GRACE_MS) {
            if (ticket == pending) {
                cache.remove(held)
                active = null
            }
        }
    }

    fun onTrim(visible: Set<MemoryCache.Key>) {
        val viewer = active.takeIf { open }
        for (key in cache.keys.toList()) {
            if (key != viewer && key !in visible) cache.remove(key)
        }
        if (!open) {
            ticket++
            active = null
        }
    }

    private companion object {
        const val START = 0L
        const val GRACE_MS = 1000L
    }
}
