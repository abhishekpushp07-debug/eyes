package studio.sim

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import studio.engine.director.Pace
import studio.engine.paper.Papers
import studio.engine.query.InteractionView
import studio.engine.query.selectors
import studio.engine.query.submitAnswer
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.FileDef
import studio.script.model.ir.OpContext
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** An evening of the practice title of Phase 59, played through the same doors as the tools on the screen. */
@Suppress("MagicNumber") // Counted by hand in a small story.
internal object PaperEvening {
    const val BARS = "bars"
    const val COUNTER = "counter"

    /** In the order of the evening. What he puts on the counter is no table of papers. */
    val QUESTIONS = listOf("hand", "machine", "light", "layers", "fit", COUNTER, BARS)
    val FORMS = QUESTIONS - COUNTER
    val ORDER = listOf(ChoiceResult.RIGHT, ChoiceResult.WRONG)
    const val ASKED = "one page that says how"
    const val OPEN = "still in two"
    const val OWNED = "it was me"
    const val LATER = "ask again in the morning"
    const val SEED = 59L
    val ENOUGH = mapOf("hand" to 3, "machine" to 2)

    private val data =
        checkNotNull(CompiledInputs.read(Fixtures.repoRoot().resolve("build/titles/p59")).getOrNull())
    val title = data.title
    val pack = data.episodes.single()
    val wren = OpContext.InThread(ThreadId("wren"))
    val whole = PinId("P02")
    val slip = PinId("P01")
    val book = PinId("P03")

    fun Played.wholePage(): FileDef? =
        assertNotNull(director.revealedFiles(director.state.value)).files.find { it.id.value == "whole-page" }

    fun words(doc: String): List<String> =
        pack.direction
            .getValue("doc.$doc")
            .getValue("pages")
            .jsonArray
            .flatMap { it.jsonPrimitive.content.lines() }

    fun Played.said(words: String): Boolean = bubbles().any { words in it }

    fun Played.bubbles(): List<String> =
        runBlocking { director.selectors.timeline(wren).first() }
            .items
            .map { ((it as? Item.Bubble)?.body as? Body.Text)?.text.orEmpty() }

    /** What the question of this form takes, by what it leads to. */
    fun targets(form: String): Map<ChoiceResult, Target> =
        pack.interactions[QUESTIONS.indexOf(form)].options.associate { it.result to it.targets.single() }

    /** What stands in his pin folder now. */
    fun Played.pins(): Set<PinId> = runBlocking { director.selectors.pins.first() }.held

    fun Played.puts(
        question: InteractionView,
        pin: PinId,
    ): Boolean? {
        var taken: Boolean? = null
        director.playFrom(director.state.value, Input.Present(question.index, pin)) { accepted, _ -> taken = accepted }
        advanceUntilIdle()
        return taken
    }

    fun option(
        question: InteractionView,
        result: ChoiceResult,
    ): Target =
        pack.interactions[question.index]
            .options
            .single { it.result == result }
            .targets
            .single()

    fun played(walk: Played.() -> Unit) =
        Played(title, pack).use { played ->
            played.director.intent(Intent.SetPace(Pace.INSTANT))
            played.enter()
            played.walk()
        }

    fun Played.enter() {
        director.intent(Intent.Unlock())
        advanceUntilIdle()
        director.intent(Intent.Focus(wren))
        advanceUntilIdle()
    }

    fun Played.answer(): String {
        val session = director
        val frame = session.state.value
        val prompt = assertNotNull(frame.interaction)
        val form = assertNotNull(Papers.question(session, frame, prompt), prompt.prompt).form
        val right = option(prompt, ChoiceResult.RIGHT)
        var missed = 0
        val door = { target: Target -> session.submitAnswer(frame, Input.Submit(prompt.index, target)) { missed++ } }
        val proof = (right as? Target.Against)?.target as? SetOf
        if (proof == null) {
            assertTrue(door(right), form)
        } else {
            val enough = ENOUGH.getValue(form)
            assertEquals(enough, proof.enough, form)
            assertTrue(door(right.copy(target = SetOf(proof.items.take(enough.dec()).toSet()))), form)
            assertEquals(1, missed, "One place too few is a miss")
            assertTrue(door(right.copy(target = SetOf(proof.items.drop(proof.items.size - enough).toSet()))), form)
        }
        assertEquals(if (proof == null) 0 else 1, missed, form)
        advanceUntilIdle()
        return form
    }
}

internal typealias Played = SavedTitle
