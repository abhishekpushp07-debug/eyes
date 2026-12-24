package studio.apps.chat.composer

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.ReplayReference
import studio.apps.chat.SemanticDriver
import studio.apps.chat.chatLabel
import studio.apps.chat.chatNodes
import studio.apps.chat.layoutChat
import studio.apps.chat.sampleComposer
import studio.apps.chat.settleChat
import studio.apps.chat.withConversation
import studio.engine.FirstRight
import studio.engine.forTitle
import studio.engine.referenceId
import studio.engine.director.RevealLoop
import studio.engine.director.DirectorState
import studio.engine.director.DirectorMode
import studio.engine.director.RevealedWorld
import studio.testkit.VirtualDirector
import studio.engine.query.replyLine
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

/** Private component probe. Pending controls outside the composer still use the P07 policy directly. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Episode and hold duration from the reference fixture and tray spec.
class LiveDirectorReplayTest {
    private val driver = EngineDriver.forTitle(referenceId)
    private val reference = ReplayReference.load()
    private val screen = mutableStateOf<@Composable () -> Unit>({})
    private val style = sampleComposer(false)
    private val words by lazy { Lexicons.layered(driver.world.lexicon).value }
    private val guard =
        InputGuard {
            driver.world.stats.inputs
                .toLong()
        }
    private val pending = mutableListOf<Input>()
    private var chosenStep: Step? = null
    private val simulation by lazy {
        val (title, pack) = driver.fixture
        VirtualDirector(
            { scope, clock ->
                RevealLoop(scope, title, pack, clock, locked = false, send = { pending.add(Input.Send) })
            },
            { it.state },
        )
    }
    private val signal: DirectorState get() = simulation.director.state.value
    private var focusChanges = 0
    private var unlocks = 0
    private var forwards = 0
    private var sends = 0
    private var replies = 0
    private var direct = 0
    private var acceptedLines = 0

    @Test
    fun mountedChatControlsProduceTheExpectedJournalPrefixes() {
        driver.start(1)
        simulation.use { run ->
        withConversation(content = { screen.value() }) { view ->
            val semantics = SemanticDriver(view)
            val start = SystemClock.uptimeMillis()
            while (true) {
                run.director.onStep(driver.step)
                settle()
                val expected = FirstRight(driver.fixture, driver.step) ?: break
                pending.clear()
                chosenStep = null
                val line = interact(expected, semantics, view)
                run.advance(0)
                val actual = pending.single()
                check(actual == expected)
                val result = chosenStep ?: driver.apply(actual)
                if (line != null) verifyDelivery(result, line)
                reference.verifyWorld(result.world)
            }
            val elapsed = SystemClock.uptimeMillis() - start
            check(driver.block == Block.Ended && driver.world.stats.inputs == reference.size)
            check(sends + replies == semantics.actions && replies > 0)
            check(semantics.actions + direct == reference.size)
            check(signal.mode == DirectorMode.ENDED)
            report(semantics.actions, elapsed)
        }
        }
    }

    private fun settle() {
        repeat(256) {
            simulation.advanceUntilIdle()
            val current = signal
            when {
                current.ending != null -> return
                current.locked -> {
                    simulation.director.unlock()
                    unlocks++
                }
                current.mode == DirectorMode.WAITING_FOCUS -> {
                    val context = current.nudge?.context ?: current.notices.lastOrNull()?.context
                    simulation.director.focus(checkNotNull(context))
                    focusChanges++
                }
                else -> {
                    check(current.revealed == driver.world.seq)
                    return
                }
            }
        }
        error("Director did not reach an input boundary")
    }

    private fun interact(
        expected: Input,
        semantics: SemanticDriver,
        view: ComposeView,
    ): String? {
        val step = driver.step
        val thread = (step.world.context as? OpContext.InThread)?.id
        if (thread != null && signal.focus != step.world.context) {
            simulation.director.focus(step.world.context)
            simulation.advance(0)
            focusChanges++
        }
        if (thread != null && expected is Input.Choose) {
            val turn = project(thread, expected)
            if (turn.tray != null) return choose(expected, turn, semantics, view)
        }
        if (thread != null && expected == Input.Send && step.block == Block.NeedsSend) {
            val selector = DirectorComposer(thread, words)
            selector.update(signal)
            val ready = checkNotNull(selector.field.value as? ComposerState.Ready)
            return send(thread, ready.text, semantics, view)
        }
        direct++
        pending.add(expected)
        return null
    }

    private fun project(thread: ThreadId, expected: Input.Choose): ProjectedBottom {
        val current = driver.world
        val pack = driver.fixture.second
        val request = BottomRequest(thread)
        return request.projectInteraction(request.directorScope(signal, thread), { RevealedWorld(driver.world, signal.revealed, pack).interaction }) {
            check(it == expected && driver.world === current)
            val speech = current.replyLine(pack, it.interaction, it.option)
            pending.add(it)
            chosenStep = driver.apply(it)
            ConfirmedReply(speech)
        }
    }

    private fun send(
        thread: ThreadId,
        body: String,
        semantics: SemanticDriver,
        view: ComposeView,
    ): String {
        val selector = mutableStateOf<ComposerState>(ComposerState.Ready(body))
        val actions = SendActions(simulation.director::tapSend, {}, {}, {}) { simulation.director.tapSend() }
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
        semantics: SemanticDriver,
        view: ComposeView,
    ): String? {
        val tray = checkNotNull(turn.tray)
        val selector = mutableStateOf<ComposerState>(ComposerState.Idle)
        val controls = GuardedControls(guard, guard.drawn())
        screen.value = {
            val bottom = turn.request
            bottomArea(bottom, reduceMotion = true, timeline = {}) { kind ->
                if (kind == BottomKind.OPTIONS) {
                    replyChips(tray.options, style, words) {
                        check(controls.option(tray, it, SystemClock.uptimeMillis()))
                        selector.value = tray.chosen?.ready ?: ComposerState.Idle
                    }
                } else {
                    composer(selector, words, style, ComposerActions({ error("Duplicate send") }, true))
                }
            }
        }
        view.layoutChat()
        val label = tray.options[expected.option].label
        semantics.tap(label)
        check(!tray.open)
        replies++
        val selected = checkNotNull(tray.chosen)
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
        val file = File("build/reports/live07/semantic-components.txt")
        checkNotNull(file.parentFile).mkdirs()
        val totals =
            listOf(
                "verified_prefixes=${reference.size}",
                "semantic_actions=$actions",
                "semantic_sends=$sends",
                "semantic_replies=$replies",
                "semantic_forward_sends=$forwards",
                "director_virtual_ms=${simulation.nowMs}",
                "direct_focus_changes=$focusChanges",
                "direct_unlocks=$unlocks",
                "verified_deliveries=$acceptedLines",
                "direct_policy_inputs=$direct",
                "component_virtual_ms=$elapsed",
            )
        file.writeText(totals.joinToString("\n", postfix = "\n"))
    }
}
