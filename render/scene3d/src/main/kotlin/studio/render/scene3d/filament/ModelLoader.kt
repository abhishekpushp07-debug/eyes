package studio.render.scene3d.filament

import java.util.concurrent.Executor
import java.util.concurrent.FutureTask

/** Only read runs off the renderer thread. Destroy also cancels any outstanding resource loads. */
internal interface ModelDriver<Id : Any, A : Any> {
    val failure: SceneFault get() = SceneFault.MODEL

    fun read(id: Id): ByteArray

    fun create(bytes: ByteArray): A

    fun startResources(asset: A)

    fun updateResources(asset: A): Float

    fun publishAndFrame(asset: A)

    fun destroy(asset: A)
}

internal sealed interface LoadState<out Id> {
    data class Loading<Id>(
        val id: Id,
        val progress: Float,
    ) : LoadState<Id>

    data class Ready<Id>(
        val id: Id,
    ) : LoadState<Id>

    data class Failed<Id>(
        val id: Id,
        val reason: SceneFault = SceneFault.MODEL,
    ) : LoadState<Id>
}

/**
 * One slot per viewer. Supply a serial IO queue and the renderer thread executor.
 * Call load, pump and close on the owner thread. Publish states through a thread-safe
 * sink. If that thread stops accepting work, only its terminal failure is sent from IO.
 */
internal class ModelLoader<Id : Any, A : Any>(
    private val io: Executor,
    private val main: Executor,
    private val driver: ModelDriver<Id, A>,
    private val requestFrame: () -> Unit,
    private val onState: (LoadState<Id>) -> Unit,
) : AutoCloseable {
    private enum class Stage { READING, CREATING, STARTING, PUMPING, PUBLISHING, READY }

    private inner class Request(
        val id: Id,
    ) {
        var bytes: ByteArray? = null
        var asset: A? = null
        var read: FutureTask<Unit>? = null
        var stage = Stage.READING
        var progress = NOT_STARTED
    }

    private var current: Request? = null
    private var pending: Id? = null
    private var closed = false
    private var busy = false
    private var reporting = false
    var teardownFailed = false
        private set

    @Synchronized
    fun load(id: Id) {
        if (closed) return
        pending = id
        drain()
    }

    @Synchronized
    override fun close() {
        closed = true
        pending = null
        // An observer can release the native provider as soon as close returns.
        if (reporting) busy = false
        drain()
    }

    // A native callback can request close or replacement. Defer destruction until
    // the in-flight call returns, then discard its result before the next load.
    private fun drain() {
        if (busy) return
        busy = true
        try {
            while (closed || pending != null) {
                val old = current
                if (old != null && !dispose(old)) {
                    onState(LoadState.Failed(old.id))
                    return
                }
                if (closed) return
                val id = pending ?: return
                pending = null
                start(id)
            }
        } finally {
            busy = false
        }
    }

    private fun active(request: Request): Boolean = !closed && pending == null && current === request

    private fun start(id: Id) {
        val next = Request(id)
        current = next
        val read = FutureTask<Unit> { readAndPost(next) }
        next.read = read
        guard(next) {
            onState(LoadState.Loading(id, NOT_STARTED))
            if (active(next)) io.execute(read)
        }
    }

    private fun readAndPost(request: Request) {
        var failure: SceneFault? = null
        val bytes =
            try {
                driver.read(request.id)
            } catch (_: Exception) {
                null
            } catch (_: LinkageError) {
                failure = SceneFault.NATIVE_LOAD
                null
            }
        try {
            main.execute { receive(request, bytes, failure) }
        } catch (_: Exception) {
            rejected(request, failure ?: SceneFault.MODEL)
        } catch (_: LinkageError) {
            rejected(request, SceneFault.NATIVE_LOAD)
        }
    }

    @Synchronized
    private fun rejected(
        request: Request,
        reason: SceneFault,
    ) {
        if (!active(request) || request.stage != Stage.READING) return
        closed = true
        current = null
        request.read = null
        onState(LoadState.Failed(request.id, reason))
    }

    @Synchronized
    private fun receive(
        request: Request,
        bytes: ByteArray?,
        failure: SceneFault?,
    ) {
        if (!active(request)) return
        request.read = null
        if (bytes == null || bytes.isEmpty()) {
            fail(request, failure ?: driver.failure)
            return
        }
        request.bytes = bytes
        guard(request) { advance(request, Stage.CREATING, BYTES_READY) }
    }

    /** Publication happens inside a frame. Draw it now without requesting a second frame. */
    @Synchronized
    fun pump(): Boolean {
        val request = current
        if (request == null || busy || !active(request)) return false
        if (request.stage == Stage.READY) return true
        busy = true
        try {
            guard(request) { step(request) }
        } finally {
            busy = false
            drain()
        }
        return active(request) && request.stage == Stage.READY
    }

    private fun step(request: Request) {
        when (request.stage) {
            Stage.READING, Stage.READY -> {
                return
            }

            Stage.CREATING -> {
                request.asset = driver.create(checkNotNull(request.bytes))
                request.bytes = null
                advance(request, Stage.STARTING, ASSET_CREATED)
            }

            Stage.STARTING -> {
                driver.startResources(checkNotNull(request.asset))
                advance(request, Stage.PUMPING, RESOURCES_STARTED)
            }

            Stage.PUMPING -> {
                val progress = driver.updateResources(checkNotNull(request.asset))
                if (!active(request)) return
                check(progress in NOT_STARTED..COMPLETE)
                val stage = if (progress == COMPLETE) Stage.PUBLISHING else Stage.PUMPING
                advance(request, stage, RESOURCES_STARTED + RESOURCE_SHARE * progress)
            }

            Stage.PUBLISHING -> {
                driver.publishAndFrame(checkNotNull(request.asset))
                if (!active(request)) return
                request.stage = Stage.READY
                report(LoadState.Ready(request.id))
            }
        }
    }

    private fun advance(
        request: Request,
        stage: Stage,
        progress: Float,
    ) {
        if (!active(request)) return
        request.stage = stage
        if (progress > request.progress) {
            request.progress = progress
            report(LoadState.Loading(request.id, progress))
        }
        if (active(request)) requestFrame()
    }

    private fun report(state: LoadState<Id>) {
        reporting = true
        try {
            onState(state)
        } finally {
            reporting = false
        }
    }

    private inline fun guard(
        request: Request,
        action: () -> Unit,
    ) {
        try {
            action()
        } catch (_: Exception) {
            fail(request, driver.failure)
        } catch (_: LinkageError) {
            fail(request, SceneFault.NATIVE_LOAD)
        }
    }

    private fun fail(
        request: Request,
        reason: SceneFault,
    ) {
        if (reason.processWide && current === request) {
            closed = true
            pending = null
        } else if (!active(request)) {
            return
        }
        dispose(request)
        if (pending == null) onState(LoadState.Failed(request.id, reason))
    }

    private fun dispose(request: Request): Boolean {
        current = null
        request.read?.cancel(true)
        request.bytes = null
        val asset = request.asset ?: return true
        request.asset = null
        // Never attempt another upload after a failed native teardown.
        try {
            driver.destroy(asset)
            return true
        } catch (_: Exception) {
            teardownFailed = true
        } catch (_: LinkageError) {
            teardownFailed = true
        }
        closed = true
        pending = null
        return false
    }

    private companion object {
        const val NOT_STARTED = 0f
        const val BYTES_READY = 0.1f
        const val ASSET_CREATED = 0.2f
        const val RESOURCES_STARTED = 0.25f
        const val RESOURCE_SHARE = 0.7f
        const val COMPLETE = 1f
    }
}
