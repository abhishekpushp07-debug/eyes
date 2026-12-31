package studio.apps.calls

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.session.CallState
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.call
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
import studio.ui.phone.call.CallErrand
import studio.ui.phone.call.LocalCallErrand
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import kotlin.coroutines.ContinuationInterceptor

/**
 * An episode with one call in it, on a real session behind the real plugin. [tool]: what the question is answered with.
 * [again]: she rings twice, and the second time nobody asks.
 */
internal class CallTale(
    private val tool: String? = null,
    private val choices: List<String> = listOf("Yes", "No"),
    private val again: Boolean = false,
) {
    /** How often he has gone to look. */
    var gone = 0
        private set
    private val errand = CallErrand(ASKS, tool) { gone++ }
    val me = Contact(ContactId("me"), "Me", kind = ContactKind.ME)
    val ravi = Contact(ContactId("ravi"), "Ravi")
    val chat = thread("chat", ThreadKind.CHAT)
    val line = thread("call-ravi", ThreadKind.CALL)
    private val manifest = TitleManifest(TitleId("calls"), "Calls", FIRST, EngineApi.CURRENT, seasons = emptyList())
    val title =
        TitlePack(
            manifest,
            Cast(listOf(me, ravi), listOf(chat, line)),
            emptyMap(),
            CatalogEntry(manifest.id, manifest.name, FIRST, "", null, emptyList(), EngineApi.CURRENT),
            emptyMap(),
            emptyMap(),
            release = false,
        )

    /** The phone and the story keep their own clocks. Both have to move before a tap is felt on the other side. */
    class Scene(
        private val phone: CallPhone,
        private val story: VirtualDirector<TitleSession, SessionState>,
    ) {
        val nowMs: Long get() = story.nowMs

        fun shows(word: String) = phone.nodes().any { word in it.words }

        /** The time that passes on both clocks, in frames, until this is so. */
        fun until(there: () -> Boolean): Long {
            val from = nowMs
            while (!there()) {
                pass(STEP_MS)
                check(nowMs - from < TOO_LONG_MS) { "It never comes" }
            }
            return nowMs - from
        }

        fun pass(ms: Long) {
            repeat((ms / STEP_MS).toInt()) {
                story.advance(STEP_MS)
                phone.advance(STEP_MS)
            }
        }

        fun tap(name: String) {
            phone.push(name)
            pass(AWAKE_MS)
        }
    }

    /** Where a question stands that says nothing about the ring. */
    enum class Sheet { InTheChat, OnTheLine, AtTheEnd }

    @Suppress("LongParameterList") // All but the first and the last have a default.
    fun ringing(
        asks: Boolean,
        seconds: Int? = null,
        sheet: Sheet? = null,
        locked: Boolean = false,
        words: Boolean = true,
        play: Scene.(TitleSession) -> Unit,
    ) {
        val story =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    val pack = episode(asks, seconds, sheet, locked, words)
                    TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
                },
                { it.state },
            )
        story.use { time ->
            val session = time.director
            if (!locked) session.intent(Intent.Unlock())
            session.intent(Intent.Focus(OpContext.InThread(chat.id)))
            while (session.state.value.call !is CallState.Ringing ||
                (asks && sheet != Sheet.AtTheEnd && session.state.value.interaction == null)
            ) {
                time.advance(STEP_MS)
                check(time.nowMs < TOO_LONG_MS) { "Nobody rings" }
            }
            SessionPhoneHost<AppRoute, SurfaceRequest, Any>(session, title, Nowhere, Unit) {}.use { host ->
                val plugin = CallsPlugin(session)
                val room: @Composable () -> Unit = {
                    CompositionLocalProvider(LocalCallErrand provides errand) { plugin.Call(host, open = true) {} }
                }
                onPhone({ StudioTheme { room() } }) {
                    advance(AWAKE_MS)
                    node("Answer")
                    Scene(this, time).play(session)
                }
            }
        }
    }

    /** [seconds]: how long it rings before nobody has answered. Without [words] only the length of the call is told. */
    private fun episode(
        asks: Boolean,
        seconds: Int?,
        sheet: Sheet?,
        locked: Boolean,
        words: Boolean,
    ): EpisodePack {
        val ring = SysEvent("call.incoming", mapOf("kind" to "voice", "who" to ravi.name))
        val end = SysEvent("call.ended", mapOf("who" to ravi.name, "dur" to "0 min 20 sec"))
        val spoken =
            listOf(Op.Enter(OpContext.InThread(line.id))) + HERS.map { Op.Say(ravi.id, Body.Text(it)) } +
                Op.Say(me.id, Body.Text(MINE)) + Op.Say(ravi.id, Body.Text(BYE))
        val ops =
            listOfNotNull(
                Op.Enter(OpContext.InThread(chat.id)),
                // Nobody reads a chat on a locked phone, and the story would wait for him.
                Op.Say(ravi.id, Body.Text("Pick up")).takeUnless { locked },
                Op.Sys(ring),
                Op.Ask(QUESTION).takeIf { asks && (sheet == null || sheet == Sheet.InTheChat) },
                Op.Sys(ring).takeIf { again },
                Op.Enter(OpContext.InThread(line.id)).takeIf { sheet == Sheet.OnTheLine },
                Op.Ask(QUESTION).takeIf { asks && sheet == Sheet.OnTheLine },
                *spoken.takeIf { words }.orEmpty().toTypedArray(),
                Op.Ask(QUESTION).takeIf { asks && sheet == Sheet.AtTheEnd },
                Op.Sys(end),
                Op.Enter(OpContext.InThread(chat.id)),
                Op.Say(ravi.id, Body.Text(LATER)),
                Op.Lock("Night", true),
            )
        val options =
            choices.map { OptionDef(it, say = it, outcome = listOf(Op.Say(me.id, Body.Text(it)))) }
        val present = if (tool == null) Presentation.DIALOG else Presentation.TOOL
        val question = InteractionDef(present, tool, Resolution.COMMIT, ASKS, null, options)
        val roles = JsonArray(listOf(JsonPrimitive("answer"), JsonPrimitive("decline")))
        val clock = seconds?.let { mapOf("deadline" to JsonPrimitive(it), "onTimeout" to JsonPrimitive(SECOND)) }
        val told = JsonObject(mapOf("call" to roles).filter { sheet == null } + clock.orEmpty())
        val direction = mapOf("choice.${ops.indexOf(Op.Ask(QUESTION))}" to told)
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

    companion object {
        val HERS = listOf("At last.", "Listen to me now.", "Are you on your own tonight?")
        const val MINE = "Yes, I am."
        const val BYE = "Then lock the door."
        const val LATER = "Is it shut?"
        const val ASKS = "Take it?"
        private const val SECOND = 1
        private const val FIRST = 1
        private const val YEAR = 2026
        private const val QUESTION = 0
        private const val STEP_MS = 48L
        private const val AWAKE_MS = 480L
        private const val TOO_LONG_MS = 60_000L
    }
}
