package studio.platform.dev

import java.io.IOException

/** One serialized debug owner per title. Select a live, independently pinned generation before folder IO. */
internal class DevPacks(
    private val selected: () -> Snapshot?,
    private val read: (String) -> ByteArray?,
    private val accepts: (Snapshot, String) -> Boolean,
    private val report: (Long, String) -> Unit,
) {
    class Snapshot(val generation: Long, files: Map<String, ByteArray>) {
        private val bytes = files.mapValues { it.value.copyOf() }
        val names get() = bytes.keys.toList()
        fun file(name: String) = bytes.getValue(name).copyOf()

        init {
            require(generation > 0 && "index.json" in bytes && "title.pack" in bytes)
            require(bytes.keys.all { it == "index.json" || it == "title.pack" || episode.matches(it) })
        }

        fun matches(name: String, actual: ByteArray?) = bytes.getValue(name).contentEquals(actual)

        private companion object {
            val episode = Regex("[a-z0-9]+(?:-[a-z0-9]+)*/e(?:0[1-9]|[1-9][0-9]+)\\.pack")
        }
    }

    /** The serialized folder owner calls install once per installation, never per marker notification. */
    class Installation {
        var current: Snapshot? = null
            private set

        fun evict() {
            current = null
        }

        fun install(generation: Long, files: Map<String, ByteArray>) {
            evict()
            current = Snapshot(generation, files)
        }
    }

    private var seen = 0L

    // A missing selection reply says nothing about any file. Never poll it again in the IO handler.
    private fun selection(): Snapshot? = try {
        selected()
    } catch (_: IOException) {
        null
    }

    // The adapter checks the complete index and every pack against these immutable bytes.
    fun changed(name: String): Snapshot? {
        if (name != "generation") return null
        val pin = selection() ?: return null
        if (pin.generation <= seen) return null
        val expected = pin.generation.toString().encodeToByteArray()
        fun markerMatches(): Boolean {
            val marker = read(name)
            // Even an absent or wrong marker may have yielded to a selector change.
            return selection() === pin && expected.contentEquals(marker)
        }
        var path = name
        val failed = try {
            if (!markerMatches()) return null
            val files = pin.names
            val bad = files.firstOrNull {
                path = it
                val matches = pin.matches(it, read(it))
                if (selection() !== pin) return null
                !matches
            } ?: files.firstOrNull {
                path = it
                val accepted = accepts(pin, it)
                if (selection() !== pin) return null
                !accepted
            }
            path = name
            if (!markerMatches()) return null
            bad
        } catch (_: IOException) {
            if (selection() === pin) report(pin.generation, path)
            return null
        }
        seen = pin.generation
        if (failed == null) return pin
        report(seen, failed)
        return null
    }
}
