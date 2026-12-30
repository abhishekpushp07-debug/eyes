package studio.app.book3

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.MemorySpace
import studio.engine.director.TimePolicy
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.TitleId
import studio.platform.Settings
import studio.platform.SettingsStore
import studio.script.model.Words
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.settings.SettingsRow
import studio.ui.testkit.ViewFrames
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private const val SECOND = 1_000L
private const val LONG = 600 * SECOND

@Suppress("MagicNumber") // Seconds on a clock of twenty.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = Application::class)
internal class PlayerClockTest {
    private val frames = ViewFrames()
    private var full = false
    private val store = runBlocking { SettingsStore.open(MemorySpace({}) { full }, Dispatchers.Unconfined) }
    private val clock = PlayerClock(store, CoroutineScope(Dispatchers.Unconfined))
    private val title = checkNotNull(TitlePack.decode(Fixtures.bytes("build/titles/mini/title.pack")).getOrNull())

    @Test
    fun noSecondRunsBeforeHeHasChosen() =
        playing { time ->
            time.advance(LONG)
            assertNotNull(open(time), "The three ways are on the screen")
            tap("Three times as long: 60 seconds")
            assertEquals(Settings(timePolicy = TimePolicy.Extended, countdownsMet = setOf(TITLE)), store.state.value)
            time.advance(59 * SECOND)
            assertNotNull(open(time))
            time.advance(2 * SECOND)
            assertNull(open(time), "Sixty seconds of this phone have passed")
        }

    /** Whoever has never met a clock has not switched them off either: a line of a call goes by without his tap. */
    @Test
    fun beforeTheFirstClockTheStoryGoesAtItsOwnPace() =
        playing(deadline = null) { time ->
            time.advance(SECOND)
            assertNotNull(open(time))
            assertEquals(TimePolicy.Standard, time.director.state.value.director.timePolicy)
        }

    @Test
    fun aFullDiskDoesNotKeepHimAtTheQuestion() {
        full = true
        playing { time ->
            time.advance(SECOND)
            tap("As in the story: 20 seconds")
            assertNull(store.state.value.timePolicy)
            time.advance(21 * SECOND)
            assertNull(open(time))
        }
    }

    @Test
    fun theLineInTheSettingsGoesThroughTheThree() =
        frames.mount { view ->
            var line: SettingsRow? = null
            view.show { line = clock.line() }
            val seen =
                List(TimePolicy.entries.size) {
                    val row = assertNotNull(line)
                    row.onTap()
                    frames.advance(SECOND)
                    row.value to store.state.value.timePolicy
                }
            assertEquals(
                listOf(
                    "As in the story" to TimePolicy.Extended,
                    "Three times as long" to TimePolicy.Untimed,
                    "Without a clock" to TimePolicy.Standard,
                ),
                seen,
            )
        }

    private fun open(time: VirtualDirector<TitleSession, SessionState>) = time.director.state.value.interaction

    private inner class Phone(
        private val view: ComposeView,
        private val time: VirtualDirector<TitleSession, SessionState>,
    ) {
        fun tap(words: String) {
            frames.advance(SECOND)
            val root = view.getChildAt(0) as ViewRootForTest
            val node =
                root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true).first { node ->
                    node.config
                        .getOrNull(SemanticsProperties.Text)
                        .orEmpty()
                        .any { it.text == words }
                }
            assertEquals(
                true,
                node.config
                    .getOrNull(SemanticsActions.OnClick)
                    ?.action
                    ?.invoke(),
            )
            frames.advance(SECOND)
            time.advance(1)
        }
    }

    private fun ComposeView.show(content: @androidx.compose.runtime.Composable () -> Unit) {
        setContent {
            CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) { StudioTheme(content = content) }
        }
        frames.advance(SECOND)
    }

    private fun playing(
        deadline: Int? = 20,
        check: Phone.(VirtualDirector<TitleSession, SessionState>) -> Unit,
    ) {
        val story =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, title, asking(deadline), clock, dispatcher = dispatcher)
                },
                { it.state },
            )
        story.use { time ->
            val owner = time.director
            owner.setTimePolicy(TimePolicy.Untimed)
            owner.intent(Intent.Unlock())
            time.advanceUntilIdle()
            frames.mount { view ->
                view.show { clock.Running(owner, TITLE) {} }
                Phone(view, time).check(time)
            }
        }
    }

    /** One question, of [deadline] seconds. */
    private fun asking(deadline: Int?) =
        EpisodePack(
            checkNotNull(PackCodec.V1.decode(Fixtures.bytes("build/titles/mini/s1/e01.pack")).getOrNull()).header,
            ops = listOf(Op.Ask(0), Op.Lock("End", true)),
            interactions =
                listOf(
                    InteractionDef(
                        Presentation.DIALOG,
                        null,
                        Resolution.COMMIT,
                        "Now?",
                        null,
                        listOf(OptionDef("Yes"), OptionDef("No")),
                    ),
                ),
            direction =
                listOfNotNull(deadline).associate {
                    "choice.0" to JsonObject(mapOf("deadline" to JsonPrimitive(it), "onTimeout" to JsonPrimitive(1)))
                },
        )

    private companion object {
        val TITLE = TitleId("clock")
    }
}
