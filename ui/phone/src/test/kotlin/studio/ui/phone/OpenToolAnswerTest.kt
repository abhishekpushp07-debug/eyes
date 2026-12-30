package studio.ui.phone

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.query.OptionView
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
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

    /** Two questions of a tool. The first one lies open in his hand. */
    private fun open(
        options: List<String>,
        choices: ToolChoices? = null,
        play: (VirtualDirector<TitleSession, SessionState>, SurfaceLayer<Target, Asked>) -> Unit,
    ) {
        val questions =
            List(2) {
                InteractionDef(Presentation.TOOL, "finder", Resolution.COMMIT, "Which?", null, options.map(::OptionDef))
            }
        val ops = listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Look at it.")), Op.Ask(0), Op.Ask(1))
        val pack = EpisodePack(story.episode.header, ops + Op.Lock("End", true), questions)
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
            val tool = assertNotNull(mount.sessionSurface(time.director, request, time.scope, choices) { gone++ })
            tool.present()
            play(time, tool)
            mount.host.close()
        }
    }

    private fun SessionState.asked(): Asked? = interaction

    /** Another line is kept, so the world on the screen is a new one. The same happens when somebody goes offline. */
    private fun VirtualDirector<TitleSession, SessionState>.publish() {
        val before = director.state.value.view
        director.intent(Intent.Play(Input.SavePin(chat.id, before.items(chat).last().seq)))
        advanceUntilIdle()
        assertNotSame(before, director.state.value.view)
    }
}
