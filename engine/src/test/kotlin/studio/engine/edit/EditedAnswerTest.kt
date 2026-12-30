package studio.engine.edit

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.SessionClock
import studio.engine.casefile.Answers
import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.query.Cases
import studio.engine.query.argumentMessage
import studio.engine.query.argumentView
import studio.engine.query.confirmSearchOption
import studio.engine.query.searchOptions
import studio.engine.query.submitAnswer
import studio.engine.search.PhoneSearch
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.sessionClock
import studio.engine.vm.Input
import studio.engine.world.PlayerPin
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Grounds
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Phrase
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.Edit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** "Which message says it?" is answered with the words that stand on the screen, or with those the player kept. */
@Suppress("MagicNumber")
internal class EditedAnswerTest {
    /** Line 3 gives 2 new words, 5 takes 4 down, and 7 and 8 change 6 twice. */
    private val lines =
        listOf(
            said("The gate is open", 0),
            said("Bring the lamp", 1),
            edited(ann, "Bring the rope", 2),
            said("Nobody saw us", 3),
            Op.Sys(SysEvent(Edit.DELETED), dusk + 4),
            said("Come at nine", 5),
            edited(ann, "Come at ten", 6),
            edited(ann, "Come at eleven", 7),
        )
    private val edits = listOf(3 to 2, 5 to 4, 7 to 6, 8 to 6).map { (at, of) -> Edit(line(at), line(of)) }

    private fun said(
        words: String,
        minute: Long,
    ) = Op.Say(ann.id, Body.Text(words), dusk + minute)

    /** What went into the journal after the one question whose answer is [wanted]. */
    private fun played(
        wanted: Target,
        tool: String = "search",
        act: TitleSession.(SessionClock) -> Unit,
    ): List<Input> {
        val option = OptionDef("It", targets = listOf(wanted))
        val question = InteractionDef(Presentation.TOOL, tool, Resolution.COMMIT, "Which?", null, listOf(option))
        val fields = "choice.${lines.size + 1}" to JsonObject(mapOf("missLimit" to JsonPrimitive(3)))
        val script = episode(1, listOf(Op.Enter(open)) + lines + Op.Ask(0), *edits.toTypedArray())
        val pack =
            studio.script.model.ir.EpisodePack(
                script.header,
                script.ops,
                listOf(question),
                direction = script.direction + fields,
            )
        return (title to pack).sessionClock().use { time ->
            for (one in listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(open))) time.perform(one)
            assertEquals(lines.size, time.director.state.value.view.revealed)
            for (seq in 1..lines.size) time.perform(Intent.Play(Input.SavePin(well, seq)))
            val before = time.director.journal.inputs.size
            time.director.act(time)
            time.advanceUntilIdle()
            time.director.journal.inputs
                .drop(before)
        }
    }

    /** The [row] of a changed message is the line that gave it these words: its own still says the first ones. */
    private fun message(
        words: String,
        row: Int? = null,
    ) = Target.Message(well, words, row)

    /** The answer to a question for [words]: taken, a miss that he is told of, or refused. */
    private fun answer(
        words: String,
        input: Input.Submit,
    ): String {
        var told = ""
        val journal =
            played(message(words)) { if (!submitAnswer(state.value, input) { told = "miss" }) told = "refused" }
        return if (journal.isEmpty()) told else "taken"
    }

    @Test
    fun anOpenMessageAnswersWithTheWordsItHasNow() {
        fun touched(seq: Int) = Input.Submit(0, well, seq)
        assertEquals("taken", answer("The gate is open", touched(1)))
        assertEquals("taken", answer("Bring the rope", touched(2)))
        assertEquals("miss", answer("Bring the lamp", touched(2)))
        assertEquals("taken", answer("Come at eleven", touched(6)))
        assertEquals("miss", answer("Come at ten", touched(6)))
        assertEquals("refused", answer("Come at ten", touched(7)), "these words stand nowhere any more")
        for (gone in listOf(4, 5)) assertEquals("refused", answer("Nobody saw us", touched(gone)))
    }

    /** Each pin holds one wording. The older one is right where the question asks for it, and the newer one is not. */
    @Test
    fun whatHeKeptAnswersWithTheWordsHeTook() {
        fun kept(seq: Int) = Input.Submit(0, PlayerPin(well, seq, 1))
        assertEquals("taken", answer("Bring the lamp", kept(2)))
        assertEquals("miss", answer("Bring the lamp", kept(3)))
        assertEquals("taken", answer("Bring the rope", kept(3)))
        assertEquals("miss", answer("Bring the rope", kept(2)))
        assertEquals("taken", answer("Come at ten", kept(7)))
        assertEquals("taken", answer("Nobody saw us", kept(4)), "he has it, though it came down")
        assertEquals("refused", answer("Nobody saw us", kept(5)))
        assertEquals("refused", answer("Bring the rope", kept(9)))
    }

    @Test
    fun aWordMarkedInAMessageIsMarkedInWhatItSaysNow() {
        fun marked(
            words: String,
            seq: Int?,
        ) = played(Phrase(message("Bring the rope"), "rope")) {
            submitAnswer(state.value, Input.Submit(0, Phrase(message(words), words.substringAfterLast(' ')), seq)) {}
        }.size
        assertEquals(1, marked("Bring the rope", 2))
        assertEquals(1, marked("Bring the rope", null))
        assertEquals(0, marked("Bring the lamp", 2))
        assertEquals(0, marked("Bring the lamp", null))
    }

    @Test
    fun theSearchHandsInWhatItFound() {
        fun found(
            words: String,
            seq: Int,
        ): String {
            var told = "refused"
            val taken =
                played(message(words)) {
                    PhoneSearch(this, title).use { search ->
                        assertTrue(search.query("bring").isNotEmpty())
                        if (search.confirm(state.value, well, seq, { told = "miss" }, {}) &&
                            told != "miss"
                        ) {
                            told = "taken"
                        }
                    }
                }
            return if (taken.isEmpty() && told == "taken") "lost" else told
        }
        assertEquals("taken", found("Bring the rope", 2))
        assertEquals("miss", found("Bring the lamp", 2))
        assertEquals("refused", found("Nobody saw us", 4))
    }

    /** After enough misses the list of answers opens. It knows the message by its last words too. */
    @Test
    fun theListOfAnswersKnowsTheLastWords() {
        fun chosen(words: String) =
            played(message(words)) {
                val rows = searchOptions(state.value, 99, 0)
                rows.singleOrNull()?.let { confirmSearchOption(state.value, it, 99, 0) {} }
            }
        assertEquals(listOf<Input>(Input.Choose(0, 0)), chosen("Bring the rope"))
        assertEquals(emptyList(), chosen("Bring the wood"))
    }

    /** What can be laid on a table is what the chats say now, and nothing that came down. */
    @Test
    fun aTableTakesTheLastWords() {
        val now = listOf("The gate is open", "Bring the rope", "Come at eleven")
        val wanted = SetOf(setOf(message("Bring the rope"), message("Come at eleven")))
        val taken =
            played(wanted, "cross") {
                val frame = state.value
                val board = checkNotNull(argumentView(frame, checkNotNull(frame.interaction)))
                assertEquals(
                    now,
                    board.evidence.mapNotNull {
                        (it.first as? Target.Message)
                            ?.takeIf { row ->
                                row.thread ==
                                    well
                            }?.fragment
                    },
                )
                assertEquals(message("Bring the rope", 3), argumentMessage(frame, well, 2))
                assertEquals(message("Bring the rope", 3), argumentMessage(frame, well, 3))
                assertNull(argumentMessage(frame, well, 4))
                assertTrue(submitAnswer(frame, Input.Submit(0, wanted)) { error("no miss") })
            }
        assertEquals(1, taken.size)
    }

    /** Each piece names its line. One that named the row of the message would be judged by the words of before. */
    @Test
    fun thePiecesInHisHandCountWithTheirLastWords() {
        fun given(vararg words: String) =
            played(SetOf(words.map { message(it) }.toSet()), "cross") {
                val frame = state.value
                val pieces = listOf(2, 6).mapNotNull { argumentMessage(frame, well, it) }
                assertEquals(listOf(message("Bring the rope", 3), message("Come at eleven", 8)), pieces)
                submitAnswer(frame, Input.Submit(0, SetOf(pieces.toSet()))) {}
            }.singleOrNull()
        assertEquals(Input.Choose(0, 0), given("Bring the rope", "Come at eleven"))
        assertNull(given("Bring the lamp", "Come at nine"), "he is told of the miss, and the story goes on asking")
    }

    /** He finds the refused table again with what its messages say on the screen. */
    @Test
    fun aCaseKeepsAChangedMessageThroughARefusal() {
        val legs = listOf("The gate is open", "Bring the rope").map { SetOf(setOf(message(it))) }
        val wanted = Grounds(legs)
        val taken =
            played(wanted, "case") { time ->
                val weak = mutableListOf<Cases.Weak>()
                val laid = listOf<Target>(message("Bring the rope", 3), message("Come at eleven", 8))
                assertTrue(Cases.lay(this, state.value, null, laid, weak::add))
                time.advanceUntilIdle()
                assertEquals(1, weak.size)
                assertEquals(laid, Cases.refused(this, state.value)?.papers?.toList())
                val old = listOf(message("Bring the lamp"), message("The gate is open"))
                assertFalse(Cases.lay(this, state.value, null, old, weak::add), "these words stand nowhere any more")
                val right = listOf(message("Bring the rope", 3), message("The gate is open", 1))
                assertTrue(Cases.lay(this, state.value, null, right, weak::add))
                time.advanceUntilIdle()
                val view = state.value.view
                val given = Answers(title, checkNotNull(view.pack), view, emptyList()).read().single()
                assertEquals("Bring the rope, The gate is open", given.answer.said)
            }
        assertEquals(2, taken.size)
    }
}
