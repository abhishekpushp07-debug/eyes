package studio.app

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler
import studio.engine.session.FileSpace
import studio.engine.session.PackSource
import studio.engine.world.EpisodeKey
import studio.kernel.AppDispatchers
import studio.kernel.AssetId
import studio.kernel.Level
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.TitleId
import studio.kernel.WallClock
import studio.platform.SettingsStore
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack
import studio.testkit.FakeWallClock
import studio.testkit.Fixtures
import studio.testkit.TestDispatchers
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/** Only the Android storage boundary is replaced. Loader, slot codec, settings and director are real. */
internal class TestGraph(
    override val dispatchers: AppDispatchers,
    val library: PackSource,
    override val clock: WallClock = FakeWallClock(),
    private val onFile: () -> Unit = {},
) : GraphPorts {
    constructor(
        tasks: TestDispatchers,
        packs: PackSource,
    ) : this(tasks.dispatchers, packs, SchedulerClock(tasks.scheduler))

    override val debug = true
    val accesses = AtomicInteger()
    val sources = AtomicInteger()
    var diskFull = false
    private val slots = ConcurrentHashMap<TitleId, FileSpace>()
    private val global = MemorySpace(::record)
    val graph = AppGraph(this)

    private fun record() {
        onFile()
        accesses.incrementAndGet()
    }

    override fun source(): PackSource {
        sources.incrementAndGet()
        return library
    }

    override fun files(id: TitleId): FileSpace = slots.computeIfAbsent(id) { MemorySpace(::record) { diskFull } }

    override fun sounds(): File = Files.createTempDirectory("sounds-").toFile()

    override suspend fun settings(): SettingsStore = SettingsStore.open(global, dispatchers.io)

    override fun log(
        level: Level,
        tag: String,
        name: String,
    ) = Unit
}

/** A deferred autosave must see the same elapsed milliseconds as the coroutine waiting for it. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class SchedulerClock(
    private val scheduler: TestCoroutineScheduler,
) : WallClock {
    override fun monotonicMs(): Long = scheduler.currentTime

    override fun epochMs(): Long = scheduler.currentTime
}

internal class MemorySpace(
    private val access: () -> Unit,
    private val full: () -> Boolean = { false },
) : FileSpace {
    private val data = ConcurrentHashMap<String, ByteArray>()

    override fun read(name: String): ByteArray? {
        access()
        return data[name]?.copyOf()
    }

    override fun writeTemp(
        name: String,
        bytes: ByteArray,
    ) {
        access()
        if (full()) throw IOException("No space left")
        data[name] = bytes.copyOf()
    }

    override fun sync(name: String) {
        access()
        check(name in data.keys)
    }

    override fun rename(
        from: String,
        to: String,
    ): Boolean {
        access()
        data[to] = data.remove(from) ?: return false
        return true
    }

    override fun delete(name: String) {
        access()
        data.remove(name)
    }

    override fun list(): PersistentList<String> {
        access()
        return data.keys.sorted().toPersistentList()
    }
}

/** Snapshot genuine compiler output before creating the startup spy. */
internal class TestPacks(
    ids: List<TitleId> = listOf(MINI_ID),
) : PackSource {
    private val raw = ids.associateWith { id -> Fixtures.bytes("build/titles/${id.value}/title.pack") }
    private val titles = raw.mapValues { (id, bytes) -> checkNotNull(PackReader.readTitle(bytes, id).getOrNull()) }
    private val episodes =
        buildMap {
            for ((id, title) in titles) {
                for (season in title.manifest.seasons) {
                    for (episode in season.episodes) {
                        val key = EpisodeKey(id, season.id, episode.number)
                        val number = episode.number.toString().padStart(DIGITS, '0')
                        val bytes = Fixtures.bytes("build/titles/${id.value}/${season.id.value}/e$number.pack")
                        put(key, bytes)
                    }
                }
            }
        }

    fun installed(id: TitleId): TitlePack = titles.getValue(id)

    override suspend fun titles(): List<TitleId> = titles.keys.toList()

    override suspend fun title(id: TitleId): Outcome<TitlePack> =
        raw[id]?.let { PackReader.readTitle(it, id) } ?: unavailable()

    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> {
        val bytes = episodes[key] ?: return unavailable()
        val cast = titles.getValue(key.title).cast
        return PackReader.read(bytes, PackExpectation(key.title, key.season, key.episode, cast))
    }

    override fun openAsset(
        title: TitleId,
        asset: AssetId,
    ): Outcome<InputStream> = unavailable()
}

internal fun unavailable(): Outcome.Err =
    Outcome.Err(listOf(Problem(ProblemCode.ASSET_MISSING, Severity.ERROR, "Asset unavailable")))

internal val MINI_ID = TitleId("mini")

internal fun referenceId(): TitleId =
    TitleId(Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first())

private const val DIGITS = 2
