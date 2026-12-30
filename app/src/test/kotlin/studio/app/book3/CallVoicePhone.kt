package studio.app.book3

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.robolectric.RuntimeEnvironment
import studio.engine.session.CallState
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.call
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.kernel.Outcome
import studio.media.audio.PackAudio
import studio.media.audio.TitleSound
import studio.platform.Settings
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.testkit.ViewFrames
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import kotlin.coroutines.ContinuationInterceptor

/** The whole call on a phone that can lose its sound: one ring with two ways, two sentences and an end. */
internal abstract class CallVoicePhone : LifecycleOwner {
    override val lifecycle = LifecycleRegistry(this)
    protected val frames = ViewFrames()
    private val title = checkNotNull(TitlePack.decode(Fixtures.bytes("build/titles/mini/title.pack")).getOrNull())
    private val caller =
        title.cast.contacts.first { it.kind == ContactKind.PERSON }
    private val chat =
        OpContext.InThread(
            title.cast.threads
                .first { it.members.contains(caller.id) }
                .id,
        )

    protected fun PackAudio.phase() = runBlocking { playback.first().phase }

    protected inner class Phone(
        val sound: TitleSound,
        private val time: VirtualDirector<TitleSession, SessionState>,
    ) {
        var here by mutableStateOf(true)
        val state get() = time.director.state.value

        fun pass(there: () -> Boolean) {
            val from = time.nowMs
            while (!there()) {
                time.advance(FRAME)
                check(time.nowMs - from < TOO_LONG) { "It never comes: ${state.director}" }
            }
            frames.advance(SECOND)
        }

        fun ring() = pass { state.call is CallState.Ringing && state.interaction != null }

        fun choose(option: Int) {
            time.director.playFrom(state, Input.Choose(checkNotNull(state.interaction).index, option)) { _, _ -> }
            time.advance(FRAME)
            pass { state.call !is CallState.Ringing }
        }

        /** Whether a film could speak now. */
        fun free(): Boolean = sound.lease({}, {})?.close() != null

        fun note(play: (PackAudio) -> Unit) {
            val hash = ContentHash("a".repeat(HASH_DIGITS))
            val slow = Outcome.Ok(Slow())
            PackAudio(sound, lifecycle, title.manifest.id, mapOf(NOTE to hash)) { _, _, _ -> slow }.use(play)
        }
    }

    protected fun phone(play: Phone.() -> Unit) {
        lifecycle.currentState = Lifecycle.State.RESUMED
        val story =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, title, calling(), clock, dispatcher = dispatcher)
                },
                { it.state },
            )
        story.use { time ->
            time.director.intent(Intent.Unlock())
            time.director.intent(Intent.Focus(chat))
            TitleSound(RuntimeEnvironment.getApplication()).use { sound ->
                sound.update(Settings())
                sound.foreground(true)
                val phone = Phone(sound, time)
                frames.mount { view ->
                    view.setContent {
                        CompositionLocalProvider(LocalLifecycleOwner provides this) {
                            if (phone.here) CallVoice(time.director, sound)
                        }
                    }
                    phone.play()
                }
            }
        }
    }

    /** A ring with two ways, two sentences and an end. */
    private fun calling(): EpisodePack {
        val who = "who" to caller.name
        val yes = OptionDef("Yes")
        val no = OptionDef("No")
        val ops =
            listOf(
                Op.Enter(chat),
                Op.Say(caller.id, Body.Text("Pick up")),
                Op.Sys(SysEvent("call.incoming", mapOf("kind" to "voice", who))),
                Op.Ask(ANSWER),
                Op.Sys(SysEvent("call.ended", mapOf(who, "dur" to "0 min 20 sec"))),
                Op.Say(caller.id, Body.Text("Is it shut?")),
                Op.Lock("End", true),
            )
        val roles = JsonObject(mapOf("call" to JsonArray(listOf(JsonPrimitive("answer"), JsonPrimitive("decline")))))
        return EpisodePack(
            checkNotNull(PackCodec.V1.decode(Fixtures.bytes("build/titles/mini/s1/e01.pack")).getOrNull()).header,
            ops = ops,
            interactions =
                listOf(InteractionDef(Presentation.DIALOG, null, Resolution.COMMIT, "Now?", null, listOf(yes, no))),
            direction = mapOf("choice.${ops.indexOf(Op.Ask(ANSWER))}" to roles),
        )
    }

    /** A note that is still being read. */
    private class Slow : InputStream() {
        private val never = CountDownLatch(DECLINE)

        override fun read(): Int {
            never.await()
            return NOTHING
        }
    }

    protected companion object {
        val NOTE = AssetId("note")
        const val FULL = 1f
        const val ANSWER = 0
        const val DECLINE = 1
        const val SECOND = 1_000L
        const val NOTHING = -1
        const val FRAME = 50L
        const val TOO_LONG = 120_000L
        const val HASH_DIGITS = 64
    }
}
