package studio.engine

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import studio.engine.save.AtomicStore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.session.CatalogLoader
import studio.engine.session.PackSource
import studio.engine.session.Progress
import studio.engine.world.EpisodeKey
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.SaveFormat
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import java.io.InputStream
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class CatalogLoaderTest {
    private val mini = TitleId("mini")
    private val other = TitleId(referenceId)
    private val slots = listOf(mini, other).associateWith { AtomicStore(MemoryFileSpace()) }
    private val packs = TitlesOnly(listOf(mini, other))

    @Test
    fun finishedAndUntouchedTitlesRemainPlayableThroughDamage() =
        runTest {
            val loader = CatalogLoader(packs, slots::getValue, checkNotNull(coroutineContext[ContinuationInterceptor]))
            val (title, pack) = sample()
            val finished = checkNotNull(playFirstRight(pack, World.start(title, pack)).world.result)
            val saved = SaveFile(mini, ONE, SeasonState().record(finished), updatedMs = LAST, playSeconds = PLAYED)
            val store = slots.getValue(mini)
            assertIs<Outcome.Ok<Unit>>(store.save(saved))
            val rows = checkNotNull(loader.load().getOrNull())
            assertEquals(listOf(mini, other), rows.map { it.entry.id })
            assertEquals(
                Progress(finishedEpisodes = ONE, lastPlayedMs = LAST, playSeconds = PLAYED),
                rows.first().progress,
            )
            assertEquals(Progress(), rows.last().progress)
            slots.getValue(other).files.writeTemp(AtomicStore.MAIN, byteArrayOf())
            val recovered = checkNotNull(loader.load().getOrNull())
            assertEquals(rows.first(), recovered.first())
            assertEquals(other, recovered.last().entry.id)
            assertTrue(recovered.last().progress.unreadable)
        }

    @Test
    fun aFuturePrimaryIsUnreadableEvenWithAnOlderPlayableBackup() =
        runTest {
            val loader = CatalogLoader(packs, slots::getValue, checkNotNull(coroutineContext[ContinuationInterceptor]))
            val files = slots.getValue(mini).files
            val saved = SaveFile(mini, ONE, updatedMs = LAST, playSeconds = PLAYED)
            files.writeTemp(AtomicStore.MAIN, SaveCodec.encode(saved.copy(formatVersion = SaveFormat.CURRENT.inc())))
            files.writeTemp(AtomicStore.BACKUP, SaveCodec.encode(saved))
            val rows = checkNotNull(loader.load().getOrNull())
            assertEquals(Progress(unreadable = true), rows.first().progress)
            assertEquals(Progress(), rows.last().progress)
        }

    @Test
    fun theHubReadsOnlyProgressEvenWhenTheJournalCannotBeDecoded() =
        runTest {
            val loader = CatalogLoader(packs, slots::getValue, checkNotNull(coroutineContext[ContinuationInterceptor]))
            val pack = sample().second
            val key = EpisodeKey(mini, pack.header.season, ONE)
            val current = CurrentEpisode(key, pack.header.contentHash, "", opIndex = ONE, totalOps = TWO)
            val saved = SaveFile(mini, ONE, current = current, updatedMs = LAST, playSeconds = PLAYED)
            val json = Json { encodeDefaults = true }
            val value = json.encodeToJsonElement(SaveFile.serializer(), saved).jsonObject
            val skipped = JsonObject(value.getValue("current").jsonObject + ("journal" to JsonPrimitive("invalid")))
            val body = JsonObject(value + ("current" to skipped))
            val envelope = SaveCodec.envelope(SaveFormat.CURRENT, body.toString().encodeToByteArray())
            assertIs<Outcome.Err>(SaveCodec.decode(envelope))
            slots.getValue(mini).files.writeTemp(AtomicStore.BACKUP, envelope)
            val rows = checkNotNull(loader.load().getOrNull())
            assertEquals(Progress(ONE, HALF, lastPlayedMs = LAST, playSeconds = PLAYED), rows.first().progress)
        }

    private class TitlesOnly(
        private val ids: List<TitleId>,
    ) : PackSource {
        override suspend fun titles(): List<TitleId> = ids

        override suspend fun title(id: TitleId): Outcome<TitlePack> =
            TitlePack.decode(Fixtures.bytes("build/titles/${id.value}/title.pack"))

        override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> = error("Episode read by hub")

        override fun openAsset(
            title: TitleId,
            asset: AssetId,
        ): Outcome<InputStream> = error("Media read by hub")
    }

    private companion object {
        const val ONE = 1
        const val TWO = 2
        const val HALF = 0.5
        const val LAST = 20_000L
        const val PLAYED = 15L
    }
}
