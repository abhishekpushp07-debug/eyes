package studio.app

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.SystemClock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import studio.app.book3.PanelHost
import studio.engine.director.TimePolicy
import studio.engine.save.AtomicStore
import studio.engine.session.FileSpace
import studio.engine.session.Loader
import studio.engine.session.PackSource
import studio.engine.session.TitleSession
import studio.engine.session.cached
import studio.engine.session.trimCache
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
import studio.platform.PlatformNotifications
import studio.platform.SettingsStore
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.Plugins
import java.io.File
import java.lang.ref.WeakReference
import kotlin.coroutines.ContinuationInterceptor

internal interface GraphPorts {
    val dispatchers: AppDispatchers
    val clock: WallClock
    val debug: Boolean

    fun source(): PackSource

    /** Does nothing in a build that is not sealed for invited players. */
    fun panel(packs: PackSource): PanelHost? = null

    fun files(id: TitleId): FileSpace

    /** Where the opened sounds of an evening may lie. Android makes that folder when somebody asks for its name. */
    fun sounds(): File

    suspend fun settings(): SettingsStore

    suspend fun bindReminders(
        title: TitleId,
        session: TitleSession,
    ) {
        PlatformNotifications().bind(title, session, clock, "Reminder")
    }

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
    val panel: PanelHost? by lazy { ports.panel(packs) }
    val catalog: LibraryCatalog by lazy { LibraryCatalog(packs, ::store, dispatchers.io) }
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

    /** The folder of one evening, found on a thread that may wait. */
    suspend fun sounds(): SoundFolder = withContext(dispatchers.io) { SoundFolder(ports.sounds()) }

    suspend fun loadSettings(): SettingsStore =
        opening.withLock {
            current ?: withContext(dispatchers.io) { ports.settings() }.also { current = it }
        }

    fun session(title: TitleId): SessionFactory =
        SessionFactory { scope, installed ->
            val io = requireNotNull(dispatchers.io[ContinuationInterceptor] as? CoroutineDispatcher)
            val source = cache.source(packs, installed, scope, dispatchers)
            Loader(
                scope = scope,
                source = source,
                stores = ::store,
                clock = clock,
                io = io,
                dispatcher = dispatchers.default[ContinuationInterceptor] as? CoroutineDispatcher,
                autoSend = loadSettings().state.value.autoSend,
                debug = ports.debug,
            ).open(title).also { opened ->
                val session = opened.getOrNull()
                // Its clocks start with the phone on the screen, which knows how much time the player wants.
                session?.setTimePolicy(TimePolicy.Untimed)
                if (session != null) scope.launch { ports.bindReminders(title, session) }
            }
        }
}

internal fun interface SessionFactory {
    suspend fun open(
        scope: CoroutineScope,
        installed: TitlePack,
    ): Outcome<TitleSession>
}

/** A new session takes a fresh index. The graph does not retain a closed session's decoded episodes. */
internal class EpisodeCache(
    private val selected: (EpisodeKey) -> Unit = {},
) {
    @Volatile private var active: WeakReference<PackSource>? = null

    /** Bind only the pack which the active loader verified for this installation. */
    suspend fun find(
        key: EpisodeKey,
        title: TitlePack,
    ): EpisodePack? {
        val source = active?.get() ?: return null
        if (source.title(key.title).getOrNull() !== title) return null
        return source.episode(key).getOrNull()?.takeIf { active?.get() === source }
    }

    fun trim() {
        active?.get()?.trimCache()
    }

    suspend fun source(
        delegate: PackSource,
        installed: TitlePack,
        scope: CoroutineScope,
        dispatchers: AppDispatchers,
    ): PackSource {
        val source =
            object : PackSource by delegate {
                override suspend fun title(id: TitleId): Outcome<TitlePack> =
                    if (id == installed.manifest.id) Outcome.Ok(installed) else delegate.title(id)
            }
        val assets = delegate as? AssetPackSource
        val hashes = assets?.digests(installed.manifest.id)?.getOrNull().orEmpty()
        val cached =
            source.cached(scope, dispatchers, hashes, selected) { key, hash ->
                checkNotNull(assets).episode(key, hash)
            }
        active = WeakReference(cached)
        return cached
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

    override fun panel(packs: PackSource): PanelHost? = PanelHost.of(context, packs, dispatchers)

    override fun files(id: TitleId): FileSpace = AndroidFileSpace(context, id)

    override fun sounds(): File = context.cacheDir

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
