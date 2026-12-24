package studio.media.image

import coil3.memory.MemoryCache

/** Main-thread handles into the one Coil cache. Identical visible images share a single entry. */
internal class PackImageRetention(
    private val memory: () -> MemoryCache?,
    private val schedule: (Long, () -> Unit) -> Unit,
) {
    private class Entry {
        var displayed = NONE
        var viewers = NONE
        var expiry: Any? = null
        var expired = false
    }

    private val entries = mutableMapOf<MemoryCache.Key, Entry>()

    fun track(
        key: MemoryCache.Key,
        viewer: Boolean,
    ): AutoCloseable {
        val entry = entries.getOrPut(key, ::Entry)
        entry.displayed++
        if (viewer) {
            entry.viewers++
            entry.expiry = null
            entry.expired = false
        }
        var live = true
        return AutoCloseable {
            if (live) {
                live = false
                release(key, entry, viewer)
            }
        }
    }

    private fun release(
        key: MemoryCache.Key,
        entry: Entry,
        viewer: Boolean,
    ) {
        if (entries[key] !== entry) return
        entry.displayed--
        if (viewer && --entry.viewers == NONE) {
            val token = Any()
            entry.expiry = token
            schedule(GRACE_MS) {
                if (entry.expiry === token) {
                    entry.expired = true
                    entry.expiry = null
                    retire(key, entry)
                }
            }
        }
        retire(key, entry)
    }

    private fun retire(
        key: MemoryCache.Key,
        entry: Entry,
    ) {
        if (entry.displayed != NONE || entry.expiry != null || entries[key] !== entry) return
        entries.remove(key)
        if (entry.expired) memory()?.remove(key)
    }

    fun visible(key: MemoryCache.Key): Boolean = (entries[key]?.displayed ?: NONE) > NONE

    fun onTrim() {
        entries.values.removeAll { it.displayed == NONE }
        val cache = memory() ?: return
        for (key in cache.keys.toList()) {
            if (!visible(key)) cache.remove(key)
        }
    }

    fun detach() {
        entries.clear()
    }

    private companion object {
        const val NONE = 0
        const val GRACE_MS = 1000L
    }
}
