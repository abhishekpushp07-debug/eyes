package studio.ui.phone

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.query.OptionView
import studio.engine.query.lockView
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.LockDef
import studio.script.model.story.LockPad
import studio.script.model.story.LockTable
import studio.script.model.story.StoryLine
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.plugin.SurfaceStyle
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.PluginRoutes
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.SurfaceLayer
import studio.ui.phone.shell.SurfaceRequest
import studio.ui.phone.shell.ToolChoices
import studio.ui.phone.shell.mount
import studio.ui.phone.shell.sessionSurface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.engine.query.InteractionView as Asked

/** He has a tool in his hand, and the story does not stand still for him. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Two questions, counted from nought.
internal class OpenToolAnswerTest {
    private val routes = PluginRoutes<String, Unit>({ null }, { _, _ -> null }, {})
    private val controller = ShellController(PhoneUiState<String>(locked = false), {}, {}, {})
    private val story =
        NoticeProgram(listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Look at it."))), follow = false)
    private var gone = 0

    @Test
    fun hisAnswerArrivesAlsoWhenTheStoryHasPublishedSomethingMeanwhile() =
        open(listOf("Yes")) { time, tool ->
            time.publish()
            tool.choose(0)
            time.advanceUntilIdle()
            assertEquals(
                1,
                time.director.state.value
                    .asked()
                    ?.index,
            )
            assertEquals(0, gone)
        }

    /** Somebody speaks while his finger comes down. The answer waits in his hand and goes as soon as the story listens. */
    @Test
    fun whatHePressesWhileTheStoryIsBusyIsTakenWhenItListens() =
        open(listOf("Yes")) { time, tool ->
            time.busy {
                tool.choose(0)
                time.advanceUntilIdle()
                assertEquals(0, time.question())
                assertNotNull(controller.state.overlay, "nothing looks answered")
            }
            assertEquals(1, time.question())
            assertNull(controller.state.overlay)
            assertEquals(0, gone, "it was the same question all the time")
        }

    @Test
    fun ofTwoPressesWhileItIsBusyTheLastOneCounts() =
        open(listOf("Yes", "No")) { time, tool ->
            time.busy {
                tool.choose(0)
                tool.choose(1)
            }
            assertEquals(1, time.question())
            val said =
                time.director.state.value.view
                    .items(chat)
                    .last() as Item.Bubble
            assertEquals(Body.Text("No"), said.body)
        }

    /** Back closes the tool also in the middle of a line, and takes with it what was not yet said. */
    @Test
    fun whoeverGoesBackWhileItIsBusyHasSaidNothing() =
        open(listOf("Yes")) { time, tool ->
            time.busy {
                tool.choose(0)
                tool.dismiss()
                time.advanceUntilIdle()
                assertNull(controller.state.overlay, "Back works")
            }
            assertEquals(0, time.question())
            assertEquals(0, gone)
        }

    @Test
    fun aPressThatWasWaitingNeverAnswersTheNextQuestionAndHeIsTold() =
        open(listOf("Yes")) { time, tool ->
            time.director.intent(Intent.Play(Input.Choose(0, 0)))
            time.advanceUntilIdle()
            tool.choose(0)
            time.advanceUntilIdle()
            val now =
                assertNotNull(
                    time.director.state.value
                        .asked(),
                )
            assertEquals(1 to 0, now.index to now.options.count { it.tried })
            assertEquals(1, gone)
        }

    @Test
    fun anAnswerThatIsNoLongerShownIsNotTaken() {
        val taken = mutableListOf<OptionView>()
        val rows = mutableListOf(OptionView(0, "Yes", tried = false))
        val choices =
            object : ToolChoices {
                override fun options(frame: SessionState): PersistentList<OptionView> = rows.toPersistentList()

                override fun confirm(
                    frame: SessionState,
                    option: OptionView,
                    completed: (Boolean) -> Unit,
                ): Boolean = taken.add(option).also { completed(true) }
            }
        open(emptyList(), choices) { time, tool ->
            val row = rows.removeAt(0)
            tool.choose(0)
            time.advanceUntilIdle()
            assertTrue(taken.isEmpty())
            rows += row
            time.publish()
            tool.choose(0)
            time.advanceUntilIdle()
            assertEquals(listOf(row), taken)
        }
    }

    /** A wrong code costs story minutes, and its question stays open. Only the pad itself knows that he pressed twice. */
    @Test
    fun twoQuickPressesAreOneMissAlsoOnASlowPhone() {
        val slow = TestCoroutineScheduler()
        open(listOf("The day"), ui = CoroutineScope(StandardTestDispatcher(slow)), kind = "unlock") { time, tool ->
            val wrong = Target.Text("0000")
            tool.submit(wrong)
            tool.submit(wrong)
            time.advanceUntilIdle()
            tool.submit(wrong)
            time.advanceUntilIdle()
            assertEquals(1, time.answers(), "the phone has not been told of the first yet")
            slow.advanceUntilIdle()
            tool.submit(wrong)
            time.advanceUntilIdle()
            slow.advanceUntilIdle()
            assertEquals(1, time.answers(), "this tool has given its answer")
            assertEquals(0, gone)
        }
    }

    private fun VirtualDirector<TitleSession, SessionState>.answers() = director.lockView(director.state.value)?.answers

    /** Two questions of a tool. The first one lies open in his hand, on a phone that draws with [ui]. */
    private fun open(
        options: List<String>,
        choices: ToolChoices? = null,
        ui: CoroutineScope? = null,
        kind: String = "finder",
        play: (VirtualDirector<TitleSession, SessionState>, SurfaceLayer<Target, Asked>) -> Unit,
    ) {
        val answers = options.map { OptionDef(it, outcome = listOf(Op.Say(sender, Body.Text(it)))) }
        val questions =
            List(2) { InteractionDef(Presentation.TOOL, kind, Resolution.COMMIT, "Which?", null, answers) }
        val ops = listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Look at it.")), Op.Ask(0), Op.Ask(1))
        val header = story.episode.header
        val pad = LockPad(LockPad.Kind.DIGITS, 4, emptyList())
        val at = StoryLine(header.season, header.episode, ops.indexOf(Op.Ask(0)))
        val lock = LockTable(listOf(LockDef("bills", pad, minutes = 4, LockDef.Door.Folder("bills"), at)))
        val pack =
            EpisodePack(header, ops + Op.Lock("End", true), questions)
                .withTables(emptyMap(), mapOf(LockTable.TABLE.name to LockTable.TABLE.encode(lock)))
        story.session(pack).use { time ->
            time.director.intent(Intent.SetPace(Pace.INSTANT))
            time.advanceUntilIdle()
            val notice =
                time.director.state.value.director.notices
                    .single { it.seq != null }
            time.director.intent(Intent.Unlock(notice))
            time.advanceUntilIdle()
            val asked =
                assertNotNull(
                    time.director.state.value
                        .asked(),
                )
            val request = SurfaceRequest("0", asked, SurfaceStyle.Sheet, required = false, canPin = true)
            val mount = controller.mount(time.director, story.title, routes, Unit, {})
            val tool = assertNotNull(mount.sessionSurface(time.director, request, ui ?: time.scope, choices) { gone++ })
            tool.present()
            play(time, tool)
            mount.host.close()
        }
    }

    private fun SessionState.asked(): Asked? = interaction

    private fun VirtualDirector<TitleSession, SessionState>.question() =
        director.state.value
            .asked()
            ?.index

    /** The story takes nothing while [he] acts, and listens again after it. */
    private fun VirtualDirector<TitleSession, SessionState>.busy(he: () -> Unit) {
        director.intent(Intent.Pause)
        advanceUntilIdle()
        assertNull(director.state.value.decisionContext)
        he()
        director.intent(Intent.Resume)
        advanceUntilIdle()
    }

    /** Another line is kept, so the world on the screen is a new one. The same happens when somebody goes offline. */
    private fun VirtualDirector<TitleSession, SessionState>.publish() {
        val before = director.state.value.view
        director.intent(Intent.Play(Input.SavePin(chat.id, before.items(chat).last().seq)))
        advanceUntilIdle()
        assertNotSame(before, director.state.value.view)
    }
}
