package studio.ui.phone

import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Recap
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.ViewState
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.kit.icons.Icons
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.test.assertContains
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** He comes back after a night. First what he has seen before, and then the phone as it lay there. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Pages, questions and moments are counted.
internal class RecapPlaceTest {
    private val line = Op.Say(sender, Body.Text("Incoming"))
    private val program = NoticeProgram(listOf(Op.Enter(chat), line, line), follow = true)

    @Test
    fun whatHeHadOpenLiesThereAfterTheRecap() =
        program.session().use { time ->
            val owner = time.director
            owner.intent(Intent.View(ViewState(route = "app/chat", openThread = chat.id)))
            time.advanceUntilIdle()
            owner.intent(
                Intent.Unlock(
                    owner.state.value.director.notices
                        .single(),
                ),
            )
            time.advance(NOW)
            val phone =
                PhoneInstallation(owner, program.title, Plugins(listOf(Book), listOf(Card)), time.clock) { Handle }
            withShell({ StudioTheme(reduceMotion = true) { StoryPhone(phone, { null }, {}, {}) } }) { view ->
                view.settleShell()
                val leaf =
                    view.shellNodes().single {
                        it.config.contains(SemanticsActions.OnClick) &&
                            it.text() == "Page 1"
                    }
                assertTrue(leaf.config[SemanticsActions.OnClick].action?.invoke() == true)
                view.settleShell()
                assertContains(view.shellText(), "Page 2")
                owner.intent(Intent.Pause)
                time.advance(NOW)
                time.advance(Recap.RETURN_AFTER_MS + 1)
                owner.intent(Intent.Resume)
                time.advance(NOW)
                view.settleShell()
                assertNotNull(owner.state.value.director.recap)
                assertFalse("Page 2" in view.shellText(), "The recap lies over it")
                assertFalse(Book.awake, "Nobody reads it, so nothing on it counts as read")
                owner.intent(Intent.DismissRecap(owner.state.value.playback))
                time.advance(NOW)
                view.settleShell()
                assertContains(view.shellText(), "Page 2")
                assertTrue(Book.awake)
            }
        }

    private object Book : AppPlugin {
        override val kind = "chat"
        override val defaultIcon get() = Icons.Phone
        override val labelKey = "book"
        var awake = false
            private set

        override fun badge(state: SessionState): Int = 0

        @Composable
        override fun Screen(
            route: AppRoute,
            host: AppPluginHost,
        ) {
            val state by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
            SideEffect { awake = state.isAtLeast(Lifecycle.State.STARTED) }
            var page by remember { mutableIntStateOf(1) }
            BasicText("Page $page", Modifier.clickable { page++ })
        }
    }

    private object Card : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Unit
    }

    private object Handle : PlaybackServices {
        override fun close() = Unit
    }

    private companion object {
        const val NOW = 0L
    }
}
