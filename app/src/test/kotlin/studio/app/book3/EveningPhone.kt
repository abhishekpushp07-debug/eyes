package studio.app.book3

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.TestDispatcher
import studio.app.PlaybackTools
import studio.app.PluginWiring
import studio.app.ProofLinks
import studio.apps.chat.ChatServices
import studio.engine.director.DirectorMode
import studio.engine.director.Notice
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
import studio.script.model.pack.TitlePack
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
import studio.ui.phone.shell.LocalToolMemory
import studio.ui.phone.shell.MessageLinks
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneTools
import studio.ui.phone.shell.ShellCueOverrides
import studio.ui.phone.shell.ToolMemory
import java.io.File
import java.lang.reflect.Proxy
import kotlin.coroutines.ContinuationInterceptor

/** The whole phone of the app around an [Evening], in one language. The player reads what comes and presses what he sees. */
internal class EveningPhone(
    language: String,
    private val evening: Evening = Evening(),
    change: (EpisodePack) -> EpisodePack = { it },
    disk: EveningDisk? = null,
) : AutoCloseable {
    val words = Words.of(language)
    private val title = evening.title(language)
    private val pack = change(evening.episode(title))
    private var step = Vm.run(pack, World.start(title, pack, evening.carry))
    private val time =
        VirtualDirector(
            { scope, clock ->
                val worker = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                disk?.open(title, pack, scope, clock, worker as TestDispatcher)
                    ?: TitleSession(scope, title, pack, clock, carry = evening.carry, dispatcher = worker)
            },
            { it.state },
        )
    private val owner = time.director

    /** What the story has come to, as every screen sees it. */
    val state: SessionState get() = owner.state.value
    private val window = PhoneWindow { time.advance(it) }
    val screen: ComposeView get() = window.screen

    init {
        owner.intent(Intent.SetPace(Pace.INSTANT))
    }

    /** Answers quietly until the question with this number stands there. */
    fun until(number: Int) {
        if (!drawn) draw(dark = false)
        follow()
        while (question() != number) play(Input.Choose(question(), evening.quiet))
    }

    private fun question(): Int {
        while (step.block == Block.NeedsSend) play(Input.Send)
        return (step.block as Block.NeedsChoice).interaction
    }

    private fun play(input: Input) {
        take(input)
        follow()
    }

    private fun take(input: Input) {
        step = checkNotNull(Vm.apply(pack, step.world, input).getOrNull())
        owner.intent(Intent.Play(input))
    }

    /** He lays the phone down, and it writes down where he is. Then the app may be ended. */
    fun layDown() {
        owner.intent(Intent.Pause)
        settle()
    }

    /** He takes it up again. Everything there is comes from the disk. */
    fun takeUp() {
        owner.intent(Intent.Resume)
        draw(dark = false)
        settle()
    }

    /** Answers the question that stands there, and goes nowhere. */
    fun answer(option: Int) {
        take(Input.Choose(question(), option))
        settle()
    }

    /** Goes along with the story, from one place to the next, until it asks him something. */
    private fun follow() {
        repeat(NOTICES) {
            time.advanceUntilIdle()
            goThere(waits() ?: return)
        }
        error("The story does not come to rest")
    }

    /** Where the story waits for the player. */
    private fun waits(): Notice? =
        state.director.run {
            notices.lastOrNull()?.takeIf {
                locked ||
                    mode == DirectorMode.WAITING_FOCUS
            }
        }

    /** The phone has to show the player a way to [notice], unless he is there as soon as a page has closed. */
    private fun goThere(notice: Notice) {
        val names = title.namesOf(notice)
        val shown = window.frames(PATIENCE) { waits() != notice || waysTo(names).isNotEmpty() }
        check(shown) { "No way to $names: ${said()}" }
        if (waits() != notice) return
        // A card that is still on its way in takes no touch, and one over the chat that is open already leads nowhere.
        val roads = generateSequence { listOf({ waysTo(names) }, ::home) }.flatten()
        val there =
            roads.take(PATIENCE / AGAIN).any { road ->
                road().firstOrNull()?.touched()
                window.frames(AGAIN) { state.director.focus == notice.context || waits() != notice }
            }
        check(there) { "$names lead nowhere: ${state.director.focus} instead of ${notice.context}, ${said()}" }
    }

    /** What the phone itself holds out to him: the card on the lock, the banner, the pill. */
    private fun waysTo(names: Set<String>): List<SemanticsNode> =
        nodes().filter { node ->
            val said = node.said()
            val card = state.director.locked || SemanticsProperties.LiveRegion in node.config
            SemanticsActions.OnClick in node.config &&
                names.any { said in pills(it) || (card && (said == it || said.startsWith("$it, "))) }
        }

    private fun home() = nodes().filter { it.said() == (title.lexicon["phone.home"] ?: "Home") }

    private fun SemanticsNode.touched() = config[SemanticsActions.OnClick].action?.invoke()

    private fun pills(name: String) = setOf("New message from $name", "Your turn, $name")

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
        draw(dark)
        settle()
    }

    private var drawn = false

    /** As in the app, it outlives every phone that is built here. */
    private val memory = ToolMemory()

    /** The phone as the story and the player have left it. */
    private fun draw(dark: Boolean) {
        drawn = true
        time.advanceUntilIdle()
        val dispatcher = checkNotNull(time.scope.coroutineContext[ContinuationInterceptor])
        val tools = PlaybackTools(MessageLinks(), dispatcher, SearchFeedback(owner))
        val at = PlayingTitle(title, pack, owner, tools, ProofLinks(owner, tools.links::openEvidence))
        val phone =
            PhoneInstallation(owner, title, plugins(at), PhoneTools(time.clock, tools.links)) {
                ChatServices(owner, pack, Silent, Silent)
            }
        window.show {
            StudioTheme(title.manifest.phone, dark, reduceMotion = true) {
                CompositionLocalProvider(LocalStudioLexicon provides words, LocalToolMemory provides memory) {
                    AroundPhone(at) { EpisodePhone(phone, { null }, {}, {}, ShellCueOverrides()) }
                }
            }
        }
    }

    fun settle() = window.settle()

    fun nodes(): List<SemanticsNode> = window.nodes()

    fun said(): List<String> = window.said()

    fun press(label: String) = window.press(label)

    /** The finger stays on what says [words]. */
    fun hold(words: String) {
        val message = nodes().single { SemanticsActions.OnLongClick in it.config && words in it.said() }
        check(message.config[SemanticsActions.OnLongClick].action?.invoke() == true) { words }
        settle()
    }

    fun toTheEnd() = window.toTheEnd()

    fun save(name: String) = window.save(File("build/reports/${evening.reports}/$name.png"))

    override fun close() {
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
        const val NOTICES = 256
        const val PATIENCE = 600
        const val AGAIN = 40
    }
}

/** How the phone calls the place, or who writes there. */
private fun TitlePack.namesOf(notice: Notice): Set<String> =
    when (val place = notice.context) {
        is OpContext.InApp -> {
            setOfNotNull(manifest.apps.firstOrNull { it.id == place.id }?.label)
        }

        is OpContext.InThread -> {
            val thread = cast.threads.firstOrNull { it.id == place.id }
            setOfNotNull(thread?.title, cast.contacts.firstOrNull { it.id == notice.sender }?.name)
        }

        else -> {
            setOf(manifest.name)
        }
    }
