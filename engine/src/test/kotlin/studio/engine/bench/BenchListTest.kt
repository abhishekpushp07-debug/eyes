package studio.engine.bench

import org.junit.Test
import studio.engine.SessionClock
import studio.engine.bench.BenchStory.bench
import studio.engine.bench.BenchStory.chat
import studio.engine.bench.BenchStory.hour
import studio.engine.bench.BenchStory.text
import studio.engine.bench.BenchStory.voice
import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.query.confirmLocalToolOption
import studio.engine.query.localToolOptions
import studio.engine.query.routeAnswer
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.sessionClock
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.Rng
import studio.kernel.StoryClock
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Moment
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.SoundClock
import studio.script.model.story.SoundSide
import studio.script.model.story.SoundTable
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Plays a question of every form through the doors that a screen has: an answer, or a row of the list after three misses. */
@Suppress("MagicNumber")
class BenchListTest {
    private val one = AssetId("one")
    private val gong = hour("gong", LogRowTarget(BenchStory.register, 1))

    /** For each question what is declared right and wrong, what a finger says when it is right, and what it says when it misses. */
    private class Case(
        val right: Target,
        val wrong: Target,
        val said: Target,
        val missed: Target,
    )

    private val cases =
        listOf(
            Case(Moment(one, 250, 25), Moment(one, 60, 25), Bench.moment(one, 5_500), Bench.moment(one, 5_520)),
            Case(
                Target.Hotspot(one, "left"),
                Target.Hotspot(AssetId("two"), "right"),
                Bench.side(one, SoundSide.LEFT),
                Bench.side(one, SoundSide.RIGHT),
            ),
            Case(
                Target.Time(StoryClock(970), StoryClock(970)),
                Target.Time(StoryClock(900), StoryClock(901)),
                SoundClock(gong, 100_000).answer,
                SoundClock(gong, 5_000).answer,
            ),
            Case(
                Target.File(AssetId("two")),
                Target.File(AssetId("side")),
                Target.File(AssetId("two")),
                Target.File(one),
            ),
        )

    private val story =
        run {
            val options = listOf(OptionDef("A", flags = listOf(FlagId("SHOW"))), OptionDef("B"))
            val branch = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "", null, options)
            val questions =
                cases.map { case ->
                    val rows =
                        listOf(
                            OptionDef(
                                "Never",
                                result = ChoiceResult.WRONG,
                                targets = listOf(Target.File(AssetId("later"))),
                            ),
                            OptionDef("Wrong", result = ChoiceResult.WRONG, targets = listOf(case.wrong)),
                            OptionDef("Right", targets = listOf(case.right)),
                        )
                    InteractionDef(Presentation.TOOL, "bench", Resolution.RETRY, "Which?", null, rows)
                }
            val show = assertNotNull(FlagExpr.parse("SHOW").getOrNull())
            val before =
                listOf(voice("one"), Op.Ask(0), Op.JumpUnless(show, 5), voice("side"), voice("two"), text("Register"))
            val sound = SoundTable(listOf("one", "two", "side", "later").map(::bench), listOf(gong))
            BenchStory.story(before + (1..4).map(Op::Ask), listOf(branch) + questions, sound, registerAt = 6)
        }

    private fun play(
        side: Boolean,
        look: SessionClock.() -> Unit,
    ) = story.sessionClock().use { time ->
        for (intent in listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(chat))) time.perform(intent)
        time.perform(Intent.Play(Input.Choose(0, if (side) 0 else 1)))
        time.look()
    }

    /** How the answer fared: null refused, false a miss, true sent on. */
    private fun SessionClock.say(target: Target): Boolean? {
        val frame = director.state.value
        var fared: Boolean? = null
        val input = Input.Submit(assertNotNull(frame.interaction).index, target)
        val taken =
            director.routeAnswer(frame, input, { fared = false }) { answer ->
                director.playFrom(frame, answer) { ok, _ -> fared = ok }
            }
        advanceUntilIdle()
        assertEquals(taken, fared != null)
        return fared
    }

    private fun SessionClock.rows(misses: Int) = director.localToolOptions(director.state.value, misses, 0)

    private fun SessionClock.pick(label: String): Input {
        var accepted = false
        val row = rows(3).single { it.label == label }
        assertTrue(director.confirmLocalToolOption(director.state.value, row, 3, 0) { accepted = it })
        advanceUntilIdle()
        assertTrue(accepted)
        return director.journal.inputs.last()
    }

    @Test
    fun aMissIsAMissAndWhatIsHiddenIsNotEvenThat() =
        play(side = false) {
            for (case in cases) {
                assertEquals(null, say(Bench.moment(AssetId("later"), 0)))
                assertEquals(null, say(Target.File(AssetId("later"))))
                assertEquals(null, say(Target.File(AssetId("side"))), "On this road it never came")
                assertEquals(null, say(Target.Text("anything")))
                assertEquals(false, say(case.missed))
                assertEquals(true, say(case.said))
            }
            assertEquals(SessionStatus.EPISODE_ENDED, director.state.value.status)
        }

    @Test
    fun theListOpensAfterThreeMissesAndSubmitsWhatItsRowDeclares() {
        for (side in listOf(true, false)) {
            play(side) {
                for (index in cases.indices) {
                    assertTrue(rows(2).isEmpty())
                    val wrong = side || index < cases.lastIndex
                    assertEquals(listOfNotNull("Wrong".takeIf { wrong }, "Right"), rows(3).map { it.label })
                    if (wrong) assertEquals(Input.Choose(index + 1, WRONG), pick("Wrong"))
                    assertEquals(Input.Choose(index + 1, RIGHT), pick("Right"))
                }
                assertEquals(SessionStatus.EPISODE_ENDED, director.state.value.status)
            }
        }
    }

    @Test
    fun aRobotNeverStandsStill() {
        repeat(200) { seed ->
            var chance = Rng(seed.toLong())

            fun draw(bound: Int): Int = chance.nextInt(bound).also { chance = it.second }.first

            play(side = draw(2) == 0) {
                var misses = 0
                var steps = 0
                while (director.state.value.status == SessionStatus.PLAYING) {
                    val index = assertNotNull(director.state.value.interaction).index
                    val case = cases[index - 1]
                    val open = rows(misses).filterNot { it.tried }
                    assertFalse(open.any { it.label == "Never" })
                    if (open.isNotEmpty() && draw(2) == 0) {
                        pick(open[draw(open.size)].label)
                    } else if (say(if (draw(4) == 0) case.said else case.missed) == false) {
                        misses++
                    }
                    if (director.state.value.interaction
                            ?.index != index
                    ) {
                        misses = 0
                    }
                    assertTrue(steps++ < 200, "Seed $seed stands still at question $index")
                }
            }
        }
    }
}

/** The places of the two rows among the options. The journal keeps the option and not the thing. */
private const val WRONG = 1
private const val RIGHT = 2
