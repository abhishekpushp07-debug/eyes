package studio.engine.paper

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.SessionClock
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.followNotices
import studio.engine.paper.StatementReader.Signing
import studio.engine.perform
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.ViewState
import studio.engine.sessionClock
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.ir.Body
import studio.script.model.ir.ClauseTarget
import studio.script.model.story.ClauseRule
import studio.script.model.story.Statement
import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class StatementReaderTest {
    private val SessionClock.frame: SessionState get() = director.state.value

    private fun atTheDesk(
        form: Statement = Desk.form,
        check: SessionClock.(StatementReader) -> Unit,
    ) = Desk.episode(form).sessionClock().use { time ->
        time.perform(Intent.SetPace(Pace.INSTANT))
        time.perform(Intent.Unlock())
        time.followNotices()
        time.check(StatementReader(time.director))
    }

    private fun SessionClock.sign(
        reader: StatementReader,
        page: Composition,
    ): Signing = reader.sign(frame, page) { perform(Intent.Play(it)) }

    private fun SessionClock.begun(
        ask: Int,
        vararg picked: String,
    ): SessionState {
        val player = ViewState.Player(writing = ViewState.Writing(ask, picked.toList().toPersistentList()))
        return frame.copy(viewState = ViewState(player))
    }

    private fun StatementReader.page(frame: SessionState) = assertNotNull(open(frame)).page

    @Test
    fun aPageThatBreaksItsRuleIsNeverSent() =
        atTheDesk { reader ->
            val page = reader.page(frame)
            assertEquals(Signing.EMPTY, sign(reader, page))
            assertEquals(Signing.MISSING, sign(reader, page.write(OPENED)))
            assertEquals(emptyList(), director.journal.inputs)
        }

    @Test
    fun twoSentencesThatShutEachOtherOutAreSentOneAtATime() {
        val tagged = Desk.form.clauses.map { if (it.id == "knew") it.copy(says = listOf("knew")) else it }
        val rule = ClauseRule("Did you know, or did you open it?", apart = listOf("deed", "knew"))
        val form = Desk.form.copy(clauses = tagged, rules = listOf(rule))
        atTheDesk(form) { reader ->
            assertEquals(Signing.MISSING, sign(reader, reader.page(frame).write(OPENED).write(KNEW)))
            assertEquals(emptyList(), director.journal.inputs)
            assertEquals(Signing.SENT, sign(reader, reader.page(frame).write(KNEW)))
        }
        atTheDesk(form) { reader -> assertEquals(Signing.SENT, sign(reader, reader.page(frame).write(OPENED))) }
    }

    @Test
    fun thePageComesBackAsItWasGivenAndTheInkIsDry() =
        atTheDesk { reader ->
            val first = reader.page(frame).write(KNEW).write(TUESDAY)
            assertEquals(Signing.SENT, sign(reader, first))
            val back = reader.page(frame)
            assertEquals(first.lines.map { it.text }, back.lines.map { it.text })
            assertEquals(Signing.SENT, sign(reader, back.takeBack(KNEW_PLACE).write(OPENED)))
            val given = director.journal.inputs.map { ((it as Input.Submit).target as ClauseTarget).picked }
            assertEquals(listOf(listOf("knew", "tuesday"), listOf("~knew", "tuesday", "opened")), given)
            assertEquals(listOf("And what did you do?", "Thank you."), said().filter { it in ANSWERS })
        }

    @Test
    fun aRefusedPageThatIsSignedAgainUnchangedIsRefusedAloudAgain() =
        atTheDesk { reader ->
            repeat(TWICE) { assertEquals(Signing.SENT, sign(reader, reader.page(frame).keep(TUESDAY))) }
            assertEquals(List(TWICE) { "And what did you do?" }, said().filter { it in ANSWERS })
        }

    /** The day stands on the page: written the first time, given back the second. */
    private fun Composition.keep(clause: Int) = if (places.any { it.standing != null }) this else write(clause)

    @Test
    fun aSignedPageCannotBeSignedAgain() =
        atTheDesk { reader ->
            val before = frame
            val page = reader.page(before).write(OPENED).write(MONDAY)
            assertEquals(Signing.SENT, sign(reader, page))
            assertNull(reader.open(frame))
            assertEquals(Signing.STALE, sign(reader, page))
            assertEquals(Signing.STALE, reader.sign(before, page) { error("An old frame was sent") })
            assertEquals(ONCE, director.journal.inputs.size)
        }

    /** He comes back, and the last lines before the question are told once more. He signs into them. */
    @Test
    fun whoSignsWhileTheStoryStillSpeaksHasSigned() =
        atTheDesk { reader ->
            val page = reader.page(frame).write(OPENED).write(MONDAY)
            val telling = frame.copy(director = frame.director.copy(mode = DirectorMode.REVEALING))
            assertNull(telling.decisionContext)
            var answer: Input.Submit? = null
            assertEquals(Signing.MISSING, reader.sign(telling, reader.page(frame).write(OPENED)) { answer = it })
            assertNull(answer)
            assertEquals(Signing.SENT, reader.sign(telling, page) { answer = it })
            assertEquals(page.answer, answer?.target)
            assertEquals(Signing.SENT, sign(reader, page))
            val gone = frame.copy(director = frame.director.copy(mode = DirectorMode.REVEALING))
            assertEquals(Signing.STALE, reader.sign(gone, page) { error("It was signed already") })
        }

    @Test
    fun aHalfWrittenPageIsStillThere() =
        atTheDesk { reader ->
            val other = begun(ONCE, "monday")
            assertEquals(emptyList(), reader.page(other).picked)
            assertEquals(listOf("opened"), reader.page(begun(ASK, "opened", "gone")).picked)
        }

    @Test
    fun nothingTheScreenCanReadNamesATag() =
        atTheDesk { reader ->
            val words = mutableSetOf<String>()
            assertNotNull(reader.open(frame)).let { collect(it, words) }
            collect(reader.page(frame).write(KNEW), words)
            assertTrue("I knew it was empty." in words && "Which day was it?" in words)
            assertEquals(emptySet(), words intersect setOf("day", "deed", "knew", "opened", "monday", "tuesday"))
        }

    /** Every text reachable through what another module can call. */
    private fun collect(
        value: Any?,
        words: MutableSet<String>,
    ) {
        if (value is String) words.add(value)
        if (value is PersistentList<*>) value.forEach { collect(it, words) }
        if (value?.javaClass?.packageName == "studio.engine.paper") value.readable().forEach { collect(it, words) }
    }

    /** An internal getter has a mangled name; a public one has none. */
    private fun Any.readable(): List<Any?> =
        javaClass.methods
            .filter { it.name.startsWith("get") && '$' !in it.name && it.name != "getClass" }
            .filter { it.parameters.isEmpty() && !Modifier.isStatic(it.modifiers) }
            .map { it.invoke(this) }

    private fun SessionClock.said() =
        director.world.threads.values
            .flatMap { it.items }
            .filterIsInstance<Item.Bubble>()
            .mapNotNull { (it.body as? Body.Text)?.text }

    private companion object {
        const val ASK = 0
        const val TUESDAY = 0
        const val MONDAY = 1
        const val OPENED = 2
        const val KNEW = 3
        const val KNEW_PLACE = 2
        const val ONCE = 1
        const val TWICE = 2
        val ANSWERS = setOf("And what did you do?", "Thank you.")
    }
}
