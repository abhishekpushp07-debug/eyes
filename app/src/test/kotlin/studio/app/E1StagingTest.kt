package studio.app

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.Loader
import studio.engine.session.PackSource
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AppDispatchers
import studio.kernel.AssetId
import studio.kernel.Fold
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val FIRST = 0
private const val FIRST_TICK = 0L
private const val SENDS = 17
private const val CHOICES = 11
private const val PROOFS = 3
private const val ONCE = 1
private const val INPUT_LIMIT = 100
private const val MAX_STAGES = 8
private const val HOLDS = 3
private const val BASELINE = 0.30
private const val CAP = 1.25
private const val FOLLOW_MS = 1_000L
private const val PICK_MS = 2_000L

internal class E1StagingTest {
    private val episode = EpisodeOne()
    private val title = episode.title
    private val id = title.manifest.id.value
    private val scored = episode.pack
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
        val routes = listOf(SliceRoute.BEST, SliceRoute.OTHER, SliceRoute.SECOND_CHANCE)
        for (route in routes) verify(route, curve.last())
    }

    private fun verify(
        route: SliceRoute,
        ending: Double,
    ) {
        val plain = unstaged()
        val twin = episode.simulate(route)
        val script = twin.script(title, scored)
        assertEquals(script, twin.script(title, plain))
        val counts = script.inputs.groupingBy { it.javaClass.simpleName }.eachCount()
        assertEquals(route.expectedInputs(), counts)
        val baseline = SessionReplay(title, plain, script).run()
        val staged = SessionReplay(title, scored, script).run()
        assertEquals(ending, staged.beforeLock)
        assertEquals(ending, staged.atLock)
        assertEquals(ending, staged.tension)
        assertTrue(staged.duration > baseline.duration)
        assertTrue(staged.duration <= baseline.duration * CAP)
        val timing = "${baseline.duration} -> ${staged.duration} ms"
        System.out.appendLine("$route $timing worldHash=${script.hash} inputs=$counts")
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

/** Keep the three P22.21 routes tied to the same episode oracle used by the joined app. */
private fun SliceTwin.script(
    title: TitlePack,
    pack: EpisodePack,
): Script {
    assertTrue(inputs.size < INPUT_LIMIT)
    val replay = SliceTwin(title, pack)
    val sequence = mutableListOf(replay.step.world.seq)
    for (input in inputs) {
        replay.apply(replay.step.world.submission(pack, input))
        sequence.add(replay.step.world.seq)
    }
    assertTrue(replay.done)
    assertEquals(hash, replay.hash)
    return Script(replay.inputs, replay.hash, sequence)
}

/** Comparison and search submit a region or a delivered message. The clock uses its option row. */
private fun World.submission(
    pack: EpisodePack,
    input: Input,
): Input {
    if (input !is Input.Choose) return input
    val choice = pack.interactions[input.interaction]
    val targets = choice.options[input.option].targets
    return when (choice.tool) {
        "compare" -> {
            Input.Submit(input.interaction, targets.single() as Target.Hotspot)
        }

        "search" -> {
            val target = targets.single() as Target.Message
            val rows = threads.getValue(target.thread).items.filterIsInstance<Item.Bubble>()
            val match =
                if (input.option == FIRST) {
                    val phrase = Fold.normalize(target.fragment)
                    require(phrase.isNotEmpty())
                    rows.single { phrase in Fold.normalize((it.body as? Body.Text)?.text.orEmpty()) }
                } else {
                    rows.single { (it.body as? Body.Media)?.kind == "voice" }
                }
            Input.Submit(input.interaction, target.thread, match.seq)
        }

        else -> {
            input
        }
    }
}

private fun SliceRoute.expectedInputs(): Map<String, Int> =
    mapOf(
        "Send" to if (this == SliceRoute.OTHER) SENDS.dec() else SENDS,
        "Choose" to if (this == SliceRoute.SECOND_CHANCE) CHOICES.inc() else CHOICES,
        "Present" to if (this == SliceRoute.OTHER) PROOFS.dec() else PROOFS,
        "Act" to ONCE,
        "PinIt" to ONCE,
        "Fill" to ONCE,
        "Submit" to if (this == SliceRoute.OTHER) ONCE else ONCE.inc(),
    )

private class ReplayPacks(
    private val title: TitlePack,
    private val pack: EpisodePack,
) : PackSource {
    override suspend fun titles() = listOf(title.manifest.id)

    override suspend fun title(id: TitleId) = Outcome.Ok(title.also { check(id == it.manifest.id) })

    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> {
        check(key == EpisodeKey(pack.header.title, pack.header.season, pack.header.episode))
        return Outcome.Ok(pack)
    }

    override fun openAsset(
        title: TitleId,
        asset: AssetId,
    ): Nothing = error("Staging does not read raw assets")
}

private data class Playback(
    val duration: Long,
    val beforeLock: Double?,
    val atLock: Double?,
    val tension: Double?,
)

private class SessionReplay(
    private val title: TitlePack,
    pack: EpisodePack,
    private val script: Script,
) {
    private val virtual =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                val source = ReplayPacks(title, pack)
                val graph = TestGraph(AppDispatchers(dispatcher, dispatcher, dispatcher), source, clock).graph
                Loader(scope, source, graph::store, clock, dispatcher, dispatcher, debug = true)
            },
            { MutableStateFlow(Unit) },
        )
    private lateinit var session: TitleSession
    private var busy = false
    private var next = FIRST

    fun run(): Playback =
        virtual.use {
            virtual.scope.launch { session = assertNotNull(virtual.director.open(title.manifest.id).getOrNull()) }
            virtual.advance(FIRST_TICK)
            var previous: Double? = null
            var lock: Pair<Double?, Double?>? = null
            var end: Playback? = null
            virtual.observe(session.state) { state ->
                val level = state.director.tension?.level
                // The ending is visible before its minimum display time elapses.
                if (lock == null && state.director.ending != null) lock = previous to level
                previous = level
                if (state.status == SessionStatus.EPISODE_ENDED && end == null) {
                    val (before, at) = assertNotNull(lock)
                    end = Playback(virtual.nowMs, before, at, level)
                }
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
            assertEquals(script.inputs.size, final.committedInputs)
            assertEquals(script.hash, session.debugHash())
            session.intent(Intent.Close)
            virtual.advanceUntilIdle()
            assertEquals(SessionStatus.CLOSED, session.state.value.status)
            assertNotNull(end)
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
