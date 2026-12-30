package studio.ui.phone

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.InstalledSurfaces
import studio.ui.phone.shell.Overlay
import studio.ui.phone.shell.PageBackHandler
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.PluginRoutes
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.mount
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ToolBackTest {
    private val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
    private val title = checkNotNull(TitlePack.decode(Fixtures.bytes("build/titles/$id/title.pack")).getOrNull())
    private val source = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("build/titles/$id/s1/e03.pack")).getOrNull())
    private var taken = 0

    /** A page that takes Back from its first frame on, like the envelope that he has opened. */
    @Test
    fun aToolThatTakesBackGetsItBeforeThePhone() =
        backOver(PAGE) { _, overlay ->
            assertTrue(overlay.coversContext)
            assertEquals(ONE, taken)
        }

    /** Without the phone behind it Back would leave the whole game in the middle of a question. */
    @Test
    fun aPageThatKnowsNothingOfBackLeavesItToThePhone() =
        backOver(SILENT) { activity, overlay ->
            assertTrue(overlay.coversContext)
            assertFalse(activity.isFinishing)
        }

    /** A sheet lies over the phone and is put away by the phone, whatever is drawn in it. */
    @Test
    fun aSheetDoesNotGetBackBeforeThePhone() =
        backOver(null) { activity, overlay ->
            assertFalse(overlay.coversContext)
            assertEquals(NONE, taken)
            assertFalse(activity.isFinishing)
        }

    private fun backOver(
        tool: String?,
        check: (ComponentActivity, Overlay) -> Unit,
    ) = session(tool).use { time ->
        time.director.intent(Intent.SetPace(Pace.INSTANT))
        time.director.intent(Intent.Unlock())
        time.director.intent(Intent.Focus(context))
        time.advanceUntilIdle()
        val plugins = Plugins(emptyList(), listOf(Page(PAGE), Page("card"), Silent))
        val phone = PhoneInstallation(time.director, title, plugins, time.clock) { Services }
        val controller = ShellController(PhoneUiState<AppRoute>(locked = false), {}, {}, {})
        val routes = PluginRoutes<AppRoute, SurfaceRequest>({ null }, { _, route -> route.thread }, {})
        val surfaces = InstalledSurfaces(phone, time.scope)
        surfaces.attach(controller.mount(time.director, title, routes, phone.services()) {})
        surfaces.mount.host.use { host ->
            host.nav.open(context.id, AppRoute(context.id))
            withShell({
                surfaces.observe()
                controller.state.overlay?.let { surfaces.draw(it) }
            }) { view ->
                view.settleShell()
                val activity = view.context as ComponentActivity
                val overlay = assertNotNull(controller.state.overlay)
                activity.onBackPressedDispatcher.onBackPressed()
                check(activity, overlay)
            }
        }
    }

    private val context =
        OpContext.InApp(
            title.manifest.apps
                .first { it.kind == "chat" }
                .id,
        )

    private fun session(tool: String?): VirtualDirector<TitleSession, SessionState> {
        val asked = source.interactions[source.ops.firstNotNullOf { it as? Op.Ask }.interaction]
        val page = InteractionDef(Presentation.CARD, tool, Resolution.COMMIT, "Who?", null, asked.options)
        val pack = EpisodePack(source.header, listOf(Op.Enter(context), Op.Ask(NONE)), listOf(page), source.pages)
        return VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        )
    }

    private inner class Page(
        override val kind: String,
    ) : SurfacePlugin {
        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = PageBackHandler { taken++ }
    }

    private object Silent : SurfacePlugin {
        override val kind: String = SILENT

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Unit
    }

    private object Services : PlaybackServices {
        override fun close() = Unit
    }

    private companion object {
        const val PAGE = "page"
        const val SILENT = "silent"
        const val NONE = 0
        const val ONE = 1
    }
}
