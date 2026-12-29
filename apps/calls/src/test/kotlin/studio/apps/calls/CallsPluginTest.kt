package studio.apps.calls

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.CallState
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.call
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** The room on a real session: a ring from the pack, a hand on the control, and what the journal says afterwards. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CallsPluginTest {
    private val me = Contact(ContactId("me"), "Me", kind = ContactKind.ME)
    private val ravi = Contact(ContactId("ravi"), "Ravi")
    private val chat = thread("chat", ThreadKind.CHAT)
    private val line = thread("call-ravi", ThreadKind.CALL)
    private val manifest = TitleManifest(TitleId("calls"), "Calls", FIRST, EngineApi.CURRENT, seasons = emptyList())
    private val title =
        TitlePack(
            manifest,
            Cast(listOf(me, ravi), listOf(chat, line)),
            emptyMap(),
            CatalogEntry(manifest.id, manifest.name, FIRST, "", null, emptyList(), EngineApi.CURRENT),
            emptyMap(),
            emptyMap(),
            release = false,
        )

    @Test
    fun answeringAPlainRingIsNoDecisionAndPutsTheCallInFront() =
        ringing(asks = false) { session ->
            tap("Decline")
            assertIs<CallState.Ringing>(session.state.value.call)
            tap("Answer")
            assertEquals(emptyList(), session.answers())
            assertEquals(OpContext.InThread(line.id), session.state.value.director.focus)
        }

    @Test
    fun answeringAChoiceSendsItOnceAndPutsTheCallInFront() =
        ringing(asks = true) { session ->
            tap("Answer")
            assertEquals(OpContext.InThread(line.id), session.state.value.director.focus)
            tap("Answer")
            assertEquals(listOf("Yes"), session.answers())
        }

    @Test
    fun decliningSendsTheOtherOptionAndLeavesThePhoneWhereItWas() =
        ringing(asks = true) { session ->
            val before = session.state.value.director.focus
            tap("Decline")
            assertEquals(listOf("No"), session.answers())
            assertEquals(before, session.state.value.director.focus)
        }

    private fun TitleSession.answers(): List<String> {
        val chats = title.cast.threads.flatMap { state.value.view.items(OpContext.InThread(it.id)) }
        return chats.filterIsInstance<Item.Bubble>().filter { it.from == me.id }.map {
            assertIs<Body.Text>(
                it.body,
            ).text
        }
    }

    /** The phone and the story keep their own clocks. Both have to move before a tap is felt on the other side. */
    private inner class Scene(
        private val phone: CallPhone,
        private val story: VirtualDirector<TitleSession, SessionState>,
    ) {
        fun tap(name: String) {
            phone.push(name)
            story.advance(A_BREATH_MS)
            phone.advance(AWAKE_MS)
        }
    }

    private fun ringing(
        asks: Boolean,
        play: Scene.(TitleSession) -> Unit,
    ) {
        val story =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, title, episode(asks), clock, dispatcher = dispatcher)
                },
                { it.state },
            )
        story.use { time ->
            val session = time.director
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(OpContext.InThread(chat.id)))
            while (session.state.value.call !is CallState.Ringing ||
                (asks && session.state.value.interaction == null)
            ) {
                time.advance(STEP_MS)
                check(time.nowMs < TOO_LONG_MS) { "Nobody rings" }
            }
            SessionPhoneHost<AppRoute, SurfaceRequest, Any>(session, title, Nowhere, Unit) {}.use { host ->
                val plugin = CallsPlugin(session)
                onPhone({ StudioTheme { plugin.Call(host, open = true) {} } }) {
                    advance(AWAKE_MS)
                    node("Answer")
                    Scene(this, time).play(session)
                }
            }
        }
    }

    private fun episode(asks: Boolean): EpisodePack {
        val ring = SysEvent("call.incoming", mapOf("kind" to "voice", "who" to ravi.name))
        val end = SysEvent("call.ended", mapOf("who" to ravi.name, "dur" to "0 min 20 sec"))
        val ops =
            listOfNotNull(
                Op.Enter(OpContext.InThread(chat.id)),
                Op.Say(ravi.id, Body.Text("Pick up")),
                Op.Sys(ring),
                Op.Ask(QUESTION).takeIf { asks },
                Op.Enter(OpContext.InThread(line.id)),
                Op.Say(ravi.id, Body.Text("At last.")),
                Op.Sys(end),
                Op.Lock("Night", true),
            )
        val options =
            listOf(
                "Yes",
                "No",
            ).map { OptionDef(it, say = it, outcome = listOf(Op.Say(me.id, Body.Text(it)))) }
        val question = InteractionDef(Presentation.DIALOG, null, Resolution.COMMIT, "Take it?", null, options)
        val roles = JsonArray(listOf(JsonPrimitive("answer"), JsonPrimitive("decline")))
        val direction = mapOf("choice.${ops.indexOf(Op.Ask(QUESTION))}" to JsonObject(mapOf("call" to roles)))
        val header = PackHeader(manifest.id, SeasonId("s1"), FIRST, "One", StoryDate(YEAR, FIRST, FIRST), "")
        return if (asks) EpisodePack(header, ops, listOf(question), direction = direction) else EpisodePack(header, ops)
    }

    private fun thread(
        id: String,
        kind: ThreadKind,
    ) = ThreadDef(ThreadId(id), id, kind, "Ravi", AppId("chat"), listOf(ravi.id))

    private object Nowhere : PhoneNavigator<AppRoute, SurfaceRequest> {
        override fun open(
            app: AppId,
            route: AppRoute,
        ) = Unit

        override fun push(route: AppRoute) = Unit

        override fun back() = Unit

        override fun home() = Unit

        override fun showSurface(request: SurfaceRequest) = Unit
    }

    private companion object {
        const val FIRST = 1
        const val YEAR = 2026
        const val QUESTION = 0
        const val A_BREATH_MS = 2_000L
        const val STEP_MS = 50L
        const val AWAKE_MS = 480L
        const val TOO_LONG_MS = 60_000L
    }
}
