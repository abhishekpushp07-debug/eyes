package studio.render.scene3d.filament

private const val EMPTY_COUNT = 0
private const val EMPTY_BYTES = 0L
private const val UNUSED = 0

internal data class Resources(
    val assets: Int = EMPTY_COUNT,
    val textures: Int = EMPTY_COUNT,
    val materials: Int = EMPTY_COUNT,
    val entities: Int = EMPTY_COUNT,
    val textureBytes: Long = EMPTY_BYTES,
) {
    init {
        require(
            assets >= EMPTY_COUNT && textures >= EMPTY_COUNT && materials >= EMPTY_COUNT &&
                entities >= EMPTY_COUNT && textureBytes >= EMPTY_BYTES,
        )
    }

    operator fun plus(other: Resources): Resources =
        Resources(
            Math.addExact(assets, other.assets),
            Math.addExact(textures, other.textures),
            Math.addExact(materials, other.materials),
            Math.addExact(entities, other.entities),
            Math.addExact(textureBytes, other.textureBytes),
        )

    operator fun minus(other: Resources): Resources =
        Resources(
            assets - other.assets,
            textures - other.textures,
            materials - other.materials,
            entities - other.entities,
            textureBytes - other.textureBytes,
        )
}

/**
 * Render-thread ownership of accounted resources. A failed destroy must remain visible
 * in the totals. The engine's idle-release path calls releaseIdle before teardown.
 */
internal class Accounting {
    private class Rig(
        val resources: Resources,
        val release: () -> Unit,
        var users: Int = UNUSED,
        var releasing: Boolean = false,
    )

    private val rigs = mutableMapOf<String, Rig>()
    private val viewers = mutableSetOf<Viewer>()
    private var critical = false
    private var inSafePoint = false
    private var needsFallback = false
    var live = Resources()
        private set

    inner class Viewer internal constructor(
        private val rigId: String?,
        private val resources: Resources,
        private val release: () -> Unit,
    ) : AutoCloseable {
        private var closing = false

        override fun close() {
            if (closing || this !in viewers) return
            closing = true
            try {
                release()
                viewers.remove(this)
                rigId?.let(rigs::getValue)?.let { it.users-- }
                live -= resources
            } finally {
                closing = false
            }
        }
    }

    fun cacheRig(
        id: String,
        resources: Resources,
        release: () -> Unit,
    ) {
        check(!critical && id !in rigs)
        live += resources
        rigs[id] = Rig(resources, release)
    }

    /** What brings its own light with it has no rig. */
    fun track(
        rigId: String?,
        resources: Resources,
        release: () -> Unit,
    ): Viewer {
        val rig = rigId?.let(rigs::getValue)
        check(!critical && rig?.releasing != true)
        live += resources
        rig?.let { it.users++ }
        return Viewer(rigId, resources, release).also { viewers += it }
    }

    fun trimLow(): Boolean {
        var clean = true
        for ((id, rig) in rigs.toMap()) {
            if (rig.users != UNUSED || rig.releasing || rigs[id] !== rig) continue
            rig.releasing = true
            if (attempt(rig.release)) {
                live -= rig.resources
                rigs.remove(id)
            } else {
                rig.releasing = false
                clean = false
            }
        }
        return clean
    }

    fun trimCritical() {
        if (critical) return
        critical = true
        needsFallback = viewers.isNotEmpty()
    }

    /** A failed handle stays accounted. Retry only unfinished work at a later safe point. */
    fun safePoint(
        fallback: () -> Unit,
        releaseEngine: () -> Unit,
    ): Boolean {
        if (!critical) return true
        if (inSafePoint) return false
        inSafePoint = true
        try {
            if (needsFallback) needsFallback = !attempt(fallback)
            for (viewer in viewers.toList()) attempt { viewer.close() }
            trimLow()
            if (viewers.isNotEmpty() || rigs.isNotEmpty() || needsFallback) return false
            critical = !attempt(releaseEngine)
            return !critical
        } finally {
            inSafePoint = false
        }
    }

    fun releaseIdle(releaseEngine: () -> Unit): Boolean {
        if (critical || viewers.isNotEmpty()) return false
        if (!trimLow() || rigs.isNotEmpty()) return false
        return attempt(releaseEngine)
    }

    private inline fun attempt(release: () -> Unit): Boolean =
        try {
            release()
            true
        } catch (_: Exception) {
            false
        } catch (_: LinkageError) {
            false
        }
}
