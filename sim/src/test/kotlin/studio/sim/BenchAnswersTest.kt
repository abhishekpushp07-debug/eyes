package studio.sim

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.bench.Bench
import studio.engine.director.Pace
import studio.engine.query.InteractionView
import studio.engine.query.confirmLocalToolOption
import studio.engine.query.localToolOptions
import studio.engine.query.routeAnswer
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundClock
import studio.script.model.story.SoundSide
import studio.script.model.story.SoundTable
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import java.nio.file.Path
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Plays the title of Phase 62 through the doors a screen has: by what a finger says, and by the list after three misses. */
@Suppress("MagicNumber")
internal class BenchAnswersTest {
    @get:Rule val output = TemporaryFolder()
    private val porch = AssetId("porch")
    private val stair = AssetId("stair")
    private val attic = AssetId("attic")

    private val title by lazy {
        val source = ManifestReader.read(Fixtures.repoRoot().resolve("titles/_fixtures/p62")).getOrNull()
        val packs: Path? = Emitter.emit(assertNotNull(source), output.newFolder().toPath()).getOrNull()
        assertNotNull(CompiledInputs.read(assertNotNull(packs)).getOrNull())
    }

    /** The right thing, as a player finds it who hears nothing: by the words of the sounds and the slip with the hour. */
    private fun SoundTable.read(question: Int): Target {
        val (porch, stair, attic) = benches

        fun SoundBench.reads(words: String) = marks.single { words in it.text }

        fun SoundBench.hum() = marks.first { layer(it)?.kind == LayerKind.ROOM }.text
        return listOf(
            // A finger lands a little beside what it means.
            Bench.moment(porch.note, porch.reads("rumble").fromMs + BESIDE),
            Bench.moment(stair.note, stair.reads("trips").fromMs - BESIDE),
            Bench.side(attic.note, attic.side(attic.reads("deep voice"))),
            SoundClock(hours.single(), stair.reads("stroke of metal").fromMs).answer,
            Target.File(benches.single { it != stair && it.hum() == stair.hum() }.note),
        )[question]
    }

    /** For each kind of question the wrong thing that a finger can say, and what no option knows. */
    private fun TitleSession.errs(
        form: Bench.Form,
        question: Int,
    ): List<Target> =
        when (form) {
            Bench.Form.SIDE -> {
                listOf(Bench.side(attic, SoundSide.RIGHT), Bench.side(porch, SoundSide.LEFT))
            }

            // Under the last second it would mean that the note began a minute earlier.
            Bench.Form.CLOCK -> {
                val bell = assertNotNull(Bench.revealed(this, state.value)).hours.single()
                listOf(0L, 119_000L).map { SoundClock(bell, it).answer }
            }

            Bench.Form.ROOMS -> {
                listOf(attic, stair).map(Target::File)
            }

            Bench.Form.MOMENT -> {
                val seconds = mapOf(porch to listOf(14_000L, 2_000L), stair to listOf(1_500L, 10_000L))
                val note = about(question)
                seconds.getValue(note).map { Bench.moment(note, it) }
            }
        }

    private val pack get() = title.episodes.single()

    private fun about(question: Int): AssetId {
        val pc = pack.ops.indexOfFirst { it is Op.Ask && it.interaction == question }
        val named = assertNotNull(pack.direction["choice.$pc"]?.get("reference"))
        return AssetId(named.jsonPrimitive.content)
    }

    /** The place in the list of an answer that is right, or of one that is not. */
    private fun named(
        question: Int,
        right: Boolean,
    ) = pack.interactions[question].options.indexOfFirst { (it.result == ChoiceResult.RIGHT) == right }

    private fun options(question: Int) = pack.interactions[question].options.map { it.label }

    private fun session() =
        VirtualDirector<TitleSession, SessionState>(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title.title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        )

    private fun play(
        right: Boolean,
        list: Boolean,
    ): Set<Bench.Form> {
        val forms = mutableSetOf<Bench.Form>()
        val seen = mutableSetOf<Int>()
        session().use { time ->
            val session = time.director
            val chat =
                OpContext.InThread(
                    title.title.cast.threads
                        .single()
                        .id,
                )
            for (intent in listOf(
                Intent.SetPace(Pace.INSTANT),
                Intent.Unlock(),
                Intent.Focus(chat),
            )) {
                session.intent(intent)
            }
            repeat(LIMIT) {
                time.advance(1_000)
                val question = session.state.value.interaction ?: return@repeat
                val form = Bench.form(session, session.state.value)
                // Who has answered wrongly is asked again, and the second time the robot knows.
                val good = !seen.add(question.index) || right
                if (form == null) {
                    session.intent(Intent.Play(Input.Choose(question.index, named(question.index, good))))
                } else {
                    forms += form
                    session.answer(question, form, good, list)
                }
            }
            val end = session.state.value
            assertEquals(
                SessionStatus.EPISODE_ENDED,
                end.status,
                "right=$right list=$list stands still at ${end.interaction}",
            )
        }
        return forms
    }

    private fun TitleSession.answer(
        question: InteractionView,
        form: Bench.Form,
        right: Boolean,
        list: Boolean,
    ) {
        val frame = state.value
        val good = assertNotNull(Bench.revealed(this, frame)).read(question.index)
        val (bad, unknown) = errs(form, question.index)
        if (!list) {
            assertTrue(route(frame, question, if (right) good else bad), "$form")
            return
        }
        for (misses in 0..2) {
            assertTrue(localToolOptions(frame, misses, 0).isEmpty(), "$form opens after $misses")
            assertEquals(false, route(frame, question, unknown), "$form")
        }
        val rows = localToolOptions(frame, 3, 0)
        assertEquals(options(question.index), rows.map { it.label }, "$form")
        assertTrue(confirmLocalToolOption(frame, rows[if (right) 0 else 1], 3, 0) {}, "$form")
    }

    /** True when it is sent on, false when it is a miss. */
    private fun TitleSession.route(
        frame: SessionState,
        question: InteractionView,
        target: Target,
    ): Boolean {
        var missed = false
        val taken =
            routeAnswer(frame, Input.Submit(question.index, target), { missed = true }) { intent(Intent.Play(it)) }
        assertTrue(taken, "$target is refused")
        return !missed
    }

    @Test
    fun aRobotReachesTheEndByEveryAnswerAndByEveryList() {
        for (right in listOf(true, false)) {
            for (list in listOf(true, false)) {
                assertEquals(Bench.Form.entries.toSet(), play(right, list), "right=$right list=$list")
            }
        }
    }

    private companion object {
        const val LIMIT = 200
        const val BESIDE = 400L
    }
}
