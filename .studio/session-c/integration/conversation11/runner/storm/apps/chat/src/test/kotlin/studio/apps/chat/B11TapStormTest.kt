package studio.apps.chat.composer

import java.io.File
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.ChatPlayback
import studio.engine.SessionDigest
import studio.engine.director.DirectorMode
import studio.engine.forTitle
import studio.engine.referenceId
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.WorldHash
import studio.engine.world.Ctx
import studio.kernel.Rng
import studio.script.model.Lexicons
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.sim.FirstRight
import studio.sim.SessionAttention
import studio.sim.SessionBot
import studio.sim.SessionFrame
import studio.sim.Stop
import studio.sim.VmMoves
import studio.testkit.EngineDriver
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.phone.DecisionPlaceholder

private typealias Control = (InputToken, Int, Long) -> Boolean

/** P18.18 private guard stress. Navigation follows the policy, the buttons take all 500 presses. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class B11TapStormTest {
    private val driver = EngineDriver.forTitle(referenceId).also { it.start(1) }
    private val title = driver.fixture.first
    private val pack = driver.fixture.second
    private val expected = Fixtures.read("engine/build/reports/chat11/first-right.tsv").trim().lines().map { it.split('\t')[1] }
    private val openingCount = Fixtures.read("engine/build/reports/chat11/first-right.exchange").trim().substringBefore('\t').toInt()
    private val simulation = VirtualDirector(
        { scope, clock ->
            val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
        },
        { it.state },
    )
    private val session get() = simulation.director
    private val frame get() = session.state.value
    private val controls by lazy {
        SessionControls(ChatPlayback(session, frame.playback), simulation.scope, { true }) { simulation.nowMs }
    }
    private val guard = InputGuard(::version)
    private var state: SessionState? = null
    private var stamp = 0L
    private var accepted = 0
    private var confirmed = 0
    private var attempts = 0
    private var resizes = 0
    private var stale = 0
    private var competing = 0
    private var retired: Pair<InputToken, Control>? = null
    private var random = Rng(82)
    private val route = Rng(0)

    // A publication can change while the same input ordinal is waiting.
    private fun version(): Long {
        if (state !== frame) {
            state = frame
            stamp++
        }
        return stamp
    }

    @Test
    fun randomPressesCommitOnlyTheSurvivingControlPerPublication() {
        simulation.use {
            session.intent(Intent.Resume)
            val result = SessionBot<Ctx, Input>(
                state = ::attention,
                advance = { simulation.advance(it) },
                unlock = { target ->
                    session.intent(Intent.Unlock(frame.director.notices.lastOrNull { it.context == target }))
                },
                focus = { session.intent(Intent.Focus(it)) },
                play = ::burst,
            ).run(FirstRight(), route)
            check(result.stop == Stop.BUDGET && attempts == 500)
            val journal = SessionDigest.accepted(session)
            check(accepted == openingCount && accepted == journal && accepted == confirmed)
            check(resizes > 0 && stale > 0 && competing > 0)
            check(SessionDigest.current(session) == expected[accepted - 1])
            val out = File("build/reports/chat11/tap-storm.txt")
            checkNotNull(out.parentFile).mkdirs()
            out.writeText("events=$attempts accepted=$accepted journal=$journal prefixes=$confirmed stale=$stale resize=$resizes competing=$competing\n")
        }
    }

    private fun attention(): SessionFrame<Ctx, Input> {
        val live = frame.director
        val notices = live.notices.map { it.context }
        val focus = SessionAttention(live.locked, notices, live.focus, live.locked && live.mode == DirectorMode.IDLE && notices.isEmpty())
        val active = !live.locked && live.mode == DirectorMode.IDLE && live.gate == null && frame.view.revealed == driver.world.seq
        val ready = Input.Send.takeIf { active && live.ready != null }
        val commands = if (active && driver.step.block != Block.NeedsSend) moves() else emptyList()
        check(frame.lastRejection == null)
        val stop = Stop.BUDGET.takeIf { confirmed == openingCount }
        return SessionFrame(live.revealed, focus, ready, commands, stop)
    }

    private fun moves() = VmMoves.valid(pack, driver.step, route.fork(frame.view.revealed.toString()), title.manifest.vocab)

    private fun burst(input: Input) {
        val command = if (input is Input.Submit && input.target is Target.Pick) {
            val key = checkNotNull(moves().single { it.input == input }.key)
            Input.Choose(key.interaction, key.option)
        } else input
        val action = if (command == Input.Send) send() else option(command as Input.Choose)
        val before = confirmed
        val events = (500 - attempts) / (openingCount - confirmed)
        var token = guard.drawn()
        val delay = random.nextInt(5).also { random = it.second }.first
        repeat(events) { index ->
            val (draw, next) = random.nextInt(10)
            random = next
            val now = simulation.nowMs + 2L * index
            val old = retired
            val delivered = when {
                index == delay -> action(token, 0, now)
                old != null && draw <= 2 -> {
                    stale++
                    old.second(old.first, draw, now)
                }
                index < delay || draw == 3 -> {
                    resizes++
                    guard.invalidateControls()
                    action(token, 0, now).also { if (accepted == before) token = guard.drawn() }
                }
                else -> {
                    if (draw % 2 != 0 && command is Input.Choose) competing++
                    action(token, draw % 2, now)
                }
            }
            attempts++
            check(delivered == (index == delay))
            if (delivered) accepted++
            if (index == events / 2) confirm(command)
        }
        check(accepted == before + 1 && confirmed == accepted)
        retired = token to action
    }

    private fun confirm(command: Input) {
        simulation.advance(0)
        driver.apply(command)
        check(frame.lastRejection == null)
        check(accepted == SessionDigest.accepted(session))
        check(WorldHash.of(driver.world) == expected[accepted - 1])
        check(SessionDigest.current(session) == expected[accepted - 1])
        confirmed++
    }

    private fun send(): Control {
        val captured = frame
        val owner = captured.director.focus as OpContext.InThread
        val selector = DirectorComposer(owner.id, Lexicons.layered(driver.world.lexicon).value)
        selector.update(captured.director)
        val actions = SendActions({}, {}, {}, {}) {
            check(controls.send(captured, owner.id) { check(it) })
        }
        val flow = SendFlow(selector.field.value as ComposerState.Ready, actions) {}
        return { token, _, now -> GuardedControls(guard, token).send(flow, now) }
    }

    private fun option(command: Input.Choose): Control {
        val captured = frame
        val prompt = checkNotNull(captured.interaction)
        val position = prompt.options.indexOfFirst { it.index == command.option && !it.tried }
        check(position >= 0 && prompt.index == command.interaction)
        if (prompt.present == Presentation.REPLY) {
            val owner = captured.director.focus as OpContext.InThread
            val tray = checkNotNull(controls.project(captured, BottomRequest(owner.id), owner.id).tray)
            return { token, offset, now ->
                GuardedControls(guard, token).option(tray, (position + offset) % prompt.options.size, now)
            }
        }
        check(prompt.present == Presentation.CARD || prompt.present == Presentation.TOOL)
        val sheet = DecisionPlaceholder(prompt) { view, selected ->
            check(frame === captured && view == prompt && selected == command)
            session.intent(Intent.Play(selected))
            true
        }
        return { token, offset, now ->
            guard.pressIfAccepted(token, now) {
                if (!sheet.open) false else {
                    sheet.controls.choose((position + offset) % prompt.options.size)
                    !sheet.open
                }
            }
        }
    }
}
