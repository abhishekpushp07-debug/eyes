package studio.ui.phone

import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.query.NotebookReader
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PagePart
import studio.script.model.ir.Presentation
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
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.PluginRoutes
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.mount
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class NotebookSurfaceTest {
    private val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
    private val root = "build/titles/$id"
    private val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$root/title.pack")).getOrNull())
    private val source = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$root/s1/e03.pack")).getOrNull())
    private val page = source.ops.filterIsInstance<Op.Page>().single()
    private val ask = source.ops[source.ops.indexOf(page).inc()] as Op.Ask

    @Test
    fun theEpisodeThreeQuestionBelongsOnlyToTheSignedPage() {
        val entered =
            source.ops
                .takeWhile { it != page }
                .filterIsInstance<Op.Enter>()
                .last()
        val notebook = title.manifest.apps.single { it.kind == "ledger" }
        val ledger = OpContext.InApp(notebook.id)
        assertEquals(ledger, entered.context)
        checkPrompt(ledger, inline = true)
        // The same question away from a page must reach the normal phone overlay.
        val other = title.manifest.apps.first { it.kind == "chat" }
        checkPrompt(OpContext.InApp(other.id), inline = false)
    }

    private fun checkPrompt(
        context: OpContext.InApp,
        inline: Boolean,
    ) {
        val ops = listOfNotNull(Op.Enter(context), page.takeIf { inline }, ask)
        val pack = EpisodePack(source.header, ops, source.interactions, source.pages)
        session(pack).use { time ->
            val owner = time.director
            owner.intent(Intent.SetPace(Pace.INSTANT))
            owner.intent(Intent.Unlock())
            owner.intent(Intent.Focus(context))
            time.advanceUntilIdle()
            val reader = NotebookReader(owner, title.manifest)
            if (inline) {
                val edit = assertNotNull(reader.page(owner.state.value))
                val blanks =
                    source.pages[page.page]
                        .lines
                        .flatten()
                        .filterIsInstance<PagePart.Blank>()
                owner.intent(Intent.Play(Input.Fill(edit.number, List(blanks.size) { FIRST })))
                time.advanceUntilIdle()
                assertEquals(page.page, reader.signed(owner.state.value).single().number)
            }
            val frame = owner.state.value
            val prompt = assertNotNull(frame.interaction)
            assertEquals(ask.interaction, prompt.index)
            assertEquals(Presentation.CARD, prompt.present)
            assertEquals(context, frame.decisionContext)
            assertEquals(if (inline) prompt else null, reader.inline(frame))
            time.checkOverlay(context, if (inline) null else prompt.index.toString())
        }
    }

    private fun VirtualDirector<TitleSession, SessionState>.checkOverlay(
        context: OpContext.InApp,
        expected: String?,
    ) {
        val plugins = Plugins(emptyList(), listOf(Card))
        val phone = PhoneInstallation(director, title, plugins, clock) { Services }
        val controller = ShellController(PhoneUiState<AppRoute>(locked = false), {}, {}, {})
        val routes = PluginRoutes<AppRoute, SurfaceRequest>({ null }, { _, route -> route.thread }, {})
        val pages = InstalledSurfaces(phone, scope)
        pages.attach(controller.mount(director, title, routes, phone.services()) {})
        pages.mount.host.use { host ->
            host.nav.open(context.id, AppRoute(context.id))
            withShell({ pages.observe() }) { view ->
                view.settleShell()
                assertEquals(expected, controller.state.overlay?.key)
            }
        }
    }

    private fun session(pack: EpisodePack): VirtualDirector<TitleSession, SessionState> =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        )

    private object Card : SurfacePlugin {
        override val kind = "card"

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
        const val FIRST = 0
    }
}
