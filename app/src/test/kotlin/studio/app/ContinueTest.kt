package studio.app

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import studio.engine.session.PackSource
import studio.engine.session.SessionStatus
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.EpisodeId
import studio.kernel.Outcome
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.EpisodeRef
import studio.script.model.SeasonDef
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.PackHeader
import studio.script.model.pack.TitlePack
import studio.testkit.TestDispatchers
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class ContinueTest {
    @Test
    fun launchRestoresOnlyPlayAdvancesAndFailuresReleaseTheWriter() =
        runTest {
            val source = TwoEndings()
            val fixture = TestGraph(TestDispatchers(testScheduler), source)
            val holder = SessionHolder(fixture.graph, this)

            suspend fun ending(advance: Boolean): Int {
                val session = assertIs<BootResult.Ready>(holder.open(source.id, advance)).session
                val state = session.state.first { it.status == SessionStatus.EPISODE_ENDED }
                assertTrue(session.flush())
                holder.close()
                return state.episode.episode
            }

            try {
                holder.start()
                assertEquals(FIRST, ending(true))
                assertEquals(FIRST, ending(false))
                source.next = { unavailable() }
                assertIs<BootResult.Failure>(holder.open(source.id, advance = true))
                assertEquals(FIRST, ending(false))
                source.next = { awaitCancellation() }
                assertIs<BootResult.Failure>(holder.open(source.id, advance = true))
                assertEquals(FIRST, ending(false))
                source.next = { source.lock(SECOND) }
                assertEquals(SECOND, ending(true))
                assertEquals(SECOND, ending(true))
                assertEquals(
                    SECOND,
                    fixture.graph
                        .store(source.id)
                        .load()
                        .getOrNull()
                        ?.season
                        ?.results
                        ?.size,
                )
            } finally {
                holder.close()
            }
        }
}

private class TwoEndings : PackSource {
    val id = TitleId("continue-test")
    private val season = SeasonId("s1")
    private val api = EngineApi.CURRENT
    private val episodes = listOf(FIRST, SECOND).map { EpisodeRef(EpisodeId("e$it"), it, "e$it.txt") }
    private val definition = SeasonDef(season, "Test", episodes)
    private val pack =
        TitlePack(
            TitleManifest(id, "Test", FIRST, api, seasons = listOf(definition)),
            Cast(listOf(Contact(ContactId("me"), "Me", kind = ContactKind.ME))),
            emptyMap(),
            CatalogEntry(id, "Test", FIRST, "", null, emptyList(), api),
            emptyMap(),
            emptyMap(),
            false,
        )

    var next: suspend () -> Outcome<EpisodePack> = { unavailable() }

    fun lock(number: Int): Outcome<EpisodePack> {
        val header = PackHeader(id, season, number, "Test", StoryDate(YEAR, FIRST, number), "")
        return Outcome.Ok(EpisodePack(header, listOf(Op.Lock("Done", true))))
    }

    override suspend fun titles() = listOf(id)

    override suspend fun title(id: TitleId) = Outcome.Ok(pack)

    override suspend fun episode(key: EpisodeKey) = if (key.episode == FIRST) lock(FIRST) else next()

    override fun openAsset(
        title: TitleId,
        asset: AssetId,
    ) = unavailable()

    private companion object {
        const val YEAR = 2026
    }
}

private const val FIRST = 1
private const val SECOND = 2
