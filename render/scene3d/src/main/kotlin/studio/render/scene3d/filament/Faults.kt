package studio.render.scene3d.filament

internal enum class SceneFault(
    val processWide: Boolean = false,
) {
    GLES(true),
    NATIVE_LOAD(true),
    ENGINE(true),
    SURFACE_TIMEOUT,
    MODEL,
    EXTENSION,
    TEXTURE_BUDGET,
    RESOURCE,
    FIRST_FRAME_TIMEOUT,
    CRITICAL_MEMORY,
}

internal interface FaultSink {
    fun detachSurface()

    fun releaseViewer()

    fun disableEngine()

    fun failed(reason: SceneFault)

    fun showStills()

    fun log(reason: SceneFault)
}

/** Terminal, one-shot boundary for a viewer. Deadlines run on the host clock even when no frames arrive. */
internal class Faults(
    openedAtMs: Long,
    private val sink: FaultSink,
) {
    private var firstFrameBy: Long? = openedAtMs + FIRST_FRAME_MS
    private var restoreBy: Long? = null
    var failure: SceneFault? = null
        private set

    val deadline: Long?
        get() {
            val first = firstFrameBy ?: return restoreBy
            return minOf(first, restoreBy ?: first)
        }

    fun surfaceLost(nowMs: Long) {
        if (failure == null && restoreBy == null) restoreBy = nowMs + LOST_MS
    }

    fun surfaceRestored(nowMs: Long) {
        checkDeadline(nowMs)
        restoreBy = null
    }

    fun presented(nowMs: Long) {
        checkDeadline(nowMs)
        firstFrameBy = null
    }

    fun checkDeadline(nowMs: Long) {
        val due = deadline ?: return
        if (nowMs >= due) {
            fail(if (due == restoreBy) SceneFault.SURFACE_TIMEOUT else SceneFault.FIRST_FRAME_TIMEOUT)
        }
    }

    fun guard(
        category: SceneFault,
        block: () -> Unit,
    ) {
        if (failure != null) return
        try {
            block()
        } catch (_: LinkageError) {
            fail(SceneFault.NATIVE_LOAD)
        } catch (_: Exception) {
            fail(category)
        }
    }

    /** Retire an unsafe engine even when an earlier model fault owns the terminal event. */
    fun teardownFailed() {
        val original = failure
        if (original == null) {
            fail(SceneFault.ENGINE)
        } else if (!original.processWide) {
            safely { sink.disableEngine() }
        }
    }

    fun fail(reason: SceneFault) {
        if (failure != null) return
        failure = reason
        firstFrameBy = null
        restoreBy = null
        // Complete independent cleanup and notifications even if one native handle is already invalid.
        safely { sink.detachSurface() }
        safely { sink.releaseViewer() }
        if (reason.processWide) safely { sink.disableEngine() }
        safely { sink.failed(reason) }
        safely { sink.showStills() }
        safely { sink.log(reason) }
    }

    private inline fun safely(action: () -> Unit) {
        try {
            action()
        } catch (_: LinkageError) {
            // Preserve the first error and keep the fallback available without native calls.
        } catch (_: Exception) {
            // A broken callback must not prevent later cleanup and stills delivery.
        }
    }

    private companion object {
        const val FIRST_FRAME_MS = 4_000L
        const val LOST_MS = 2_000L
    }
}
