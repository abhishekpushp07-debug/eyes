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
        var violation: IllegalStateException? = null
        val guard = if (debug) host.monitorMainThread { access ->
            // A service may catch the monitor's exception. The first violation still fails this boot.
            val failure = violation ?: IllegalStateException("Pre-frame main access: $access")
            violation = failure
            throw failure
        } else null
        fun checkMain() {
            ensureActive()
            violation?.let { throw it }
        }
        guard.use {
            checkMain()
            withContext(worker) {
                host.readSettings()
                ensureActive()
                host.probeTier()
            }
            checkMain()
            host.armCrashGuard()
            checkMain()
            host.initializeStore()
            checkMain()
            host.awaitFirstFrame()
        }
        checkMain()

        // Each nonblocking launch can synchronously cancel the boot.
        withContext(worker) {
            ensureActive()
            host.queryPurchases()
            ensureActive()
            host.startDelivery()
            ensureActive()
            host.loadConfiguration()
            ensureActive()
            host.startSync()
            ensureActive()
            host.readExitHistory()
            ensureActive()
            host.installProfile()
        }
    }
}
