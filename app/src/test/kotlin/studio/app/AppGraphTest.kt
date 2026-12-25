package studio.app

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.kernel.ProblemCode
import studio.kernel.TitleId
import studio.testkit.TestDispatchers
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class AppGraphTest {
    @Test
    fun cueSetsKeepExplicitSilenceAndIgnoreInvalidTables() {
        val data = "open=ui.card\nunlock=\n".byteInputStream()
        assertEquals(mapOf("open" to "ui.card", "unlock" to ""), data.cueTable())
        assertTrue("home=\\uXYZ".byteInputStream().cueTable().isEmpty())
        assertTrue(ByteArray(OVERSIZE).inputStream().cueTable().isEmpty())
    }

    @Test
    fun unverifiedSourceCannotOpenAVoiceFromAnotherEdition() {
        val hash = ContentHash("a".repeat(HASH_LENGTH))
        val result = TestPacks().openVerifiedMedia(MINI_ID, AssetId("clip"), hash)
        assertEquals(ProblemCode.ASSET_MISSING, result.problemsOrEmpty().single().code)
    }

    @Test
    fun mountedPhoneSharesTheActivePackAndRejectsAReplacedInstallation() =
        runTest {
            val cache = EpisodeCache()
            val packs = TestPacks()
            val title = packs.installed(MINI_ID)
            val season = title.manifest.seasons.first()
            val key = EpisodeKey(MINI_ID, season.id, season.episodes.first().number)
            val dispatchers = TestDispatchers(testScheduler).dispatchers
            val source = cache.source(packs, title, backgroundScope, dispatchers)
            val verified = checkNotNull(source.episode(key).getOrNull())
            assertSame(verified, cache.find(key, title))
            val replacement = checkNotNull(packs.title(MINI_ID).getOrNull())
            cache.source(packs, replacement, backgroundScope, dispatchers)
            assertNull(cache.find(key, title))
        }

    @Test
    fun onlyTheOpenedReaderOwnsAnInertGateObserverAndCloseReleasesIt() =
        runTest {
            val packs = TestPacks()
            val fixture = TestGraph(TestDispatchers(testScheduler).dispatchers, packs)
            val bound = mutableListOf<TitleSession>()
            var completed = ZERO
            val ports =
                object : GraphPorts by fixture {
                    override suspend fun bindReminders(
                        title: TitleId,
                        session: TitleSession,
                    ) {
                        assertEquals(MINI_ID, title)
                        bound.add(session)
                        super<GraphPorts>.bindReminders(title, session)
                        completed++
                    }
                }
            val graph = AppGraph(ports)
            val boot = graph.session(MINI_ID)
            val title = packs.installed(MINI_ID)
            val reader = checkNotNull(boot.open(this, title).getOrNull())
            try {
                assertNull(boot.open(this, title).getOrNull())
                testScheduler.runCurrent()
                assertSame(reader, bound.single())
                assertEquals(ZERO, completed)
            } finally {
                reader.intent(Intent.Close)
                reader.state.first { it.status == SessionStatus.CLOSED }
            }
            testScheduler.runCurrent()
            assertEquals(ONE, completed)
        }

    @Test
    fun constructionDoesNoIOAndEachLoaderIsCreatedOnce() =
        runTest {
            val fixture = TestGraph(TestDispatchers(testScheduler).dispatchers, TestPacks())
            val graph = fixture.graph
            assertEquals(ZERO, fixture.accesses.get())
            assertEquals(ZERO, fixture.sources.get())
            assertSame(graph.catalog, graph.catalog)
            assertEquals(ONE, fixture.sources.get())
            assertEquals(ZERO, fixture.accesses.get())
            assertEquals(
                MINI_ID,
                graph.catalog
                    .load()
                    .entries
                    .getOrNull()
                    ?.single()
                    ?.entry
                    ?.id,
            )
            assertTrue(fixture.accesses.get() > ZERO)
            assertSame(graph.loadSettings(), graph.loadSettings())
            assertSame(graph.loadSettings(), graph.settings)
        }
}

private const val ZERO = 0
private const val ONE = 1

private const val OVERSIZE = 4097
private const val HASH_LENGTH = 64
