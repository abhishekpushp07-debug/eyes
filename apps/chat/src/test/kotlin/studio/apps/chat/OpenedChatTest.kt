package studio.apps.chat

import androidx.compose.ui.semantics.SemanticsActions
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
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
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The story waits until he opens a conversation. Whatever kind it is, his finger on its row is the answer (AUDIT-6, reach-1). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Noon, and frames for a finger.
internal class OpenedChatTest {
    private val base = ArtworkEpisode()
    private val author =
        base.titlePack.cast.contacts
            .first { it.id != base.start.player }
    private val at = StoryInstant(base.pack.header.date, StoryClock(720))

    @Test fun aChat() = assertAnswers(ThreadKind.CHAT)

    @Test fun aTextMessage() = assertAnswers(ThreadKind.SMS)

    @Test fun anUnknownNumber() = assertAnswers(ThreadKind.UNKNOWN_NUMBER)

    /** It is answered where its page has been read to the end. His finger on the row only opens it. */
    @Test fun aGroupOnlyOpens() = assertEquals(false to 1, touched(ThreadKind.GROUP))

    private fun assertAnswers(kind: ThreadKind) =
        assertEquals(true to 1, touched(kind), "Whether the story has heard him, and how often the page opened")

    private fun touched(kind: ThreadKind): Pair<Boolean, Int> {
        val old =
            base.titlePack.cast.threads
                .single()
        val thread = ThreadDef(old.id, old.written, kind, "Dorn", old.host, old.members)
        val title = base.titlePack.copy(cast = Cast(base.titlePack.cast.contacts, listOf(thread)))
        val there = OptionDef("There", targets = listOf(Target.Thread(thread.id)))
        val asked = InteractionDef(Presentation.ACTION, null, Resolution.COMMIT, "Who wrote?", null, listOf(there))
        val here = OpContext.InThread(thread.id)
        val ops =
            listOf(Op.Enter(here), Op.Say(author.id, Body.Text("The van is back."), at), Op.Ask(0), Op.Lock("", true))
        val pack = EpisodePack(base.pack.header, ops, listOf(asked))
        val opened = mutableListOf<AppRoute>()
        return VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time ->
            val session = time.director
            for (step in listOf(
                Intent.SetPace(Pace.INSTANT),
                Intent.Unlock(),
                Intent.Focus(here),
                Intent.Focus(OpContext.InApp(thread.host)),
            )) {
                session.intent(step)
                time.advanceUntilIdle()
            }
            assertEquals(
                0,
                session.state.value.interaction
                    ?.index,
            )
            val services = InstalledChat(session, title, pack).services
            val host = SessionPhoneHost(session, title, Opened(opened), services) {}
            val app = title.manifest.apps.single { it.id == thread.host }
            val plugin = ChatPlugins.forTitle(title).single { it.kind == app.kind }
            withConversation(content = {
                StudioTheme(reduceMotion = true) { plugin.Screen(AppRoute(app.id), host) }
            }) { view ->
                view.settleChat(24)
                val rows =
                    view.chatNodes().filter { node ->
                        SemanticsActions.OnClick in node.config && "The van is back." in node.chatLabel().orEmpty()
                    }
                assertTrue(rows.isNotEmpty(), "${view.chatNodes().map { it.chatLabel() }}")
                assertTrue(
                    rows
                        .first()
                        .config[SemanticsActions.OnClick]
                        .action
                        ?.invoke() == true,
                )
                time.advanceUntilIdle()
                view.settleChat(24)
                time.advanceUntilIdle()
            }
            host.close()
            (session.state.value.interaction == null) to opened.count { it.thread == thread.id }
        }
    }

    private class Opened(
        private val routes: MutableList<AppRoute>,
    ) : PhoneNavigator<AppRoute, SurfaceRequest> {
        override fun open(
            app: AppId,
            route: AppRoute,
        ) {
            routes.add(route)
        }

        override fun push(route: AppRoute) {
            routes.add(route)
        }

        override fun back() = Unit

        override fun home() = Unit

        override fun showSurface(request: SurfaceRequest) = Unit
    }
}
