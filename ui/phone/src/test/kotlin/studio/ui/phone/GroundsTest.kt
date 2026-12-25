package studio.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.plugin.LocalReadingPage
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneTools
import studio.ui.phone.shell.StoryPhone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val SETTLE = 48
private const val NOW = 0L
private const val FIRST_ROW = 1
private const val MORNING = 360L

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
internal class GroundsTest {
    private object Services : PlaybackServices {
        override fun close() = Unit
    }

    private object Card : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Unit
    }

    /** No line crosses the home screen: its wallpaper goes on behind the status line and both bars. */
    @Test
    fun theHomeScreenIsOneGroundFromEdgeToEdge() {
        val message = Op.Say(sender, Body.Text("Incoming"), StoryInstant(MORNING))
        val script = NoticeProgram(listOf(Op.Enter(chat), message), follow = true)
        script.session().use { time ->
            val owner = time.director
            time.advanceUntilIdle()
            val overPage = mutableSetOf<Boolean>()
            val tools = PhoneTools(time.clock, dock = { overPage += LocalReadingPage.current })
            val phone = PhoneInstallation(owner, script.title, Plugins(emptyList(), listOf(Card)), tools) { Services }
            withShell({
                StudioTheme(reduceMotion = true) { StoryPhone(phone, { null }, {}, {}) }
                phoneInsets(camera = false)
            }) { view ->
                val unlock =
                    view.shellNodes().firstNotNullOf { node ->
                        node.config.getOrNull(SemanticsActions.OnClick)?.takeIf { it.label == "Unlock" }
                    }
                assertTrue(unlock.action?.invoke() == true)
                time.advance(NOW)
                view.settleShell(SETTLE)
                assertTrue(view.shellNodes().any { it.config.getOrNull(SemanticsActions.OnClick)?.label == "Home" })
                assertEquals(setOf(false), overPage)
                view.checkGround(more = (FIRST_ROW until view.height).toList().toIntArray())
            }
        }
    }

    /** Only a phone that can blur gives the shade a brightness of its own. */
    @Test
    fun theFrostedShadeReachesTheEdgesOfTheGlass() {
        val message = Op.Say(sender, Body.Text("Incoming"))
        val script = NoticeProgram(listOf(Op.Enter(chat), message, message), follow = true)
        script.session().use { time ->
            val owner = time.director
            time.advanceUntilIdle()
            val phone =
                PhoneInstallation(owner, script.title, Plugins(emptyList(), listOf(Card)), time.clock) { Services }
            withShell({
                CompositionLocalProvider(LocalDeviceTier provides DeviceTier.HIGH) {
                    StudioTheme(reduceMotion = true) { StoryPhone(phone, { null }, {}, {}) }
                }
                phoneInsets(camera = false)
            }) { view ->
                owner.intent(
                    Intent.Unlock(
                        owner.state.value.director.notices
                            .single(),
                    ),
                )
                time.advance(NOW)
                view.settleShell()
                val pull =
                    view.shellNodes().firstNotNullOf { node ->
                        node.config.getOrNull(SemanticsActions.CustomActions)?.find { it.label == "Notifications" }
                    }
                assertTrue(pull.action())
                view.settleShell(SETTLE)
                assertTrue("No notifications" in view.shellText())
                view.checkGround()
            }
        }
    }
}
