package studio.app

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.SystemClock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import studio.engine.save.AtomicStore
import studio.engine.session.CatalogLoader
import studio.engine.session.FileSpace
import studio.engine.session.Loader
import studio.engine.session.PackSource
import studio.engine.session.TitleSession
import studio.engine.world.EpisodeKey
import studio.kernel.AppDispatchers
import studio.kernel.Level
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.kernel.WallClock
import studio.logging.Log
import studio.platform.AndroidFileSpace
import studio.platform.AssetPackSource
import studio.platform.CrashGuard
import studio.platform.DeviceInfo
import studio.platform.SettingsStore
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.Plugins
import kotlin.coroutines.ContinuationInterceptor

internal interface GraphPorts {
    val dispatchers: AppDispatchers
    val clock: WallClock
    val debug: Boolean

    fun source(): PackSource

    fun files(id: TitleId): FileSpace

    suspend fun settings(): SettingsStore

    fun log(
        level: Level,
        tag: String,
        name: String,
    )
}

internal class AppGraph(
    private val ports: GraphPorts,
    private val context: Context? = null,
) {
    constructor(context: Context) : this(AndroidPorts(context.applicationContext), context.applicationContext)

    val dispatchers: AppDispatchers get() = ports.dispatchers
    val clock: WallClock get() = ports.clock
    val plugins: Plugins by lazy { PluginWiring.build() }
    val device: DeviceInfo? by lazy { context?.let { DeviceInfo.read(it) } }
    val recovery: Recovery by lazy {
        val guard = context?.let { app -> CrashGuard({ app.filesDir }, clock, BuildConfig.VERSION_NAME) }
        Recovery(guard, ports.debug)
    }
    val cache: EpisodeCache by lazy {
        EpisodeCache { key -> recovery.enter(key.title, key.episode) }
    }
    val packs: PackSource by lazy { ports.source() }
    val catalog: CatalogLoader by lazy { CatalogLoader(packs, ::store, dispatchers.io) }
    private val opening = Mutex()

    /** Main-thread lifecycle callbacks share the outgoing writer across activity recreation. */
    var closingHost: Job? = null

    @Volatile private var current: SettingsStore? = null
    val settings: SettingsStore get() = checkNotNull(current) { "Settings are still loading" }

    private val logging by lazy {
        Log.sink = ports::log
        recovery.install()
        Unit
    }

    fun installLogging() = logging

    fun store(id: TitleId): AtomicStore = AtomicStore(ports.files(id))

    suspend fun loadSettings(): SettingsStore =
        opening.withLock {
            current ?: withContext(dispatchers.io) { ports.settings() }.also { current = it }
        }

    fun session(title: TitleId): SessionFactory =
        SessionFactory { scope, installed ->
            val io = requireNotNull(dispatchers.io[ContinuationInterceptor] as? CoroutineDispatcher)
            val source = cache.source(packs, installed)
            Loader(
                scope = scope,
                source = source,
                stores = ::store,
                clock = clock,
                io = io,
                dispatcher = dispatchers.default[ContinuationInterceptor] as? CoroutineDispatcher,
                autoSend = loadSettings().state.value.autoSend,
                debug = ports.debug,
            ).open(title)
        }
}

internal fun interface SessionFactory {
    suspend fun open(
        scope: CoroutineScope,
        installed: TitlePack,
    ): Outcome<TitleSession>
}

/** Share the verified title between boot and replay. Invalidate decoded episodes when the installed pack changes. */
internal class EpisodeCache(
    private val selected: (EpisodeKey) -> Unit = {},
) {
    private data class Entry(
        val key: EpisodeKey,
        val hash: String,
        val pack: EpisodePack,
    )

    @Volatile private var current: Entry? = null

    /** Bind only the pack which the active loader verified for this installation. */
    fun find(
        key: EpisodeKey,
        title: TitlePack,
    ): EpisodePack? = current?.takeIf { it.key == key && it.hash == title.contentHash }?.pack

    fun sounds(title: TitlePack): kotlinx.serialization.json.JsonObject? {
        val entry = current ?: return null
        if (entry.key.title != title.manifest.id || entry.hash != title.contentHash) return null
        return entry.pack.direction["sounds"]
    }

    fun trim() {
        current = null
    }

    fun source(
        delegate: PackSource,
        installed: TitlePack,
    ): PackSource {
        trim()
        return object : PackSource by delegate {
            override suspend fun title(id: TitleId): Outcome<TitlePack> =
                if (id == installed.manifest.id) Outcome.Ok(installed) else delegate.title(id)

            override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> {
                val hash = installed.contentHash
                val entry = current
                if (hash.isNotEmpty() && entry != null && entry.key == key && entry.hash == hash) {
                    selected(key)
                    return Outcome.Ok(entry.pack)
                }
                return delegate.episode(key).map {
                    current = Entry(key, hash, it)
                    selected(key)
                    it
                }
            }
        }
    }
}

private class AndroidPorts(
    private val context: Context,
) : GraphPorts {
    override val dispatchers by lazy { AppDispatchers(Dispatchers.Main, Dispatchers.Default, Dispatchers.IO) }
    override val debug: Boolean get() = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != NO_FLAGS
    override val clock =
        object : WallClock {
            override fun monotonicMs(): Long = SystemClock.elapsedRealtime()

            override fun epochMs(): Long = System.currentTimeMillis()
        }

    override fun source(): PackSource =
        AssetPackSource(context, dispatchers, release = BuildConfig.BUILD_TYPE == "release")

    override fun files(id: TitleId): FileSpace = AndroidFileSpace(context, id)

    override suspend fun settings(): SettingsStore = SettingsStore.open(context, dispatchers.io)

    override fun log(
        level: Level,
        tag: String,
        name: String,
    ) {
        when (level) {
            Level.DEBUG -> android.util.Log.d(tag, name)
            Level.INFO -> android.util.Log.i(tag, name)
            Level.WARN -> android.util.Log.w(tag, name)
            Level.ERROR -> android.util.Log.e(tag, name)
        }
    }
}

private const val NO_FLAGS = 0
