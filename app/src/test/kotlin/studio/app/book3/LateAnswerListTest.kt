package studio.app.book3

import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Test
import studio.app.PlaybackTools
import studio.app.PluginWiring
import studio.app.ProofLinks
import studio.engine.session.TitleSession
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.surfaces.search.SearchFeedback
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.phone.shell.MessageLinks
import java.io.File
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals

/**
 * An answer is taken or stays open with his work in it, whatever the story tells meanwhile. Whoever brings a tool to the phone
 * names here the test in which the story speaks while he answers with it, or the crew that still owes it (decision 144).
 */
internal class LateAnswerListTest {
    private val shown =
        mapOf(
            "BusyStoryWalkTest" to listOf("clock", "compare", "search", "cross", "unlock", "bench", "place"),
            "ChannelSheetTest" to listOf("channel"),
            "LeakPluginTest" to listOf("leak"),
            "FilmPluginTest" to listOf("film"),
            "FieldPluginTest" to listOf("field"),
            "CasePluginTest" to listOf("case"),
            // Their rows are the phone's own options.
            "OpenToolAnswerTest" to listOf("card", "dialog", "devices", "envelope", "night"),
        )
    private val owed = mapOf("S12" to listOf("timeline"), "S14" to listOf("exhibit", "chain", "objection", "plea"))

    @Test
    fun everyToolOfThePhoneHasATestInWhichTheStorySpeaksMeanwhile() {
        val mounted = playable().flatMap(::kinds).toSortedSet()
        assertEquals(mounted.toList(), (shown.values + owed.values).flatten().filter { it in mounted }.sorted())
    }

    @Test
    fun theTestsThatAreNamedAreThere() {
        val names =
            Fixtures.repoRoot().toFile().let { root ->
                listOf("app/src/test", "surfaces/src/test", "ui/phone/src/test")
                    .flatMap { root.resolve(it).walk() }
                    .map(File::nameWithoutExtension)
                    .toSet()
            }
        assertEquals(emptySet(), shown.keys - names)
    }

    private fun playable() =
        Fixtures
            .repoRoot()
            .resolve("build/titles")
            .toFile()
            .listFiles()
            .orEmpty()
            .filter { it.resolve(FIRST).isFile && it.resolve("title.pack").isFile }

    /** The first evening of a compiled title, installed as the phone does it. */
    private fun kinds(folder: File): Set<String> {
        val id = checkNotNull(TitleId.of(folder.name).getOrNull())
        val title = checkNotNull(PackReader.readTitle(folder.resolve("title.pack").readBytes(), id).getOrNull())
        val expected = PackExpectation(id, SeasonId("s1"), EVENING, title.cast)
        val episode = checkNotNull(PackReader.read(folder.resolve(FIRST).readBytes(), expected).getOrNull())
        return VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, episode, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time ->
            val owner = time.director
            val dispatcher = checkNotNull(time.scope.coroutineContext[ContinuationInterceptor])
            val tools = PlaybackTools(MessageLinks(), dispatcher, SearchFeedback(owner))
            val links = ProofLinks(owner, tools.links::openEvidence)
            PluginWiring
                .install(PlayingTitle(title, episode, owner, tools, links))
                .surfaces.keys
                .toSet()
        }
    }

    private companion object {
        const val EVENING = 1
        const val FIRST = "s1/e01.pack"
    }
}
