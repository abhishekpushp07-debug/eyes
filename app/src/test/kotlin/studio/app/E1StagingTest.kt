package studio.app

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.PagePart
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val FIRST = 0
private const val SECOND = 1
private const val COMPARE = 12
private const val REASON = 13
private const val INPUT_LIMIT = 100
private const val MAX_STAGES = 8
private const val HOLDS = 3
private const val BASELINE = 0.30
private const val CAP = 1.25
private const val FOLLOW_MS = 1_000L
private const val PICK_MS = 2_000L

internal class E1StagingTest {
    private val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
    private val folder = "build/titles/$id"
    private val title = assertNotNull(TitlePack.decode(Fixtures.bytes("$folder/title.pack")).getOrNull())
    private val scored = assertNotNull(PackCodec.V1.decode(Fixtures.bytes("$folder/s1/e01.pack")).getOrNull())
    private val stages = scored.direction.filterKeys { it.startsWith("stage.") }

    @Test
    fun everyRoutePreservesWorldAndStaysWithinTheTimeBudget() {
        val stagesInOrder = stages.entries.sortedBy { it.key.substringAfter('.').toInt() }.map { it.value }
        val curve = stagesInOrder.mapNotNull { it["tension"]?.jsonPrimitive?.doubleOrNull }
        val binding = Fixtures.read("titles/$id/seasons/s1/e1.bind.toml")
        val written =
            binding
                .lineSequence()
                .filter {
                    it.startsWith(
                        "tension = ",
                    )
                }.map { it.substringAfter("= ").toDouble() }
        assertEquals(written.toList(), curve)
        assertTrue(curve.size <= MAX_STAGES)
        assertTrue(curve.last() <= BASELINE)
        assertEquals(HOLDS, stages.values.count { "hold" in it })
        val cut = stages.values.single { it["cue"]?.jsonPrimitive?.content == "fx.shake" }
        assertEquals("none", cut["ambient"]?.jsonPrimitive?.content)
        val beds = stages.values.mapNotNull { it["ambient"]?.jsonPrimitive?.content }.toSet()
        assertEquals(setOf("room-tone", "crowd", "none"), beds)
        for (route in Route.entries) verify(route, curve.last())
    }

    private fun verify(
        route: Route,
        ending: Double,
    ) {
        val plain = unstaged()
        val script = route.script(title, scored)
        assertEquals(script, route.script(title, plain))
        val baseline = SessionReplay(title, plain, script).run()
        val staged = SessionReplay(title, scored, script).run()
        assertEquals(ending, staged.tension)
        assertTrue(staged.duration > baseline.duration)
        assertTrue(staged.duration <= baseline.duration * CAP)
        System.out.appendLine("$route ${baseline.duration} -> ${staged.duration} ms, ${script.inputs.size} inputs")
    }

    private fun unstaged(): EpisodePack =
        with(scored) {
            EpisodePack(
                header,
                ops,
                interactions,
                pages,
                pins,
                places,
                assets,
                direction.filterKeys { it !in stages },
                infoPages,
            ).withHashes()
        }
}

private data class Script(
    val inputs: List<Input>,
    val hash: String,
    val sequence: List<Int>,
)

private enum class Route {
    BEST,
    CONSOLE_MISSED,
    SECOND_CHANCE,
    ;

    fun script(
        title: TitlePack,
        pack: EpisodePack,
    ): Script {
        val inputs = mutableListOf<Input>()
        val sequence = mutableListOf<Int>()
        var step = Vm.run(pack, World.start(title, pack))
        repeat(INPUT_LIMIT) {
            sequence.add(step.world.seq)
            if (step.block == Block.Ended) return Script(inputs, WorldHash.of(step.world), sequence)
            val input = next(pack, step)
            inputs.add(input)
            step = assertNotNull(Vm.apply(pack, step.world, input).getOrNull())
        }
        error("Input ceiling reached")
    }

    private fun next(
        pack: EpisodePack,
        step: Step,
    ): Input {
        val pending = step.world.pending
        pending.offers.keys
            .firstOrNull()
            ?.let { return Input.PinIt(it) }
        val question = pending.optional.firstOrNull() ?: (step.block as? Block.NeedsChoice)?.interaction
        if (question != null) {
            val options = pack.interactions[question].options
            val option =
                when {
                    this == CONSOLE_MISSED && question == COMPARE -> SECOND
                    this == SECOND_CHANCE && question == REASON -> SECOND
                    else -> options.indexOfFirst { it.result == ChoiceResult.RIGHT }
                }
            assertTrue(option >= FIRST)
            return Input.Choose(question, option)
        }
        if (step.block == Block.NeedsSend) return Input.Send
        val page = (step.block as Block.NeedsPage).page
        val definition = pack.pages[page]
        val blanks = definition.lines.flatten().filterIsInstance<PagePart.Blank>()
        return Input.Fill(page, blanks.map { definition.bank.indexOf(it.answer) })
    }
}

private data class Playback(
    val duration: Long,
    val tension: Double?,
)

private class SessionReplay(
    title: TitlePack,
    pack: EpisodePack,
    private val script: Script,
) {
    private val virtual =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        )
    private val session = virtual.director
    private var busy = false
    private var next = FIRST

    fun run(): Playback =
        virtual.use {
            virtual.observe(session.state) { state ->
                check(state.lastRejection == null) { "Rejected input $next" }
                if (state.status == SessionStatus.PLAYING && !busy) react(state)
            }
            session.intent(Intent.SetPace(Pace.NORMAL))
            virtual.advanceUntilIdle()
            val final = session.state.value
            assertEquals(SessionStatus.EPISODE_ENDED, final.status)
            assertTrue(final.view.ended)
            assertEquals(script.sequence.last(), final.view.revealed)
            assertEquals(script.inputs.size, next)
            val end = virtual.timeline().first { event -> event.state.status == SessionStatus.EPISODE_ENDED }
            session.intent(Intent.Close)
            Playback(
                end.atMs,
                end.state.director.tension
                    ?.level,
            )
        }

    private fun react(state: SessionState) {
        val screen = state.director
        if (screen.mode == DirectorMode.WAITING_FOCUS) {
            val notice = screen.notices.lastOrNull() ?: return
            post(FOLLOW_MS, if (screen.locked) Intent.Unlock(notice) else Intent.Focus(notice.context))
        } else if (screen.mode == DirectorMode.IDLE && script.sequence[next] == screen.revealed) {
            answer(state)
        }
    }

    private fun answer(state: SessionState) {
        val input = script.inputs.getOrNull(next) ?: return
        if (input == Input.Send && state.director.ready == null) return
        post(if (input == Input.Send) FOLLOW_MS else PICK_MS, Intent.Play(input))
    }

    private fun post(
        delay: Long,
        intent: Intent,
    ) {
        busy = true
        virtual.after(delay) {
            busy = false
            if (intent is Intent.Play) next++
            session.intent(intent)
        }
    }
}
