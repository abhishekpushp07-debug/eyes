package studio.sim

import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.director.Pace
import studio.engine.query.Timelines
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import java.nio.file.Files
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals

/** What she says to a paper that proves nothing stands in no script, and it is a message like any other. */
internal class RefusedProofLineTest {
    @get:Rule val temporary = TemporaryFolder()

    /** The group moved the clock to 21:20, and with that minute she stands on the line of whoever keeps it all. */
    @Test
    fun whatSheSaysToAWrongPaperVouchesForHer() {
        assertEquals("Nell 21:10-21:29", silences(emptyList()))
        assertEquals("Nell 21:10-21:20 | Nell 21:20-21:29", silences(listOf("P02")))
        // Out of patience she says one line more, and the question is over.
        assertEquals("Nell 21:10-21:20 | Nell 21:20-21:29", silences(listOf("P02", "P03", "P04")))
    }

    /** Shows [papers] and then the right one, keeps every message and says where nobody vouches for whom. */
    private fun silences(papers: List<String>): String {
        val made = EmittedTitle(title(), temporary.newFolder().toPath()).inputs
        val pack = made.episodes.single()
        val proof = pack.interactions.indexOfFirst { it.present == Presentation.PROOF }
        VirtualDirector<TitleSession, SessionState>(
            { scope, clock ->
                val worker = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, made.title, pack, clock, dispatcher = worker)
            },
            { it.state },
        ).use { time ->
            val session = time.director

            fun send(vararg intents: Intent) =
                intents.forEach {
                    session.intent(it)
                    time.advanceUntilIdle()
                }
            send(Intent.SetPace(Pace.INSTANT), Intent.Unlock())
            val chats = listOf(NELL, ThreadId("desk"), NELL)
            chats.forEach { send(Intent.Focus(OpContext.InThread(it))) }
            for (paper in papers + "P01") send(Intent.Play(Input.Present(proof, PinId(paper))))
            for (chat in chats.distinct()) {
                val said =
                    session.state.value.view
                        .items(OpContext.InThread(chat))
                        .filterIsInstance<Item.Bubble>()
                for (row in said) send(Intent.Play(Input.SavePin(chat, row.seq)))
            }
            val board = checkNotNull(Timelines.of(pack)).board(session, session.state.value)
            val names = board.lanes.associate { it.id to it.name }
            return board.gaps().joinToString(" | ") { "${names[it.lane]} ${it.at.clock}-${it.until.clock}" }
        }
    }

    private fun title() =
        temporary.newFolder().toPath().also { root ->
            val model = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
            Files.copy(model.resolve("cast.toml"), root.resolve("cast.toml"))
            val list = Regex("(?s)episodes = \\[.*?\n]")
            val one = "episodes = [{id=\"e1\", number=1, file=\"e1.story\", name=\"One\"}]"
            Files.writeString(
                root.resolve("title.toml"),
                Files.readString(model.resolve("title.toml")).replace(list, one),
            )
            Files.createDirectories(root.resolve("seasons/s1"))
            Files.writeString(root.resolve("seasons/s1/e1.story"), EVENING.trimIndent() + "\n")
            Files.writeString(root.resolve("seasons/s1/e1.bind.toml"), "")
            Files.createDirectories(root.resolve("book"))
            val seen = "[[fact]]\nsource = 'message(nell, 21:29, \"Good night\")'\nplace = \"West Library\"\n"
            Files.writeString(root.resolve("book/timeline.toml"), seen)
        }

    private companion object {
        val NELL = ThreadId("nell")
        const val EVENING = """
            = EP 1 | A quiet evening | 28 Feb 2028 | A library closes while nobody counts the returns at all.
            * 20:00 · You are at West Library · the lamps go out
            @ Nell
            + P01 | Tram ticket | Stamped by nobody.
            + P02 | Old ticket | Nobody can read it.
            + P03 | Wet ticket | Nobody can read it.
            + P04 | Red ticket | Nobody can read it.
            + P05 | Blue ticket | Nobody can read it.
            21:10 Nell: I am leaving the desk now.
            @ GROUP · Night Desk
            21:20 Kit: Show her what you have.
            @ Nell
            ? Show Nell the ticket.
            - [pin P01] Tram ticket => You hold it up.
            - [pin P05 x] Blue ticket => You put it back.
            21:29 Nell: Good night.
            ? Is there more?
            - [ok] No => You wait.
            ! 23:20 · Catalogue · Nothing is due.
        """
    }
}
