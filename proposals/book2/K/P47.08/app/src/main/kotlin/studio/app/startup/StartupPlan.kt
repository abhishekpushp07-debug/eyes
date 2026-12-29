package studio.app.startup

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** One cold boot. The main dispatcher also serializes competing calls to boot. */
internal class StartupPlan(
    private val main: CoroutineDispatcher,
    private val worker: CoroutineDispatcher,
    private val debug: Boolean,
) {
    enum class Access { DISK_READ, DISK_WRITE, NETWORK }

    interface Host {
        fun monitorMainThread(onAccess: (Access) -> Nothing): AutoCloseable
        suspend fun readSettings()
        suspend fun probeTier()
        fun armCrashGuard()
        fun initializeStore()
        suspend fun awaitFirstFrame()
        fun queryPurchases()
        fun startDelivery()
        fun loadConfiguration()
        fun startSync()
        fun readExitHistory()
        fun installProfile()
    }

    private var started = false

    suspend fun boot(host: Host) = withContext(main) {
        check(!started) { "Cold boot already started" }
        started = true
        val guard = if (debug) host.monitorMainThread { error("Pre-frame main access: $it") } else null
        try {
            withContext(worker) {
                host.readSettings()
                host.probeTier()
            }
            host.armCrashGuard()
            host.initializeStore()
            host.awaitFirstFrame()
        } finally {
            guard?.close()
        }

        // Dispatch starts only. A slow service response must not delay the next launch.
        withContext(worker) {
            ensureActive()
            host.queryPurchases()
            host.startDelivery()
            host.loadConfiguration()
            host.startSync()
            host.readExitHistory()
            host.installProfile()
        }
    }
}
