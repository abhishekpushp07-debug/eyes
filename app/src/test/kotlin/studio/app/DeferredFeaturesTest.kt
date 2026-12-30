package studio.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.ChatPlugins
import studio.apps.chat.ChatServices
import studio.engine.director.NoticeKind
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.media.audio.TitleSound
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.script.model.story.StoryEvents
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import kotlin.coroutines.ContinuationInterceptor

private const val FIRST = 0L
private const val FRAMES = 8
private const val EPISODES = 6
private const val GENERIC = "Unmapped update"
private const val FIRST_EPISODE = 1
private const val ANCHOR_COUNT = 1
private const val BODY_KINDS = 4
private const val EVENT_KINDS = 29

// These update an existing screen, banner or header. Requiring another chat row would duplicate them.
private val STATUS_UPDATES =
    setOf(
        "event.typing.stop",
        "event.presence.online",
        "event.presence.seen",
        "event.banners",
        "event.ledger.open",
        "event.ledger.synced",
    )
private val CLOCK = Regex("""\d{1,2}:\d{2}(?:\s*[AP]M)?""", RegexOption.IGNORE_CASE)
private const val START = "Playback sample"

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FrameApp::class, qualifiers = "w412dp-h915dp-mdpi")
internal class DeferredFeaturesTest {
    @get:Rule val frames = ActivityFrames()

    @Test fun everyCompiledBodyAndEventHasAMountedRoute() {
        val id = referenceId()
        val packs = TestPacks(listOf(id))
        val title = packs.installed(id)
        val examples = observedKinds()
        check(examples.isNotEmpty())
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val activity = owner.get()
            val jobs = (activity.application as FrameApp).tasks.dispatchers
            val io = jobs.io[ContinuationInterceptor] as CoroutineDispatcher
            AppImages(activity, packs, io, true).use { pictures ->
                TitleSound(activity).use { mixer ->
                    val audio = AppAudio(activity.lifecycle, packs, pictures, mixer)
                    val screen = SampleScreen(activity, title, audio, frames)
                    screen.review(examples)
                }
            }
        }
    }
}

private class SampleScreen(
    private val activity: ComponentActivity,
    private val title: TitlePack,
    private val audio: AppAudio,
    private val frames: ActivityFrames,
) {
    private val self =
        title.cast.contacts
            .single { it.kind == ContactKind.ME }
            .id
    private val other =
        title.cast.contacts
            .first { it.kind == ContactKind.PERSON }
            .id
    private val thread =
        title.cast.threads.first { row ->
            row.kind == ThreadKind.CHAT && title.manifest.apps.any { it.id == row.host && it.kind == "chat" }
        }
    private val context = OpContext.InThread(thread.id)
    private val route = AppRoute(thread.host, thread.id)
    private val chat = ChatPlugins.forTitle(title).single { it.kind == "chat" }

    fun review(examples: Map<String, Example>) {
        val base = examples.values.first().source
        val generic = Op.Sys(SysEvent("extension.update", mapOf("text" to GENERIC)))
        check(display("unknown", Example(base, generic)).any { GENERIC in it })
        val names = examples.filterKeys { it.startsWith("event.") }
        val bodies = examples.filterKeys { it.startsWith("body.") }
        check(names.size == EVENT_KINDS && bodies.size == BODY_KINDS && "narration" in examples)
        check("event.call.missed" in names && "body.voice" in bodies && "body.photo" in bodies)
        val missing = mutableSetOf<String>()
        for ((kind, example) in examples) {
            val previous = display("baseline", example.control()).toMutableList()
            val words = display(kind, example).filterNot { previous.remove(it) }
            System.out.appendLine("$kind differential=${words.size}")
            if (words.isEmpty() && kind !in STATUS_UPDATES) missing.add(kind)
            if (kind == "event.call.missed") check(words.any { it.contains("missed", ignoreCase = true) })
        }
        System.out.appendLine("compiled bodies=${bodies.size} events=${names.size} blank=${missing.size}")
        check(missing.isEmpty()) { "No visible fallback for $missing" }
    }

    private fun display(
        kind: String,
        example: Example,
    ): List<String> {
        val missed = kind == "event.call.missed"
        val script =
            buildList {
                add(Op.Enter(context))
                if (!missed) add(Op.Say(other, Body.Text(START)))
                val sample = example.op
                add(if (sample is Op.Say) sample.copy(from = other) else sample)
                if (missed) add(Op.Say(other, Body.Text(START)))
                add(Op.Say(self, Body.Text("Next")))
                add(Op.Lock("Done", true))
            }
        val pack =
            EpisodePack(example.source.header, script, places = example.source.places, pins = example.source.pins)
        return VirtualDirector({ scope, clock ->
            val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
        }, { it.state }).use { time ->
            val session = time.director
            session.intent(Intent.SetPace(Pace.INSTANT))
            time.advance(FIRST)
            val notice =
                session.state.value.director.notices
                    .first()
            if (missed) check(notice.kind == NoticeKind.CALL) { "No missed-call notice" }
            session.intent(Intent.Unlock(notice))
            time.advanceUntilIdle()
            val state = session.state.value
            check(state.status == SessionStatus.PLAYING && state.director.ready != null) { "Cannot reveal $kind" }
            // The control is an event without words, and such a one is a fact of the story: it has no row.
            val silent = (example.op as? Op.Sys)?.let { StoryEvents.isSilent(it.event) } == true
            check((state.view.items(context).size == ANCHOR_COUNT) == silent) { "Wrong rows for $kind" }
            render(session, pack) { time.advance(FIRST) }
        }
    }

    private fun render(
        session: TitleSession,
        pack: EpisodePack,
        advance: () -> Unit,
    ): List<String> {
        val media = audio.forSession(session, title, pack)
        val services = ChatServices(session, pack, media, media)
        return SessionPhoneHost(session, title, NoNavigation, services) {}.use { host ->
            val content = ComposeView(activity)
            activity.setContentView(content)
            content.setContent { StudioTheme(reduceMotion = true) { chat.Screen(route, host) } }
            repeat(FRAMES) {
                advance()
                frames.step()
            }
            val words = content.sliceNodes().registryLabels()
            check(words.any { START in it }) { "No active conversation" }
            content.disposeComposition()
            words
        }
    }
}

internal fun List<SemanticsNode>.registryLabels(): List<String> =
    filter { it.visibleAtCheckpoint() }
        .flatMap { it.labels() }
        .map { it.trim() }
        .filter { it.isNotEmpty() && !CLOCK.matches(it) }

private data class Example(
    val source: EpisodePack,
    val op: Op,
) {
    fun control(): Example {
        val at =
            when (op) {
                is Op.Say -> op.at
                is Op.Sys -> op.at
                is Op.Narrate -> op.at
                else -> error("Unsupported sample")
            }
        return copy(op = Op.Sys(SysEvent("fixture.empty"), at))
    }
}

private fun observedKinds(): Map<String, Example> =
    buildMap {
        val root = "build/titles/${referenceId().value}/s1"
        for (number in FIRST_EPISODE..EPISODES) {
            val bytes = Fixtures.bytes("$root/e0$number.pack")
            val episode = checkNotNull(PackCodec.V1.decode(bytes).getOrNull())
            val outcomes = episode.interactions.flatMap { it.options }.flatMap { it.outcome }
            for (op in episode.ops + outcomes) {
                val key =
                    when (op) {
                        is Op.Sys -> "event.${op.event.kind}"
                        is Op.Say -> "body.${op.body.kind()}"
                        is Op.Narrate -> "narration"
                        else -> continue
                    }
                putIfAbsent(key, Example(episode, op))
            }
        }
    }

private fun Body.kind() =
    when (this) {
        is Body.Text -> "text"
        is Body.Doc -> "doc"
        is Body.Forward -> "forward"
        is Body.Media -> kind
    }

private object NoNavigation : PhoneNavigator<AppRoute, SurfaceRequest> {
    override fun open(
        app: AppId,
        route: AppRoute,
    ) = error("Unexpected app switch")

    override fun push(route: AppRoute) = error("Unexpected detail")

    override fun back() = error("Unexpected back")

    override fun home() = error("Unexpected home")

    override fun showSurface(request: SurfaceRequest) = error("Unexpected surface")
}
