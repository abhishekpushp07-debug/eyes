package studio.app

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.SystemClock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import studio.engine.session.PackSource
import studio.engine.session.TitleSession
import studio.engine.world.EpisodeKey
import studio.kernel.AppDispatchers
import studio.kernel.Level
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.kernel.WallClock
import studio.logging.Log
import studio.platform.AssetPackSource
import studio.platform.CrashGuard
import studio.platform.DeviceInfo
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.Plugins
import kotlin.coroutines.ContinuationInterceptor

internal interface GraphPorts {
    val dispatchers: AppDispatchers
    val clock: WallClock
    val debug: Boolean

    fun source(): PackSource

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
    private val logging by lazy {
        Log.sink = ports::log
        recovery.install()
        Unit
    }

    fun installLogging() = logging

    fun session(title: TitleId): SessionFactory =
        SessionFactory { scope, installed ->
            val season = installed.manifest.seasons.first()
            val key = EpisodeKey(title, season.id, season.episodes.first().number)
            val source = cache.source(packs, installed)
            withContext(dispatchers.io) {
                source.episode(key).map { pack ->
                    TitleSession(
                        scope = scope,
                        title = installed,
                        pack = pack,
                        clock = clock,
                        dispatcher = dispatchers.default[ContinuationInterceptor] as? CoroutineDispatcher,
                    )
                }
            }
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
