package studio.engine

import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import studio.engine.director.Pace
import studio.engine.query.ComparisonFeedback
import studio.engine.query.argumentMessage
import studio.engine.query.argumentView
import studio.engine.query.submitAnswer
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.kernel.PinId
import studio.script.model.ir.Body
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Details
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OpContext
import studio.script.model.ir.Phrase
import studio.script.model.ir.Target
import studio.testkit.EngineDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class ArgumentViewTest {
    @Test
    fun aRevealedMessageCanMissLocallyButAnUnheldPinCannotEvenBeAttached() =
        atTool("cross") { question ->
            val frame = director.state.value
            val prompt = assertNotNull(frame.interaction)
            val board = assertNotNull(director.argumentView(frame, prompt))
            assertEquals(setOf("claim", "missLimit"), board.fields.keys)
            assertTrue(board.images.isEmpty() && prompt.options.isEmpty())
            assertNull(director.argumentView(frame, prompt.copy(index = prompt.index.inc())))
            val thread = assertIs<OpContext.InThread>(prompt.context)
            val row =
                frame.view
                    .items(thread)
                    .filterIsInstance<Item.Bubble>()
                    .last()
            val message = Target.Message(thread.id, assertIs<Body.Text>(row.body).text, row.seq)
            assertEquals(message, director.argumentMessage(frame, thread.id, row.seq))
            assertNull(director.argumentMessage(frame, thread.id, frame.view.revealed.inc()))
            val evidence = board.evidence.toMap()
            assertTrue(message in evidence)
            assertTrue(Target.Thread(thread.id) in evidence)
            val claim =
                assertIs<Target.Against>(
                    question.options
                        .first()
                        .targets
                        .first(),
                ).claim
            val misses = mutableListOf<SessionState>()
            val before = director.journal

            fun attach(item: Target) =
                director.submitAnswer(frame, Input.Submit(prompt.index, Target.Against(claim, item)), misses::add)

            val absent = listOf(Target.Pin(PinId("absent")), Target.Message(thread.id, "Nobody has said this"))
            for (thing in absent) {
                assertFalse(attach(Details(thing)), "$thing")
                assertFalse(attach(Phrase(thing, "said")), "$thing")
            }
            assertFalse(attach(Target.Pin(PinId("absent"))))
            assertTrue(misses.isEmpty())
            assertTrue(attach(message))
            assertSame(frame, misses.single())
            advanceUntilIdle()
            assertSame(before, director.journal)
        }

    @Test
    fun onlyConcreteClaimsWithSupportedLengthsCanCommit() =
        atTool("cross") { question ->
            val frame = director.state.value
            val prompt = assertNotNull(frame.interaction)
            val board = assertNotNull(director.argumentView(frame, prompt))
            assertEquals(setOf(SINGLE, PAIR), board.lengths)
            val answer =
                question.options
                    .flatMap { it.targets }
                    .filterIsInstance<Target.Against>()
                    .single { (it.target as? Target.Sequence)?.openTail == false }
            val items = assertIs<Target.Sequence>(answer.target).items
            val evidence = board.evidence.toMap()
            assertTrue(items.all { it in evidence })
            val extra = evidence.keys.first { it is Target.Message }
            val before = director.journal

            fun submit(target: Target) =
                director.submitAnswer(frame, Input.Submit(prompt.index, target)) { error("Unexpected local miss") }

            assertFalse(submit(answer.target))
            assertFalse(submit(answer.copy(claim = ClaimId("absent"))))
            assertFalse(submit(answer.copy(target = Target.Sequence(items, openTail = true))))
            assertFalse(submit(answer.copy(target = Target.Sequence(items.take(SINGLE)))))
            assertFalse(submit(answer.copy(target = Target.Sequence(items + extra))))
            assertTrue(submit(answer))
            advanceUntilIdle()
            val option = question.options.indexOfFirst { answer in it.targets }
            val kept = assertIs<Input.Submit>(director.journal.inputs.last())
            assertEquals(before.append(kept), director.journal)
            assertEquals(option, assertIs<Target.Pick>(kept.target, "which thing it was, and never its words").option)
            assertEquals(option, kept.option)
            assertNull(director.argumentView(frame, prompt))
            assertFalse(submit(answer))
        }

    @Test
    fun comparisonHintsStayLocalAndRetireWithTheQuestion() =
        atTool("compare") { question ->
            val frame = director.state.value
            val prompt = assertNotNull(frame.interaction)
            val board = assertNotNull(frame.argumentView(prompt))
            val layers =
                setOf("earlier", "later").map {
                    board.fields
                        .getValue(it)
                        .jsonPrimitive.content
                }
            assertEquals(layers.toSet(), board.images.keys)
            assertTrue(board.evidence.isEmpty() && prompt.options.isEmpty())
            val hints = ComparisonFeedback(director)
            val limit =
                board.fields
                    .getValue("missLimit")
                    .jsonPrimitive.int
            repeat(limit) { before ->
                assertTrue(hints.options(frame).isEmpty())
                assertEquals(before.inc(), hints.record(frame))
            }
            val option = hints.options(frame).first()
            val source = question.options[option.index]
            assertEquals(source.label, option.label)
            val chosen = mutableListOf<Target>()
            assertFalse(hints.confirm(frame, option.copy(tried = true), chosen::add))
            assertTrue(hints.confirm(frame, option, chosen::add))
            assertEquals(source.targets.single(), chosen.single())
            assertSame(frame, director.state.value)
            perform(Intent.Play(Input.Submit(prompt.index, chosen.single())))
            assertTrue(hints.options(frame).isEmpty())
            assertFalse(hints.confirm(frame, option, chosen::add))
            assertEquals(SINGLE, chosen.size)
        }

    /** Drive the compiled mini fixture through the same prompts and episode carry as the session. */
    private fun atTool(
        tool: String,
        check: SessionClock.(InteractionDef) -> Unit,
    ) {
        val driver = EngineDriver.forTitle("mini")
        driver.start(FIRST)
        val carry =
            if (tool == "cross") {
                val result = assertNotNull(driver.runPolicy(FirstRight).world.result)
                driver.start(SECOND)
                result.carry
            } else {
                Carry()
            }
        driver.fixture.sessionClock(carry).use { time ->
            time.perform(Intent.SetPace(Pace.INSTANT))
            time.perform(Intent.Unlock())
            time.followNotices()
            driver.runPolicy { fixture, step ->
                if (time.director.state.value.interaction
                        ?.tool == tool
                ) {
                    return@runPolicy null
                }
                val input = assertNotNull(FirstRight(fixture, step))
                time.perform(Intent.Play(input))
                time.followNotices()
                input
            }
            val prompt = assertNotNull(time.director.state.value.interaction)
            time.check(driver.fixture.second.interactions[prompt.index])
        }
    }

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
        const val SINGLE = 1
        const val PAIR = 2
    }
}
