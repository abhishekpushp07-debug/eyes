package studio.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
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
import studio.ui.phone.shell.LocalToolMemory
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.PluginRoutes
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.Steady
import studio.ui.phone.shell.ToolMemory
import studio.ui.phone.shell.mount
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The home of what he has laid out for the open question (decision 133). The tool here knows nothing of it: one `rememberSaveable`. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ToolMemoryTest {
    private val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
    private val title = checkNotNull(TitlePack.decode(Fixtures.bytes("build/titles/$id/title.pack")).getOrNull())
    private val source = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("build/titles/$id/s1/e03.pack")).getOrNull())
    private lateinit var laid: MutableIntState
    private var process by mutableStateOf(Process(SaveableStateRegistry(null) { true }))
    private val memory get() = process.memory

    /** The activity and what the app holds above every phone. */
    private class Process(
        val saved: SaveableStateRegistry,
        val memory: ToolMemory = ToolMemory(),
    )

    @Test
    fun anotherPhoneInHisHandTakesNothingOffTheTable() =
        atTheTool { time, view, inHand ->
            laid.intValue = MARKS
            for (round in FIRST..MARKS) {
                inHand.value = null
                view.settleShell()
                inHand.value = phone(time)
                view.settleShell()
                assertEquals(MARKS, laid.intValue, "phone $round")
            }
        }

    @Test
    fun aNewProcessFindsWhatTheActivitySaved() =
        atTheTool { time, view, inHand ->
            laid.intValue = MARKS
            for (open in listOf(true, false)) {
                if (!open) inHand.value = null
                view.settleShell()
                val kept = process.saved.performSave()
                inHand.value = null
                process = Process(SaveableStateRegistry(kept) { true })
                view.settleShell()
                inHand.value = phone(time)
                view.settleShell()
                assertEquals(MARKS, laid.intValue, if (open) "ended with the tool open" else "ended with the tool away")
            }
        }

    @Test
    fun aQuestionThatIsOverLeavesNothingBehind() =
        atTheTool { time, view, _ ->
            laid.intValue = MARKS
            view.settleShell()
            assertTrue(remembered().isNotEmpty())
            time.director.intent(Intent.Play(Input.Choose(NONE, NONE)))
            time.advanceUntilIdle()
            view.settleShell()
            val frame = time.director.state.value
            assertTrue(remembered().isEmpty(), "${remembered()}, question ${frame.interaction?.index}, ${frame.status}")
        }

    @Test
    fun aStoryThatIsBegunAgainFindsAnEmptyTable() =
        atTheTool { time, view, inHand ->
            val frame = time.director.state.value
            val ways: List<() -> Unit> =
                listOf(
                    { memory.forget(title.manifest.id) },
                    { memory.follow(time.director, frame.copy(playback = frame.playback.inc())) },
                )
            for (again in ways) {
                for (stillOpen in listOf(false, true)) {
                    laid.intValue = MARKS
                    if (!stillOpen) inHand.value = null
                    view.settleShell()
                    again()
                    inHand.value = null
                    view.settleShell()
                    inHand.value = phone(time)
                    view.settleShell()
                    assertEquals(
                        NONE,
                        laid.intValue,
                        if (stillOpen) "begun again under the open tool" else "with the tool away",
                    )
                }
            }
        }

    /** Films, photos and rooms that he opened himself. The first of thirty-three is the one that nobody has looked at for longest. */
    @Test
    fun aPageStaysForThePlaybackUntilThirtyTwoOthersCameAfterIt() =
        session().use { time ->
            val open = mutableStateOf<String?>(null)
            withShell({
                open.value?.let { name ->
                    key(Steady(Any())) {
                        memory.Page(time.director.state.value, name) {
                            laid =
                                rememberSaveable { mutableIntStateOf(NONE) }
                        }
                    }
                }
            }) { view ->
                fun visit(name: String): Int {
                    open.value = name
                    view.settleShell()
                    val found = laid.intValue
                    laid.intValue = MARKS
                    open.value = null
                    view.settleShell()
                    return found
                }
                assertEquals(NONE, visit("film:0"))
                memory.follow(time.director, time.director.state.value)
                assertEquals(MARKS, visit("film:0"))
                for (other in FIRST until MOST) assertEquals(NONE, visit("film:$other"))
                assertEquals(MARKS, visit("film:0"))
                assertEquals(NONE, visit("film:$MOST"))
                assertEquals(NONE, visit("film:1"), "the oldest went")
                assertEquals(MARKS, visit("film:0"))
            }
        }

    /** Everything of ours that the activity would save now. */
    private fun remembered(): Map<*, *> =
        process.saved
            .performSave()
            .getValue("studio.tools")
            .single() as Map<*, *>

    private fun atTheTool(
        game: (VirtualDirector<TitleSession, SessionState>, ComposeView, MutableState<InstalledSurfaces?>) -> Unit,
    ) = session().use { time ->
        time.director.intent(Intent.SetPace(Pace.INSTANT))
        time.director.intent(Intent.Unlock())
        time.director.intent(Intent.Focus(context))
        time.advanceUntilIdle()
        val inHand = mutableStateOf<InstalledSurfaces?>(phone(time))
        withShell({
            CompositionLocalProvider(
                LocalSaveableStateRegistry provides process.saved,
                LocalToolMemory provides memory,
            ) {
                memory.SavedWithTheActivity()
                inHand.value?.let { surfaces ->
                    // Every phone and every process has new objects, and Compose makes its names of them.
                    key(Steady(surfaces), Steady(process)) {
                        surfaces.observe()
                        surfaces.mount.controller.state.overlay
                            ?.let { surfaces.draw(it) }
                    }
                }
            }
        }) { view ->
            view.settleShell()
            assertEquals(NONE, laid.intValue)
            game(time, view, inHand)
        }
    }

    /** A phone that is drawn for the first time. */
    private fun phone(time: VirtualDirector<TitleSession, SessionState>): InstalledSurfaces {
        val plugins = Plugins(emptyList(), listOf(Tool(PAGE), Tool("card")))
        val phone = PhoneInstallation(time.director, title, plugins, time.clock) { Services }
        val controller = ShellController(PhoneUiState<AppRoute>(locked = false), {}, {}, {})
        val routes = PluginRoutes<AppRoute, SurfaceRequest>({ null }, { _, route -> route.thread }, {})
        return InstalledSurfaces(phone, time.scope).also {
            it.attach(controller.mount(time.director, title, routes, phone.services()) {})
            it.mount.host.nav
                .open(context.id, AppRoute(context.id))
        }
    }

    private val context =
        OpContext.InApp(
            title.manifest.apps
                .first { it.kind == "chat" }
                .id,
        )

    private fun session(): VirtualDirector<TitleSession, SessionState> {
        val asked = source.interactions[source.ops.firstNotNullOf { it as? Op.Ask }.interaction]
        val page = InteractionDef(Presentation.CARD, PAGE, Resolution.COMMIT, "Who?", null, asked.options)
        val pack =
            EpisodePack(
                source.header,
                listOf(Op.Enter(context), Op.Ask(NONE), Op.Lock("End", true)),
                listOf(page),
                source.pages,
            )
        return VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        )
    }

    private inner class Tool(
        override val kind: String,
    ) : SurfacePlugin {
        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) {
            laid = rememberSaveable { mutableIntStateOf(NONE) }
        }
    }

    private object Services : PlaybackServices {
        override fun close() = Unit
    }

    private companion object {
        const val PAGE = "page"
        const val NONE = 0
        const val FIRST = 1
        const val MARKS = 3
        const val MOST = 32
    }
}
