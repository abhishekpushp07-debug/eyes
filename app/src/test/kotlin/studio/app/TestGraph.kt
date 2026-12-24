package studio.app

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
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack
import studio.testkit.FakeWallClock
import studio.testkit.Fixtures
import java.io.InputStream
import java.util.concurrent.atomic.AtomicInteger

internal class TestGraph(
    override val dispatchers: AppDispatchers,
    val library: PackSource,
    private val onFile: () -> Unit = {},
) : GraphPorts {
    override val clock = FakeWallClock()
    override val debug = true
    val accesses = AtomicInteger()
    val sources = AtomicInteger()
    val graph = AppGraph(this)

    override fun source(): PackSource {
        onFile()
        accesses.incrementAndGet()
        sources.incrementAndGet()
        return library
    }

    override fun log(
        level: Level,
        tag: String,
        name: String,
    ) = Unit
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
