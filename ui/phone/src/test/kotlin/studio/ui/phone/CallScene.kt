package studio.ui.phone

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.serialization.json.JsonObject
import org.robolectric.android.controller.ActivityController
import studio.engine.session.CallState
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.engine.session.call
import studio.kernel.ThreadId
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Pressable
import studio.ui.kit.icons.Icons
import studio.ui.phone.call.CallSlot
import studio.ui.phone.call.LocalCallErrand
import studio.ui.phone.call.LocalCallSlot
import studio.ui.phone.call.LocalCalling
import studio.ui.phone.glass.Glass
import studio.ui.phone.glass.LocalGlass
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PageBackHandler
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.test.assertEquals

internal const val CALL_ROOM = "The room of the call"
internal const val CALL_BUTTON = "Call Jo"
internal const val OPEN_CHAT = "Conversation"
internal const val TAPE_STOPS = "It stops here"
internal const val TAPE_WRONG = "It never stops"
internal const val TAPE_MARK = "Marks:"
internal const val TAPE_RUNS = "It runs"
internal const val REEL = "Reel"
internal const val REEL_RUNS = "The reel runs"
private const val FIRST = 0
private const val TURNS = 6
private const val FRAMES = 4
private const val STEP_MS = 50L
private const val NOW = 0L
private const val BACK = "Back to the call with Jo Carter"
internal const val A_MINUTE_MS = 60_000L
private const val TOO_LONG_MS = 120_000L

internal val joLine = OpContext.InThread(ThreadId("call-jo"))
private val callLines =
    listOf(ThreadDef(joLine.id, "Jo", ThreadKind.CALL, "Jo", NoticePlayback.app, listOf(NoticePlayback.sender)))

/** A phone with a real session and one call in it. Only the room itself is a stand-in. */
internal class CallScene(
    val activity: ActivityController<ComponentActivity>,
    val view: ComposeView,
    private val time: VirtualDirector<TitleSession, SessionState>,
    /** Each look at the room, true when it was open. It is there also when nobody sees it: the phone goes on ringing. */
    val looks: List<Boolean>,
) {
    val owner = time.director
    val state get() = owner.state.value

    fun settle() {
        repeat(TURNS) {
            time.advance(STEP_MS)
            view.settleShell(FRAMES)
        }
    }

    fun pass(ms: Long) = repeat((ms / STEP_MS).toInt()) { time.advance(STEP_MS) }.also { settle() }

    fun until(there: () -> Boolean) {
        val from = time.nowMs
        while (!there()) {
            time.advance(STEP_MS)
            view.settleShell(FRAMES)
            check(time.nowMs - from < TOO_LONG_MS) { "It never comes: ${state.director}" }
        }
    }

    fun untilCall() = until { state.call is CallState.Ringing }.also { settle() }

    /** All that the engine knows of what he did and of where the story stands. */
    fun story() = state.run { listOf(committedInputs, call, interaction, director.revealed) }

    fun shown() = view.shellText().filter { it == CALL_ROOM || it == OPEN_CHAT }

    /** Everywhere he was while this happened, also where he was for a moment only. */
    fun places(act: () -> Unit): Set<OpContext?> {
        val places = mutableSetOf<OpContext?>()
        time.observe(owner.state) { places += it.director.focus }
        act()
        return places
    }

    fun press() {
        activity.get().onBackPressedDispatcher.onBackPressed()
        settle()
    }

    fun chip(words: String = BACK) = view.shellNodes().firstOrNull { it.noticeDescription() == words }

    fun tapChip(words: String = BACK) {
        val press = checkNotNull(chip(words)).config[SemanticsActions.OnClick].action
        assertEquals(true, press?.invoke())
        settle()
    }
}

internal fun withCall(
    ops: List<Op>,
    locked: Boolean = false,
    direction: Map<String, JsonObject> = emptyMap(),
    around: @Composable (phone: @Composable () -> Unit) -> Unit = { it() },
    play: CallScene.() -> Unit,
) {
    val program = NoticeProgram(ops, follow = true, calls = Calls(callLines, direction))
    program.session().use { time ->
        val owner = time.director
        if (!locked) {
            owner.intent(
                Intent.View(ViewState(route = "app/${NoticePlayback.app.value}", openThread = NoticePlayback.chat.id)),
            )
            owner.intent(Intent.Unlock())
            owner.intent(Intent.Focus(NoticePlayback.chat))
        }
        time.advance(NOW)
        val plugins = Plugins(listOf(Inbox), listOf(CallCard, Tape))
        val phone = PhoneInstallation(owner, program.title, plugins, time.clock) { Services }
        val heard = mutableListOf<Boolean>()
        val slot: CallSlot = { _, open, leave ->
            heard += open
            if (open) {
                PageBackHandler(leave)
                BasicText(CALL_ROOM)
                LocalCallErrand.current?.let {
                    Pressable(
                        it.go,
                        description = "${it.name}: ${it.asks}",
                    ) { BasicText(it.asks) }
                }
            }
        }
        val glass = Glass(owner)
        withShellActivity({
            CompositionLocalProvider(LocalCallSlot provides slot, LocalGlass provides glass) {
                StudioTheme(reduceMotion = true) { around { StoryPhone(phone, { null }, {}, {}) } }
            }
        }) { activity, view ->
            CallScene(activity, view, time, heard).play()
        }
    }
}

private object Inbox : AppPlugin {
    override val kind = "chat"
    override val defaultIcon get() = Icons.Phone
    override val labelKey = "inbox"

    override fun badge(state: SessionState) = 0

    @Composable
    override fun Screen(
        route: AppRoute,
        host: AppPluginHost,
    ) {
        BasicText(if (route.thread == NoticePlayback.chat.id) OPEN_CHAT else "Inbox")
        var runs by remember { mutableStateOf(false) }
        LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { runs = false }
        Pressable({ runs = true }, description = REEL) { BasicText(if (runs) REEL_RUNS else REEL) }
        val call = LocalCalling.current(NoticePlayback.sender) ?: return
        Pressable(call, description = CALL_BUTTON) { BasicText(CALL_BUTTON) }
    }
}

private object Services : PlaybackServices {
    override fun close() = Unit
}

private object CallCard : SurfacePlugin {
    override val kind = "card"

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) = Unit
}

/** A film of which he has to say where it stops. */
private object Tape : SurfacePlugin {
    override val kind = NoticePlayback.TAPE

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        var marks by remember { mutableIntStateOf(FIRST) }
        var runs by remember { mutableStateOf(true) }
        LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { runs = false }
        Column {
            if (runs) BasicText(TAPE_RUNS)
            Pressable({ host.choose(FIRST) }, description = TAPE_STOPS) { BasicText(TAPE_STOPS) }
            Pressable({ host.choose(FIRST.inc()) }, description = TAPE_WRONG) { BasicText(TAPE_WRONG) }
            Pressable({ marks++ }, description = "$TAPE_MARK $marks") { BasicText(TAPE_MARK) }
        }
    }
}
