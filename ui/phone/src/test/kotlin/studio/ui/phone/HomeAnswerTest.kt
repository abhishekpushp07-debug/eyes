package studio.ui.phone

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.shell.AnswerMiss
import studio.ui.phone.shell.HomeAnswer
import studio.ui.phone.shell.HomeApp
import studio.ui.phone.shell.HomeLayout
import studio.ui.phone.shell.IconContent
import studio.ui.phone.shell.LocalAnswerMiss
import studio.ui.phone.shell.LocalHomeAnswer
import studio.ui.phone.shell.PhoneSession
import studio.ui.phone.shell.homeAnswer
import studio.ui.phone.shell.homeScreen
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
// Initial clock, icon positions and frame durations belong to this fixture.
@Suppress("MagicNumber")
internal class HomeAnswerTest {
    private val grid = HomeApp(AppId("chat"), "Chat", null, dock = false)
    private val dock = HomeApp(AppId("messages"), "Texts", null, dock = true)
    private val apps = listOf(grid, dock)
    private val layout = HomeLayout(apps, apps.associate { it.id to IconContent({ 0 }, Color.Black) {} })

    @Test
    fun bothIconsOfferTheActionAndOnlyAnExplicitCurrentConfirmationCanAnswer() =
        listOf(
            Presentation.TOOL to "search",
            Presentation.ACTION to null,
            Presentation.TOOL to "clock",
        ).forEach(::offers)

    private fun offers(way: Pair<Presentation, String?>) {
        val atHome = mutableStateOf(true)
        var misses = 0
        var displayed: HomeAnswer? = null
        session(way = way).use { run ->
            val owner = run.director
            val phone = PhoneSession(owner)
            run.unlock()
            val before = owner.state.value
            withShell({
                StudioTheme(dark = false) {
                    CompositionLocalProvider(LocalAnswerMiss provides { misses++ }) {
                        val answer = homeAnswer(phone) { atHome.value }
                        SideEffect { displayed = answer }
                        CompositionLocalProvider(LocalHomeAnswer provides answer) {
                            homeScreen(layout, TextStyle.Default, { error("Unexpected open") }, {}) {}
                        }
                    }
                }
            }) { view ->
                view.retireFirstOffer(atHome, checkNotNull(displayed))
                run.advanceUntilIdle()
                assertTrue(before === owner.state.value)
                val unrelated = view.confirmation(1, dock)
                assertTrue(unrelated())
                assertFalse(unrelated())
                view.settleShell()
                assertEquals(1, misses)
                assertTrue(before === owner.state.value)
                val confirm = view.confirmation(0, grid)
                assertTrue(confirm())
                assertFalse(confirm())
                run.advanceUntilIdle()
                view.settleShell()
                assertTrue(owner.state.value.view.ended)
                assertTrue(owner.state.value.lastRejection == null)
                assertTrue(view.offers().isEmpty())
            }
        }
    }

    @Test
    fun aSecondUnrelatedIconSaysItAgainAndTheHintStaysWithoutAdvancingTheQuestion() {
        val line = "Look at the name above the message. ".repeat(LONG_LINE).trim()
        session(line).use { run ->
            val owner = run.director
            val phone = PhoneSession(owner)
            run.unlock()
            val before = owner.state.value
            val feedback = AnswerMiss(owner, null)
            withShell({
                StudioTheme(dark = false) {
                    feedback.Provide {
                        val answer = homeAnswer(phone) { true }
                        CompositionLocalProvider(LocalHomeAnswer provides answer) {
                            homeScreen(layout, TextStyle.Default, { error("Unexpected open") }, {}) {}
                        }
                    }
                }
            }) { view ->
                assertTrue(line !in view.shellText())
                assertTrue(view.confirmation(1, dock)())
                view.settleShell(HALF_HINT)
                view.checkHintAboveIcons(line)
                assertTrue(view.confirmation(1, dock)())
                view.settleShell(LONG)
                assertEquals(1, view.shellText().count { it == line })
                run.advanceUntilIdle()
                assertTrue(before === owner.state.value)
            }
        }
    }

    /** Somebody goes offline, a message comes: the phone still asks, and his yes goes to the story as it stands then. */
    @Test
    fun whateverTheStoryPublishesTheAskingStaysUntilHisYes() = stillAsked(Intent.SetPace(Pace.NORMAL)) { shown() }

    /** Somebody rings him up, a hint is still being typed: for a while the story takes no word. He is still being asked. */
    @Test
    fun whileTheStoryIsBusyThePhoneStillAsks() = stillAsked(Intent.Pause) { shown() }

    /** Nobody tells him that his yes was lost, so it is not lost. */
    @Test
    fun aYesInAMomentWhenTheStoryDoesNotWaitCountsWhenItDoes() = stillAsked(Intent.Pause) { it }

    private fun stillAsked(
        meanwhile: Intent,
        press: ComposeView.(yes: () -> Boolean) -> () -> Boolean,
    ) = asked(questions = 1) { run ->
        val yes = confirmation(0, grid)
        val before = run.director.state.value
        run.director.intent(meanwhile)
        run.advanceUntilIdle()
        assertNotSame(before, run.director.state.value)
        assertTrue(press(yes)())
        settleShell()
        run.director.intent(Intent.Resume)
        run.advanceUntilIdle()
        settleShell()
        run.advanceUntilIdle()
        assertTrue(run.director.state.value.view.ended)
    }

    /** A reader stands on the same button as before. */
    private fun ComposeView.shown(): () -> Boolean {
        val focus = confirm().id
        settleShell(CONFIRM_FRAMES)
        assertTrue("Answer with this? ${grid.label}" in shellText())
        assertEquals(focus, confirm().id)
        return yes()
    }

    /** Both questions want the same app. The first one is answered somewhere else while he still thinks. */
    @Test
    fun aYesToTheLastQuestionNeverAnswersTheNextOne() =
        asked(questions = 2) { run ->
            val late = confirmation(0, grid)
            run.director.intent(Intent.Play(Input.Submit(0, Target.App(grid.id))))
            run.advanceUntilIdle()
            assertTrue(late(), "His finger is faster than the next frame")
            run.advanceUntilIdle()
            settleShell(CONFIRM_FRAMES)
            assertEquals(
                1,
                run.director.state.value.interaction
                    ?.index,
                "It waits for an answer of its own",
            )
            assertTrue("Confirm" !in shellText())
            assertEquals(apps.size, offers().size)
        }

    private fun asked(
        questions: Int,
        play: ComposeView.(VirtualDirector<TitleSession, SessionState>) -> Unit,
    ) = session(questions = questions).use { run ->
        run.unlock()
        val phone = PhoneSession(run.director)
        withShell({
            StudioTheme(dark = false) {
                CompositionLocalProvider(LocalAnswerMiss provides { error("Unexpected miss") }) {
                    CompositionLocalProvider(LocalHomeAnswer provides homeAnswer(phone) { true }) {
                        homeScreen(layout, TextStyle.Default, { error("Unexpected open") }, {}) {}
                    }
                }
            }
        }) { view -> view.play(run) }
    }

    private fun ComposeView.checkHintAboveIcons(line: String) {
        val nodes = shellNodes()
        val hint = nodes.single { it.says(line) }
        val icons = nodes.filter { it.config.contains(SemanticsActions.OnLongClick) }
        assertEquals(apps.size, icons.size)
        assertTrue(hint.boundsInRoot.height > 0f)
        assertTrue(hint.isWhole(), "The writer's line is there to be read, however long it is")
        assertTrue(hint.boundsInRoot.bottom <= icons.minOf { it.boundsInRoot.top })
    }

    private fun VirtualDirector<TitleSession, SessionState>.unlock() {
        advance(0L)
        director.intent(Intent.SetPace(Pace.INSTANT))
        director.intent(Intent.Unlock())
        advanceUntilIdle()
    }

    private fun ComposeView.retireFirstOffer(
        atHome: MutableState<Boolean>,
        initial: HomeAnswer,
    ) {
        val offers = offers()
        assertEquals(apps.map { "Use as answer" }, offers.map { it.label })
        val first = confirmation(0, grid)
        atHome.value = false
        assertTrue(first())
        settleShell()
        assertTrue(offers().isEmpty())
        atHome.value = true
        settleShell()
        assertFalse(first())
        initial.select(grid)
        settleShell()
        assertTrue(!initial.prompt.visible)
        assertTrue("Confirm" !in shellText())
        assertEquals(apps.size, offers().size)
    }

    private fun ComposeView.offers() = shellNodes().mapNotNull { it.config.getOrNull(SemanticsActions.OnLongClick) }

    private fun ComposeView.confirmation(
        index: Int,
        icon: HomeApp,
    ): () -> Boolean {
        assertTrue(checkNotNull(offers()[index].action)())
        settleShell(CONFIRM_FRAMES)
        assertTrue("Answer with this? ${icon.label}" in shellText())
        return yes()
    }

    private fun ComposeView.yes(): () -> Boolean = checkNotNull(confirm().config[SemanticsActions.OnClick].action)

    private fun ComposeView.confirm() =
        shellNodes().single {
            it.config.getOrNull(SemanticsActions.OnLongClick) == null &&
                it.config.getOrNull(SemanticsActions.OnClick) != null
        }

    private fun session(
        line: String? = null,
        questions: Int = 1,
        way: Pair<Presentation, String?> = Presentation.TOOL to "search",
    ): VirtualDirector<TitleSession, SessionState> {
        val story = NoticeProgram(listOf(Op.Enter(OpContext.InScene)) + List(questions, Op::Ask), follow = false)
        val options = listOf(OptionDef("Found", targets = listOf(Target.App(grid.id))))
        val ask = InteractionDef(way.first, way.second, Resolution.COMMIT, "Which app?", null, options)
        val direction = line?.let { mapOf("choice.1" to JsonObject(mapOf("missLine" to JsonPrimitive(it)))) }
        val asks = List(questions) { ask }
        val episode = EpisodePack(story.episode.header, story.episode.ops, asks, direction = direction.orEmpty())
        return VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, story.title, episode, clock, dispatcher = dispatcher)
            },
            { it.state },
        )
    }

    private companion object {
        const val CONFIRM_FRAMES = 28
        const val LONG_LINE = 8
        const val HALF_HINT = 62
        const val LONG = 250
    }
}
