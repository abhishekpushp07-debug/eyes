package studio.app.book3

import android.content.Context
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.app.MINI_ID
import studio.app.StudioApp
import studio.app.TestGraph
import studio.app.TestPacks
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.world.EpisodeKey
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.panel.AfterAnswer
import studio.panel.AfterQuestion
import studio.panel.LostWhy
import studio.panel.PanelDay
import studio.panel.PanelFile
import studio.panel.PanelLine
import studio.panel.PanelNow
import studio.panel.PanelPaper
import studio.panel.PanelRecord
import studio.panel.PanelReply
import studio.panel.PanelYes
import studio.panel.lineAt
import studio.platform.AssetPackSource
import studio.script.model.seal.Invitation
import studio.testkit.TestDispatchers
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StudioApp::class)
internal class PanelFlowTest {
    private val app: Context = RuntimeEnvironment.getApplication()
    private val folder = File(app.noBackupFilesDir, "panel")
    private var today = PanelNow(PanelDay(FIRST_DAY), FIRST_DAY * DAY_MS)

    private val pages get() = folder.walk().filter { it.name == "page.jsonl" }.joinToString("") { it.readText() }

    private class Evening(
        val host: PanelHost,
        val session: TitleSession,
        val playing: Job,
    )

    private fun TestScope.host(packs: AssetPackSource) =
        PanelHost(packs, TestDispatchers(testScheduler).dispatchers, folder) { today }

    private suspend fun TestScope.evening(packs: AssetPackSource): Evening {
        val tasks = TestDispatchers(testScheduler)
        val graph = TestGraph(tasks, packs).graph
        val title = assertNotNull(packs.title(MINI_ID).getOrNull())
        val session = assertNotNull(graph.session(MINI_ID).open(backgroundScope, title).getOrNull())
        val host = host(packs)
        val playing = backgroundScope.launch { host.play(MINI_ID, session) { packs.episode(it).getOrNull() } }
        session.intent(Intent.Unlock())
        testScheduler.advanceTimeBy(A_WHILE_MS)
        return Evening(host, session, playing)
    }

    private suspend fun Evening.end() {
        playing.cancelAndJoin()
        session.intent(Intent.Close)
    }

    @Test
    fun oneInvitationOpensTheStoryAndEveryStepOfItIsOnThePageUntilHeLeaves() =
        runTest {
            val key = EpisodeKey(MINI_ID, SeasonId("s1"), ONE)
            val start = assertNotNull(TestPacks().episode(key).getOrNull()).lineAt(ONE)
            val reply = PanelReply(start, until = LAST_LINE, clock = "21:14", text = "We changed this.")
            val mini = SealedMini(app, PanelReply.write(listOf(reply)))
            val packs = mini.install(TestDispatchers(testScheduler).dispatchers)
            comesIn(host(packs), packs, mini.invitation)
            val line = getsLost(evening(packs))
            today = PanelNow(PanelDay(FIRST_DAY + ONE), (FIRST_DAY + ONE) * DAY_MS)
            val next = evening(packs)
            comesBack(next.host, reply, line)
            readsToTheEnd(next.session)
            assertTrue("\"finished\"" in pages, pages)
            next.end()
            saysWhatHeThoughtAndSaves(next.host, line)

            assertTrue(next.host.leave(MINI_ID))
            assertFalse(File(folder, MINI_ID.value).exists())
            assertNotNull(packs.lock(MINI_ID), "the door is closed again")
        }

    @Test
    fun whoeverIsOnHisWayBackReadsTheAnswerWhenHeLeavesTheStory() =
        runTest {
            val key = EpisodeKey(MINI_ID, SeasonId("s1"), ONE)
            val start = assertNotNull(TestPacks().episode(key).getOrNull()).lineAt(ONE)
            val reply = PanelReply(start, until = LAST_LINE, clock = "21:14", text = "We changed this.")
            val mini = SealedMini(app, PanelReply.write(listOf(reply)))
            val packs = mini.install(TestDispatchers(testScheduler).dispatchers)
            comesIn(host(packs), packs, mini.invitation)
            getsLost(evening(packs))
            val host = host(packs)
            host.pass(returning = MINI_ID.value)
            assertNull(host.steps.now.value, "first the story")
            host.openPage(MINI_ID)
            host.ask(MINI_ID)
            testScheduler.runCurrent()
            assertNull(host.steps.now.value, "nothing comes over his page")
            host.closePage()
            host.ask(MINI_ID)
            testScheduler.runCurrent()
            assertIs<PanelStep.Answers>(host.steps.now.value)
        }

    private suspend fun TestScope.comesIn(
        host: PanelHost,
        packs: AssetPackSource,
        invitation: Invitation,
    ) {
        val passed = backgroundScope.launch { host.pass() }
        testScheduler.runCurrent()
        val door = assertIs<PanelStep.Door>(host.steps.now.value)
        assertEquals(MINI_ID, door.title)
        assertNull(door.again)
        assertFalse(passed.isCompleted)
        assertNull(packs.title(MINI_ID).getOrNull())
        val yes = PanelYes(promise = ONE, counts = ONE)
        assertFalse(host.knock(MINI_ID, Invitation.create(ONE, ByteArray(Invitation.RANDOM_BYTES)), yes))
        assertFalse(folder.exists())
        assertTrue(host.knock(MINI_ID, invitation, yes))
        testScheduler.runCurrent()
        assertFalse(passed.isCompleted, "he sees the seal open before he goes in")
        host.steps.done(door)
        testScheduler.runCurrent()
        assertNull(host.steps.now.value)
        assertTrue(passed.isCompleted)
        assertTrue("\"counts\":1" in pages)
    }

    private suspend fun TestScope.getsLost(evening: Evening): PanelLine {
        val desk = assertNotNull(evening.host.desk.value)
        val line = assertNotNull(desk.line.value)
        evening.host.atDesk(MINI_ID) { it.lost(line, LostWhy.WHO) }
        testScheduler.runCurrent()
        assertTrue("\"lost\"" in pages, pages)
        evening.end()
        assertNull(evening.host.desk.value)
        return line
    }

    private suspend fun TestScope.comesBack(
        host: PanelHost,
        reply: PanelReply,
        line: PanelLine,
    ) {
        val desk = assertNotNull(host.desk.value)
        assertEquals(
            ONE,
            desk.page.value.records
                .count { it is PanelRecord.Stop },
        )
        val passed = backgroundScope.launch { host.pass() }
        testScheduler.runCurrent()
        val answers = assertIs<PanelStep.Answers>(host.steps.now.value)
        assertEquals("We changed this.", answers.state.reply?.text)
        assertFalse(passed.isCompleted, "the library waits until he has read it")
        host.steps.done(answers)
        testScheduler.runCurrent()
        assertTrue(passed.isCompleted)
        host.atDesk(MINI_ID) { it.read(reply) }
        testScheduler.runCurrent()
        assertTrue(host.replies(MINI_ID).isEmpty(), "nobody is told a thing twice")
        host.atDesk(MINI_ID) { it.answered(line, AfterQuestion.NEXT_TONIGHT, AfterAnswer.YES) }
        testScheduler.runCurrent()
        assertFalse(AfterQuestion.NEXT_TONIGHT in desk.open(line))
        assertTrue(AfterQuestion.HARDEST in desk.open(line))
    }

    /** What is left of the three questions, and then the file for the writer: all of the two evenings, and its day. */
    private suspend fun TestScope.saysWhatHeThoughtAndSaves(
        host: PanelHost,
        line: PanelLine,
    ) {
        host.openPage(MINI_ID)
        host.ask(MINI_ID)
        testScheduler.runCurrent()
        assertNull(host.steps.now.value, "no question comes over his page")
        host.closePage()
        host.ask(MINI_ID)
        testScheduler.runCurrent()
        val questions = assertIs<PanelStep.Questions>(host.steps.now.value)
        host.atDesk(MINI_ID) {
            it.answered(line, AfterQuestion.HARDEST, AfterAnswer.TASK)
            it.answered(line, AfterQuestion.REMEMBER, null)
        }
        host.steps.done(questions)
        testScheduler.runCurrent()
        host.ask(MINI_ID)
        testScheduler.runCurrent()
        assertNull(host.steps.now.value, "nobody is asked twice")
        var saved = ""
        assertTrue(
            host.save(MINI_ID) {
                saved = it
                true
            },
        )
        val file = assertNotNull(PanelFile.read(saved))
        assertEquals(assertNotNull(PanelFile.read(pages)).copy(paper = PanelPaper(today.day)), file)
        val kinds = file.records.map { it::class }.toSet()
        val all = setOf(PanelRecord.Lost::class, PanelRecord.Stop::class, PanelRecord.Finished::class)
        assertTrue(kinds.containsAll(all), "$kinds")
        assertEquals(RIGHT, file.records.count { it is PanelRecord.Solved })
        assertEquals(
            WRONG,
            file.records.count { it is PanelRecord.Miss },
            "how the last proof ended only its sound tells",
        )
        assertEquals(AfterQuestion.entries, file.records.filterIsInstance<PanelRecord.Answer>().map { it.question })
    }

    @Test
    fun aTitleWithoutDoorsBesideOneWithADoorIsLeftAlone() =
        runTest {
            val other = TitleId("another")
            val mini = SealedMini(app, PanelReply.write(emptyList()))
            val packs = mini.install(TestDispatchers(testScheduler).dispatchers)
            mini.beside(other)
            assertTrue(packs.titles().containsAll(listOf(other, MINI_ID)), "${packs.titles()}")
            assertNotNull(packs.title(other).getOrNull(), "${packs.title(other)}")
            val host = host(packs)
            comesIn(host, packs, mini.invitation)
            assertEquals(setOf(MINI_ID), host.invitedTo.value)
            host.openPage(other)
            host.atDesk(other) { it.fell() }
            assertNull(host.ask(other)?.join()?.let { host.steps.now.value })
            assertNull(host.page.value)
            assertTrue(host.replies(other).isEmpty())
            assertFalse(host.save(other) { true })
            assertEquals(listOf(MINI_ID.value), folder.list()?.toList())
            assertTrue(host.leave(MINI_ID))
            assertNotNull(packs.title(other).getOrNull(), "the other one is still open")
            assertNotNull(packs.lock(MINI_ID))
        }

    @Test
    fun aBuildWithoutDoorsHasNoDeskAndNoFile() =
        runTest {
            val packs = AssetPackSource(app, TestDispatchers(testScheduler).dispatchers, release = false)
            val host = host(packs)
            host.pass()
            assertNull(host.steps.now.value)
            val evening = evening(packs)
            assertTrue(evening.playing.isCompleted)
            assertNull(evening.host.desk.value)
            assertTrue(evening.host.replies(MINI_ID).isEmpty())
            evening.end()
            assertFalse(folder.exists())
        }

    private companion object {
        const val ONE = 1
        const val FIRST_DAY = 20_000
        const val LAST_LINE = 999
        const val DAY_MS = 86_400_000L
        const val A_WHILE_MS = 60_000L
        const val RIGHT = 5
        const val WRONG = 3
    }
}
