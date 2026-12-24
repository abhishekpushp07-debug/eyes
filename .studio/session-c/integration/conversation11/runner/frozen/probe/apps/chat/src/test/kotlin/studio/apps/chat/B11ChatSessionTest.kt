package studio.apps.chat.composer

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.compose.foundation.layout.Box
import studio.engine.SessionDigest
import studio.engine.session.SessionStatus
import studio.engine.vm.WorldHash
import studio.engine.world.Ctx
import studio.kernel.Rng
import studio.sim.SessionBot
import studio.sim.SessionFrame
import studio.sim.SessionAttention
import studio.sim.VmMoves
import studio.sim.Random
import studio.sim.FirstRight
import studio.script.model.ir.Target
import studio.sim.Stop
import studio.testkit.Fixtures
import studio.ui.phone.OpeningNotices
import studio.ui.phone.OpeningRoutes
import studio.ui.phone.DecisionPlaceholder
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import studio.script.model.ir.Presentation
import studio.apps.chat.SemanticDriver
import studio.apps.chat.SemanticCoverage
import studio.apps.chat.UiCheckpoint
import studio.apps.chat.EpisodeProof
import studio.apps.chat.compareOpening
import studio.apps.chat.chatLabel
import studio.apps.chat.chatNodes
import studio.apps.chat.layoutChat
import studio.apps.chat.sampleComposer
import studio.apps.chat.settleChat
import studio.apps.chat.withConversation
import studio.engine.forTitle
import studio.engine.referenceId
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.apps.chat.live.ChatPlayback
import kotlin.coroutines.ContinuationInterceptor
import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.DirectorState
import studio.engine.director.DirectorMode
import studio.engine.director.RevealedWorld
import studio.testkit.VirtualDirector
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.testkit.EngineDriver
import java.io.File
import kotlin.test.Test

/** Private component probe. Pending controls outside the composer still use the P11 simulation directly. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Episode and hold duration from the reference fixture and tray spec.
class B11ChatSessionTest {
    private val driver = EngineDriver.forTitle(referenceId)
    private var opening = false
    private val key get() = if (opening) "first-right" else "random-4"
    private val prefix get() = if (opening) "opening-" else ""
    private val reference by lazy { Fixtures.read("engine/build/reports/chat11/$key.tsv").trim().lines().map { it.split('\t') } }
    private val rng by lazy { Rng(if (opening) 0L else 4L) }
    private val notices by lazy { OpeningNotices(session, driver.fixture.first, simulation.clock, simulation.scope) }
    private lateinit var view: ComposeView
    private lateinit var semantics: SemanticDriver
    private lateinit var routes: OpeningRoutes
    private var homes = 0
    private var decisions = 0
    private var directUnlocks = 0
    private var firstDirect = 0
    private var checkpoint: B11Checkpoint? = null
    private var tappedCheckpoint = 0
    private var directHome = 0
    private var noticeTaps = 0
    private var directRoutes = 0
    private val buttonInputs = mutableSetOf<Int>()
    private val goal = mutableListOf<UiCheckpoint>()
    private val actualViews = mutableListOf<UiCheckpoint>()
    private val verified = mutableSetOf<Int>()
    private val checkpoints = mutableSetOf<Int>()
    private var verifiedForty = false
    private var verifiedInstruction = false
    private val samples = listOf(5, 9, 17, 25, 40, 42, 44, 49, 61, 62)
    private val screen = mutableStateOf<@Composable () -> Unit>({})
    private val style = sampleComposer(false)
    private val words by lazy { Lexicons.layered(driver.world.lexicon).value }
    private val guard =
        InputGuard {
            driver.world.stats.inputs
                .toLong()
        }
    private val pending = mutableListOf<Input>()
    private val simulation by lazy {
        val (title, pack) = driver.fixture
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        )
    }
    private val session get() = simulation.director
    private val snapshot get() = session.state.value
    private val signal: DirectorState get() = snapshot.director
    private val mounted by lazy {
        val playback = ChatPlayback(session, snapshot.playback)
        SessionControls(playback, simulation.scope, { true }, SystemClock::uptimeMillis)
    }
    private var elapsedStart = 0L
    private var compared = 0
    private var focusChanges = 0
    private var unlocks = 0
    private var forwards = 0
    private var sends = 0
    private var replies = 0
    private var direct = 0
    private var acceptedLines = 0

    @Test
    fun mountedChatControlsProduceTheExpectedJournalPrefixes() = exercise()

    @Test
    fun tenExchangeCheckpointsUseOnlyMountedActions() {
        opening = true
        exercise()
    }

    private fun exercise() {
        driver.start(1)
        simulation.use { run ->
            simulation.advance(0L)
            routes = OpeningRoutes(session,driver.fixture.first)
            val source = notices
            withConversation(content = {
                Box {
                    screen.value()
                    routes.content()
                    source.content(routes::open)
                }
            }) { surface ->
                view = surface
                semantics = SemanticDriver(surface)
                val start = SystemClock.uptimeMillis()
                elapsedStart = start
                session.intent(Intent.Resume)
                val bot = SessionBot<Ctx, Input>(
                    state = ::frame,
                    advance = ::advance,
                    unlock = { target -> navigate(target, true) },
                    focus = { target -> navigate(target, false) },
                    play = ::play,
                )
                val result = bot.run(if (opening) FirstRight() else Random(), rng)
                val elapsed = SystemClock.uptimeMillis() - start
                report(semantics.actions, elapsed)
                val accepted = driver.world.stats.inputs
                check(sends + replies + noticeTaps + decisions + homes == semantics.actions && replies > 0)
                check(sends + replies + decisions + direct == accepted)
                check(compared == accepted + 1)
                check(tappedCheckpoint > 0)
                if (opening) {
                    check(result.stop == Stop.BUDGET && accepted == 12)
                    check(direct == 0 && directRoutes == 0)
                    check(snapshot.interaction?.present == Presentation.PROOF)
                } else {
                    check(result.stop == Stop.ENDED && signal.mode == DirectorMode.ENDED)
                    check(driver.block == Block.Ended && accepted == reference.size)
                    check(result.virtualMs == 599500L && result.actions == 82)
                    check(verifiedForty)
                }
                routes.close()
                check(checkpoints.size == 10 && verifiedInstruction)
            }
        }
    }

    private fun advance(ms: Long) {
        simulation.advance(ms)
        val q = signal.revealed
        if (q !in samples || q in checkpoints || driver.world.stats.inputs > 13) return
        val focus = signal.focus as? OpContext.InThread ?: return
        if (q == 42 && signal.mode != DirectorMode.IDLE) return
        if (q == 62 && signal.mode != DirectorMode.IDLE) return
        check(routes.visible() == focus) { "Route was not visible at $q" }
        val check = B11Checkpoint(snapshot, focus, driver.world, driver.fixture.second, notices, driver.fixture.first.cast)
        checkpoint = check
        screen.value = { check.render(mounted, style, words, guard) }
        view.layoutChat()
        val (referenceView, actualView) = check.verify(view)
        goal.add(referenceView)
        actualViews.add(actualView)
        checkpoints.add(q)
        if (q == 62) verifyExchange()
        val file = File("build/reports/chat11/${prefix}checkpoints.txt")
        checkNotNull(file.parentFile).mkdirs()
        if (checkpoints.size == 1) file.writeText("")
        file.appendText("q=$q component=${check.bottom()} rows=3 time=verified badges=verified semantic=${semantics.actions} noticeTaps=$noticeTaps homes=$homes sends=$sends replies=$replies decisions=$decisions direct=$direct routes=$directRoutes\n")
    }

    private fun verifyExchange() {
        val instruction = Fixtures.read("engine/build/reports/chat11/$key.exchange").trim().split('\t')
        check(SessionDigest.accepted(session) == instruction[0].toInt())
        val before = SessionDigest.atExchange(session, driver.fixture.first, driver.fixture.second, instruction[3].toInt())
        val after = SessionDigest.current(session)
        check(before == instruction[1] && after == instruction[2] && before != after)
        if (opening) {
            val expected = EpisodeProof(goal, instruction[1], instruction[0].toInt(), 97)
            val observed = EpisodeProof(actualViews, before, SessionDigest.accepted(session), 97)
            val coverage = SemanticCoverage(buttonInputs, directRoutes, semantics.actions, SystemClock.uptimeMillis() - elapsedStart)
            check(compareOpening(expected, observed, coverage).checkpoints == 10)
        }
        verifiedInstruction = true
    }

    private fun frame(): SessionFrame<Ctx, Input> {
        val state = snapshot
        val director = state.director
        val ids = director.notices.map { it.context }
        val canUnlock = director.locked && director.mode == DirectorMode.IDLE && ids.isEmpty()
        val focus = SessionAttention(director.locked, ids, director.focus, canUnlock)
        val active = director.mode == DirectorMode.IDLE && !director.locked && director.gate == null &&
            state.view.revealed == driver.world.seq
        val ready = Input.Send.takeIf { active && director.ready != null }
        val moves = if (active && driver.step.block != Block.NeedsSend) {
            VmMoves.valid(driver.fixture.second, driver.step, rng.fork(state.view.revealed.toString()), driver.fixture.first.manifest.vocab)
        } else emptyList()
        val terminal = when {
            state.status == SessionStatus.EPISODE_ENDED -> Stop.ENDED
            state.status == SessionStatus.FAULTED || state.lastRejection != null -> Stop.FAULTED
            opening && active && director.revealed == 62 -> Stop.BUDGET
            else -> null
        }
        if ((active || terminal == Stop.ENDED) && verified.add(driver.world.stats.inputs)) comparePublicFrame()
        return SessionFrame(state.view.revealed, focus, ready, moves, terminal)
    }

    private fun navigate(target: Ctx?, locked: Boolean) {
        view.layoutChat()
        val label = target?.let(notices::label)
        when {
            label != null -> {
                semantics.tap(label)
                noticeTaps++
            }
            !locked && target == null -> {
                val action = view.chatNodes().mapNotNull { it.config.getOrNull(SemanticsActions.OnClick) }
                    .singleOrNull { it.label == "opening-home" }
                if (action != null) {
                    semantics.tap("opening-home")
                    homes++
                } else {
                    check(!opening) { "No home semantics" }
                    directHome++
                    directRoutes++
                    routes.home()
                }
            }
            else -> {
                check(!opening) { "No notice semantics" }
                if (locked) {
                    val notice = signal.notices.lastOrNull { it.context == target }
                    routes.intent(Intent.Unlock(notice))
                    directUnlocks++
                }
                if (target != null) routes.open(target)
                directRoutes++
            }
        }
        repeat(2) {
            view.settleChat(3)
            simulation.advance(0L)
        }
        check(signal.focus == target && routes.visible() == target) {
            "Route request ${focusChanges+unlocks} did not settle, home=${target==null} locked=$locked tapped=${label!=null}"
        }
        if (locked) unlocks++ else focusChanges++
    }

    private fun play(expected: Input) {
        pending.clear()
        val command = offered(expected)
        val clicks = semantics.actions
        val line = interact(command, semantics, view)
        simulation.advance(0)
        val actual = pending.single()
        check(actual == command)
        val result = driver.apply(actual)
        if (line != null) verifyDelivery(result, line)
        val count = driver.world.stats.inputs
        if (semantics.actions == clicks + 1) check(buttonInputs.add(count))
        val hash = reference[count - 1][1]
        check(count == SessionDigest.accepted(session))
        check(hash == WorldHash.of(driver.world) && hash == SessionDigest.current(session))
        if (count == 40) verifiedForty = true
        screen.value = {}
        checkpoint = null
    }

    /** The bot identifies a declared target by ordinal. Only an actually visible option is selectable. */
    private fun offered(input: Input): Input {
        if (input !is Input.Submit || input.target !is Target.Pick) return input
        val visible = snapshot.interaction ?: return input
        val candidates = VmMoves.valid(driver.fixture.second, driver.step, rng.fork(signal.revealed.toString()), driver.fixture.first.manifest.vocab)
        val option = candidates.singleOrNull { it.input == input }?.key ?: return input
        if (option.interaction != visible.index || visible.options.none { it.index == option.option && !it.tried }) return input
        return Input.Choose(option.interaction, option.option)
    }

    private fun interact(
        expected: Input,
        semantics: SemanticDriver,
        view: ComposeView,
    ): String? {
        val step = driver.step
        val thread = (step.world.context as? OpContext.InThread)?.id
        if (thread != null && expected is Input.Choose) {
            val visible = checkpoint?.takeIf { it.shows(snapshot) }?.projectedTurn
            val turn = visible ?: mounted.project(snapshot, BottomRequest(thread), thread)
            if (turn.tray != null) return choose(expected, turn, visible != null)
        }
        if (thread != null && expected == Input.Send && step.block == Block.NeedsSend) {
            val selector = DirectorComposer(thread, words)
            selector.update(signal)
            val ready = checkNotNull(selector.field.value as? ComposerState.Ready)
            return send(thread, ready.text, semantics, view)
        }
        val prompt = snapshot.interaction
        if (prompt != null && expected is Input.Choose && prompt.index == expected.interaction &&
            (prompt.present == Presentation.CARD || prompt.present == Presentation.TOOL) &&
            prompt.options.any { it.index == expected.option && !it.tried }
        ) {
            decide(expected)
            return null
        }
        check(!opening) { "No control for opening input" }
        if (direct == 0) firstDirect = driver.world.stats.inputs + 1
        direct++
        routes.intent(Intent.Play(expected))
        pending.add(expected)
        return null
    }

    private fun decide(expected: Input.Choose) {
        val shown = snapshot
        val prompt = checkNotNull(shown.interaction)
        val sheet = DecisionPlaceholder(prompt) { previous, selected ->
            if (snapshot.view !== shown.view || snapshot.interaction != previous || signal.locked) false
            else {
                routes.intent(Intent.Play(selected))
                pending.add(selected)
                true
            }
        }
        screen.value = {
            Column {
                storyStrip(prompt.prompt, style.text)
                prompt.options.forEachIndexed { position, option ->
                    val choose: (() -> Unit)? = if (option.tried) null else ({ sheet.controls.choose(position) })
                    storyStrip(option.label, style.text, choose)
                }
            }
        }
        view.layoutChat()
        check(sheet.open)
        semantics.tap(prompt.options.single { it.index == expected.option }.label)
        check(!sheet.open)
        decisions++
    }

    private fun comparePublicFrame() {
        val world = driver.world
        val referenceView = RevealedWorld(world, world.seq, driver.fixture.second)
        val live = snapshot.view
        check(snapshot.lastRejection == null)
        check(live.revealed == referenceView.revealed)
        check(live.storyClock == referenceView.storyClock)
        check(live.storyDate == referenceView.storyDate)
        check(live.ended == referenceView.ended)
        check(live.offers == referenceView.offers)
        check(live.interaction == referenceView.interaction)
        val contexts = world.threads.keys.map(OpContext::InThread) + world.timelines.keys
        for (context in contexts) check(live.items(context) == referenceView.items(context))
        compared++
    }

    private fun send(
        thread: ThreadId,
        body: String,
        semantics: SemanticDriver,
        view: ComposeView,
    ): String {
        val selector = mutableStateOf<ComposerState>(ComposerState.Ready(body))
        val expected = snapshot
        val actions = SendActions({ error("Finish already complete") }, {}, {}, {}) {
            check(mounted.send(expected, thread) { accepted -> check(accepted); pending.add(Input.Send) })
        }
        val flow = SendFlow(selector.value, actions) { selector.value = it.field }
        val controls = GuardedControls(guard, guard.drawn())
        val taps = ComposerActions({ check(controls.send(flow, SystemClock.uptimeMillis())) }, true)
        screen.value = {
            bottomArea(BottomRequest(thread), reduceMotion = true, timeline = {}) {
                check(it == BottomKind.COMPOSER)
                composer(selector, words, style, taps)
            }
        }
        view.layoutChat()
        val field = words.text(LexKeys.LIVE_MESSAGE, "body" to body)
        check(view.chatNodes().any { it.chatLabel() == field })
        semantics.tap(words.text(LexKeys.LIVE_SEND))
        check(selector.value == ComposerState.Idle)
        sends++
        return checkNotNull(flow.display.flight).text
    }

    private fun choose(
        expected: Input.Choose,
        turn: ProjectedBottom,
        alreadyMounted: Boolean,
    ): String? {
        val tray = checkNotNull(turn.tray)
        val selector = mutableStateOf<ComposerState>(ComposerState.Idle)
        val controls = GuardedControls(guard, guard.drawn())
        if (alreadyMounted) tappedCheckpoint++ else screen.value = {
            val bottom = turn.request
            bottomArea(bottom, reduceMotion = true, timeline = {}) { kind ->
                if (kind == BottomKind.OPTIONS) {
                    replyChips(tray.options, style, words) {
                        check(controls.option(tray, it, SystemClock.uptimeMillis()))
                    }
                } else {
                    composer(selector, words, style, ComposerActions({ error("Duplicate send") }, true))
                }
            }
        }
        view.layoutChat()
        val prompt = checkNotNull(snapshot.interaction)
        check(expected.interaction == prompt.index)
        val requested = prompt.options.indexOfFirst { it.index == expected.option }
        val label = tray.options[requested].label
        semantics.tap(label)
        check(tray.chosen == null && tray.options.none { it.enabled })
        simulation.advance(0)
        check(!tray.open)
        selector.value = tray.chosen?.ready ?: ComposerState.Idle
        view.layoutChat()
        replies++
        val selected = checkNotNull(tray.chosen)
        pending.add(Input.Choose(prompt.index, prompt.options[selected.index].index))
        val body = selected.ready?.text ?: return null
        val spoken = words.text(LexKeys.LIVE_MESSAGE, "body" to body)
        check(view.chatNodes().any { it.chatLabel() == spoken })
        check(view.chatNodes().none { it.chatLabel() == label })
        check(tray.flight(selected.chosenAtMs + 149, 1) == null)
        view.settleChat(10)
        return checkNotNull(tray.flight(SystemClock.uptimeMillis(), 1)).text
    }

    private fun verifyDelivery(
        result: Step,
        body: String,
    ) {
        val bubbles = result.emits.filterIsInstance<Emit.ItemAdded>().mapNotNull { it.item as? Item.Bubble }
        val echo = bubbles.first { it.from == result.world.player }
        if (echo.body is Body.Forward) {
            check(body.isEmpty())
            forwards++
        } else {
            check((echo.body as? Body.Text)?.text == body)
        }
        acceptedLines++
    }

    private fun report(
        actions: Int,
        elapsed: Long,
    ) {
        val file = File("build/reports/chat11/${prefix}session-components.txt")
        checkNotNull(file.parentFile).mkdirs()
        val totals =
            listOf(
                "verified_prefixes=${driver.world.stats.inputs}",
                "public_frames_compared=$compared",
                "semantic_actions=$actions",
                "semantic_sends=$sends",
                "semantic_replies=$replies",
                "semantic_forward_sends=$forwards",
                "director_virtual_ms=${simulation.nowMs}",
                "notice_taps=$noticeTaps",
                "direct_routes=$directRoutes",
                "focus_changes=$focusChanges",
                "verified_40=$verifiedForty",
                "verified_instruction=$verifiedInstruction",
                "checkpoints=${checkpoints.size}",
                "unlock_requests=$unlocks",
                "direct_unlocks=$directUnlocks",
                "direct_home=$directHome",
                "semantic_home=$homes",
                "semantic_sheet_choices=$decisions",
                "tapped_visible_checkpoint=$tappedCheckpoint",
                "first_direct_input=$firstDirect",
                "verified_deliveries=$acceptedLines",
                "direct_policy_inputs=$direct",
                "component_virtual_ms=$elapsed",
            )
        file.writeText(totals.joinToString("\n", postfix = "\n"))
    }
}
