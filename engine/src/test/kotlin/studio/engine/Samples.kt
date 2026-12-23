package studio.engine

import studio.script.model.ir.EpisodePack
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures

private const val EPISODE_DIGITS = 2
private val samples = mutableMapOf<Pair<String, Int>, Pair<TitlePack, EpisodePack>>()

/** The Gradle task compiles these once, including bindings, before the test worker starts. */
internal fun sample(
    title: String = "mini",
    episode: Int = 1,
): Pair<TitlePack, EpisodePack> =
    synchronized(samples) {
        samples.getOrPut(title to episode) {
            val root = "build/titles/$title"
            val name = episode.toString().padStart(EPISODE_DIGITS, '0')
            val catalog = checkNotNull(TitlePack.decode(Fixtures.bytes("$root/title.pack")).getOrNull())
            val pack = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$root/s1/e$name.pack")).getOrNull())
            catalog to pack
        }
    }

internal val referenceId: String by lazy {
    Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
}
