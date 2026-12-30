package studio.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.InteractionView
import studio.engine.query.OptionView
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.PlaceId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.PrimaryButton
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.InstalledSurfaces
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.PluginRoutes
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.StoryPhone
import studio.ui.phone.shell.automaticRequest
import studio.ui.phone.shell.mount
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The last line of a scene still stands when the question is known. Here the whole phone is drawn in that moment. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LastLineToolTest {
    private val source =
        NoticeProgram(
            listOf(Op.Scene(PlaceId("hall"), listOf("Outside.")), Op.Narrate(listOf("Inside.")), Op.Ask(FIRST)),
            follow = false,
        )

    /** The app was dead and comes back in the last line. What the first frame shows is made ready before it. */
    @Test
    fun aToolOfThePhoneIsNotOpenAfterARestartInTheLastLine() =
        inTheLastLine("search") { surfaces, frame ->
            surfaces.prepare(frame)
            assertNull(surfaces.mount.controller.state.overlay)
        }

    @Test
    fun aToolOfTheRoomIsOpenInTheFirstFrameAfterARestart() =
        inTheLastLine("plea") { surfaces, frame ->
            surfaces.prepare(frame)
            assertTrue(assertNotNull(surfaces.mount.controller.state.overlay).required)
        }

    /** He was faster than the scene and opened it himself. */
    @Test
    fun aToolOfThePhoneOpenedInTheLastLineCanBePutAway() =
        inTheLastLine("search") { surfaces, frame ->
            surfaces.present(SurfaceRequest("search", assertNotNull(frame.interaction)))
            assertFalse(assertNotNull(surfaces.mount.controller.state.overlay).required)
        }

    @Test
    fun aToolOfThePhoneAskedInTheLastLineWaitsForHim() =
        fromTheFirstLine("search") { view -> assertEquals(CLOSED, view.tool()) }

    @Test
    fun aToolOfTheRoomOpensWhileTheEveningRuns() = fromTheFirstLine("plea") { view -> assertEquals(OPEN, view.tool()) }

    /** The room goes on without him, so he takes it up when he wants to. */
    @Test
    fun aTableThatHeMayLeaveDoesNotJumpAtHim() {
        val none = persistentListOf<OptionView>()
        val table =
            InteractionView(
                FIRST,
                Presentation.TOOL,
                "plea",
                "Which?",
                none,
                null,
                null,
                true,
                FIRST,
                persistentSetOf(),
            )
        assertTrue(table.dismissible)
        assertNull(table.automaticRequest(covered = true))
    }

    private fun fromTheFirstLine(
        tool: String,
        check: (ComposeView) -> Unit,
    ) = playing(tool) { time ->
        phone(time) { view ->
            assertNull(time.director.state.value.interaction)
            time.untilAsked()
            view.settleShell()
            check(view)
        }
    }

    private fun inTheLastLine(
        tool: String,
        check: (InstalledSurfaces, SessionState) -> Unit,
    ) = playing(tool) { time ->
        val frame = time.untilAsked()
        val phone = time.installed()
        val controller = ShellController(PhoneUiState<AppRoute>(locked = false), {}, {}, {})
        val routes = PluginRoutes<AppRoute, SurfaceRequest>({ null }, { _, route -> route.thread }, {})
        val surfaces = InstalledSurfaces(phone, time.scope)
        surfaces.attach(controller.mount(time.director, source.title, routes, phone.services()) {})
        surfaces.mount.host.use { check(surfaces, frame) }
    }

    private fun playing(
        tool: String,
        play: (VirtualDirector<TitleSession, SessionState>) -> Unit,
    ) {
        val asked =
            InteractionDef(Presentation.TOOL, tool, Resolution.COMMIT, "Which?", null, listOf(OptionDef("This")))
        source.session(EpisodePack(source.episode.header, source.episode.ops, listOf(asked))).use { time ->
            time.director.intent(Intent.Unlock())
            time.advance(STEP)
            play(time)
        }
    }

    /** Neither before the question nor after the scene, but in the line between. */
    private fun VirtualDirector<TitleSession, SessionState>.untilAsked(): SessionState {
        repeat(STEPS) {
            if (director.state.value.interaction == null) advance(STEP)
        }
        val frame = director.state.value
        assertNotNull(frame.interaction, "Nobody asked")
        assertNotNull(frame.director.scene, "The scene is over before the question is known")
        return frame
    }

    private fun phone(
        time: VirtualDirector<TitleSession, SessionState>,
        check: (ComposeView) -> Unit,
    ) {
        val installed = time.installed()
        withShell({ StudioTheme(reduceMotion = true) { StoryPhone(installed, { null }, {}, {}) } }, check)
    }

    private fun VirtualDirector<TitleSession, SessionState>.installed(): PhoneInstallation {
        val tools = listOf(Tool("search"), Tool("plea"), Tool("card"))
        return PhoneInstallation(director, source.title, Plugins(emptyList(), tools), clock) { None }
    }

    private fun ComposeView.tool(): List<String> = shellText().filter { it == TOOL }

    private class Tool(
        override val kind: String,
    ) : SurfacePlugin {
        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = PrimaryButton(TOOL, host::dismiss)
    }

    private object None : PlaybackServices {
        override fun close(): Unit = Unit
    }

    private companion object {
        const val FIRST = 0
        const val STEP = 20L
        const val STEPS = 2000
        const val TOOL = "The open tool"
        val OPEN = listOf(TOOL)
        val CLOSED = emptyList<String>()
    }
}
