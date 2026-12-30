package studio.app.book3

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Picture
import android.os.Looper
import android.view.ViewGroup.LayoutParams
import androidx.activity.ComponentActivity
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.core.view.allViews
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import studio.app.PlaybackTools
import studio.app.PluginWiring
import studio.app.ProofLinks
import studio.apps.chat.ChatServices
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.Words
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.surfaces.search.SearchFeedback
import studio.testkit.VirtualDirector
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.lock.EpisodePhone
import studio.ui.phone.plugin.AudioServices
import studio.ui.phone.plugin.AudioSlot
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.shell.MessageLinks
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.ShellCueOverrides
import java.io.File
import java.lang.reflect.Proxy
import java.time.Duration
import kotlin.coroutines.ContinuationInterceptor

/** The whole phone of the app around an [Evening], in one language. First the story, then the screen. */
internal class EveningPhone(
    language: String,
    private val evening: Evening = Evening(),
    change: (EpisodePack) -> EpisodePack = { it },
) : AutoCloseable {
    val words = Words.of(language)
    private val title = evening.title(language)
    private val pack = change(evening.episode(title))
    private var step = Vm.run(pack, World.start(title, pack, evening.carry))
    private val time =
        VirtualDirector(
            { scope, clock ->
                val worker = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, carry = evening.carry, dispatcher = worker)
            },
            { it.state },
        )
    private val owner = time.director

    /** What the story has come to, as every screen sees it. */
    val state: SessionState get() = owner.state.value
    private val clock = BroadcastFrameClock()
    private val ui = CoroutineScope(Dispatchers.Main.immediate + clock)
    private val recomposer = Recomposer(ui.coroutineContext)
    private val window = Robolectric.buildActivity(ComponentActivity::class.java).setup()
    private var elapsed = Duration.ZERO
    val screen = ComposeView(window.get())

    init {
        ui.launch { recomposer.runRecomposeAndApplyChanges() }
        owner.intent(Intent.SetPace(Pace.INSTANT))
        follow()
    }

    /** Answers quietly until the question with this number stands there. */
    fun until(number: Int) {
        while (question() != number) play(Input.Choose(question(), evening.quiet))
    }

    private fun question(): Int {
        while (step.block == Block.NeedsSend) play(Input.Send)
        return (step.block as Block.NeedsChoice).interaction
    }

    private fun play(input: Input) {
        step = checkNotNull(Vm.apply(pack, step.world, input).getOrNull())
        owner.intent(Intent.Play(input))
        follow()
    }

    /** Goes along with the story, from one conversation to the next, until it waits for the player. */
    private fun follow() {
        repeat(NOTICES) {
            time.advanceUntilIdle()
            val now = state.director
            when {
                now.locked -> owner.intent(Intent.Unlock(now.notices.lastOrNull()))
                now.mode == DirectorMode.WAITING_FOCUS -> owner.intent(Intent.Focus(now.notices.last().context))
                else -> return
            }
        }
        error("The story does not come to rest")
    }

    /** What apps and tools call each other. A player never sees one of these names. */
    var kinds: Set<String> = emptySet()
        private set

    /** The tool that this phone does without. */
    var missing: String? = null

    private fun plugins(at: PlayingTitle): Plugins {
        val all = PluginWiring.install(at)
        kinds = (all.apps.keys + all.surfaces.keys).toSet()
        return Plugins(
            all.apps.keys.mapNotNull(all::app),
            (all.surfaces.keys - setOfNotNull(missing)).map(all::surface),
        )
    }

    /** Puts what has come so far behind the player: read, and without a notice over the screen. */
    private fun read(thread: ThreadId?) {
        val now = state
        val last =
            thread?.let(OpContext::InThread)?.let {
                now.view
                    .items(it)
                    .lastOrNull()
                    ?.seq
            }
        if (thread != null && last != null) owner.intent(Intent.Read(thread, last, now.playback))
        for (notice in now.director.notices) notice.seq?.let { owner.intent(Intent.DismissNotice(now.playback, it)) }
    }

    /** Draws the phone with [thread] of [app] open, or with the list of its conversations. */
    fun show(
        thread: String?,
        dark: Boolean,
        app: String = "talk",
    ) {
        val here = thread?.let(::ThreadId)
        read(here)
        owner.intent(Intent.View(ViewState(route = "app/$app", openThread = here)))
        time.advanceUntilIdle()
        val dispatcher = checkNotNull(time.scope.coroutineContext[ContinuationInterceptor])
        val tools = PlaybackTools(MessageLinks(), dispatcher, SearchFeedback(owner))
        val at = PlayingTitle(title, pack, owner, tools, ProofLinks(owner, tools.links::openEvidence))
        val phone =
            PhoneInstallation(owner, title, plugins(at), time.clock) {
                ChatServices(owner, pack, Silent, Silent)
            }
        screen.setParentCompositionContext(recomposer)
        window.get().setContentView(screen, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        screen.setContent {
            StudioTheme(title.manifest.phone, dark, reduceMotion = true) {
                CompositionLocalProvider(LocalStudioLexicon provides words) {
                    AroundPhone(at) { EpisodePhone(phone, { null }, {}, {}, ShellCueOverrides()) }
                }
            }
        }
        settle()
    }

    fun settle() =
        repeat(SETTLE) {
            time.advance(FRAME_MS)
            Snapshot.sendApplyNotifications()
            shadowOf(Looper.getMainLooper()).idleFor(FRAME)
            elapsed += FRAME
            clock.sendFrame(elapsed.toNanos())
            shadowOf(Looper.getMainLooper()).idle()
        }

    fun nodes(): List<SemanticsNode> =
        screen.allViews
            .filterIsInstance<RootForTest>()
            .flatMap { it.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true) }
            .toList()

    fun said(): List<String> = nodes().map { it.said() }.filter(String::isNotEmpty)

    /** The one button that says [label], and nothing else on top of it. */
    fun press(label: String) {
        val buttons = nodes().filter { SemanticsActions.OnClick in it.config && it.said() == label }
        val button = checkNotNull(buttons.singleOrNull()) { "No single \"$label\" in ${said()}" }
        check(button.config[SemanticsActions.OnClick].action?.invoke() == true) { label }
        settle()
    }

    /** The finger stays on what says [words]. */
    fun hold(words: String) {
        val message = nodes().single { SemanticsActions.OnLongClick in it.config && words in it.said() }
        check(message.config[SemanticsActions.OnLongClick].action?.invoke() == true) { words }
        settle()
    }

    /** Down to the newest message, as a player who has read along. */
    fun toTheEnd() {
        val list = nodes().single { SemanticsActions.ScrollToIndex in it.config }
        check(list.config[SemanticsActions.ScrollToIndex].action?.invoke(NEWEST) == true)
        settle()
    }

    private fun SemanticsNode.said(): String =
        config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
            ?: config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text }

    fun save(name: String) {
        val drawn =
            object : Picture() {
                override fun getWidth() = screen.width

                override fun getHeight() = screen.height

                override fun requiresHardwareAcceleration() = true

                override fun draw(canvas: Canvas) = screen.draw(canvas)
            }
        val file = File("build/reports/${evening.reports}/$name.png")
        file.parentFile?.mkdirs()
        val frame = Bitmap.createBitmap(drawn, screen.width, screen.height, Bitmap.Config.ARGB_8888)
        file.outputStream().use { check(frame.compress(Bitmap.CompressFormat.PNG, QUALITY, it)) }
        frame.recycle()
    }

    override fun close() {
        screen.disposeComposition()
        recomposer.cancel()
        ui.cancel()
        window.close()
        time.close()
    }

    /** No picture and no voice is sent on this evening. */
    private object Silent : PhotoServices, AudioServices {
        override val images: PhotoSlot = unused()
        override val audio: AudioSlot = unused()

        override fun close() = Unit

        private inline fun <reified T> unused(): T =
            Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, call, _ ->
                error("Nobody sends anything here that needs ${call.name}")
            } as T
    }

    private companion object {
        const val NEWEST = 0
        const val NOTICES = 256
        const val QUALITY = 100
        const val SETTLE = 40
        const val FRAME_MS = 16L
        val FRAME: Duration = Duration.ofMillis(FRAME_MS)
    }
}
