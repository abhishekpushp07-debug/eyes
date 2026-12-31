package studio.engine.edit

import kotlinx.serialization.json.JsonObject
import studio.engine.query.Cases
import studio.engine.session.SessionStatus
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Grounds
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.Edit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * One evening in its own time: Ann writes, changes a message, and a case turns on what it said first. He keeps the message
 * as the chat does it, by the line that gave it the words of now. In the middle of the case the app is closed and opened.
 */
@Suppress("MagicNumber")
internal class KeptEveningTest {
    /** The operation and the row of a line are the same as long as the evening stays in one chat. */
    private val lines =
        listOf(
            Op.Enter(open),
            said("The gate is open", 0),
            said("Bring the lamp", 1),
            edited(ann, "Bring the rope", 2),
            said("Nobody saw us", 3),
        )
    private val message = 2

    private fun said(
        words: String,
        minute: Long,
    ) = Op.Say(ann.id, Body.Text(words), dusk + minute)

    private val rows =
        mapOf(
            "The gate is open" to 1,
            "Bring the lamp" to message,
            "Bring the rope" to 3,
            "Nobody saw us" to 4,
        )

    /** A piece as the screen gives it to him: it names the line that says these words. */
    private fun paper(
        words: String,
        row: Int? = rows[words],
        thread: ThreadId = well,
    ) = Target.Message(thread, words, row)

    private fun pack(
        before: List<Op>,
        wanted: String,
    ): EpisodePack {
        val option = OptionDef("It", targets = listOf(Grounds(listOf(SetOf(setOf(Target.Message(well, wanted)))))))
        val case = InteractionDef(Presentation.TOOL, Cases.KIND, Resolution.RETRY, "It was so.", null, listOf(option))
        val later = listOf(Op.Ask(0), Op.Enter(open), said("Then I know enough", 9))
        val script = episode(1, before + later, Edit(line(3), line(2)))
        val asked = "choice.${before.size}" to JsonObject(emptyMap())
        return EpisodePack(script.header, script.ops, listOf(case), direction = script.direction + asked).withHashes()
    }

    private fun phone(
        before: List<Op> = lines,
        wanted: String = "Bring the lamp",
    ) = EveningPhone(pack(before, wanted))

    private val held = true to 0
    private val missed = true to 1
    private val refused = false to 0

    /** The words he took before they were changed are a paper of his, beside the message as the chat shows it. */
    @Test
    fun whoKeptItBeforeTheChangeSolvesTheCaseWithTheOldWords() =
        phone().use { phone ->
            phone.until { view.revealed == message }
            phone.keep(message)
            phone.untilAsked()
            val old = paper("Bring the lamp")
            assertEquals(listOf<Target>(old), phone.board)
            val shown = listOf("The gate is open", "Bring the rope", "Nobody saw us", "Bring the lamp")
            assertEquals(shown, phone.offered())
            assertEquals(missed, phone.lay(paper("Bring the rope")), "from the chat, but it does not hold")
            phone.openAgain()
            assertEquals(listOf<Target>(paper("Bring the rope")), phone.table)
            assertEquals(missed, phone.lay(old, paper("The gate is open")))
            assertEquals(missed, phone.lay(old, paper("The gate is open")), "he hears the same again")
            assertEquals(2, phone.tables(), "and it costs him nothing")
            phone.openAgain()
            assertEquals(listOf<Target>(old, paper("The gate is open")), phone.table)
            assertEquals(listOf<Target>(old), phone.board)
            assertEquals(held, phone.lay(old))
            phone.until { status == SessionStatus.EPISODE_ENDED }
            assertEquals("Bring the lamp", phone.told())
        }

    /** What he did not keep is gone with its words, whether he kept the message later or not at all. */
    @Test
    fun whoKeptItAfterTheChangeOrNotAtAllHasOnlyTheNewWords() {
        for (kept in listOf(listOf<Target>(paper("Bring the rope")), emptyList())) {
            phone().use { phone ->
                phone.until { view.revealed == message.inc() }
                if (kept.isNotEmpty()) phone.keep(message)
                phone.untilAsked()
                assertEquals(kept, phone.board)
                assertEquals(listOf("The gate is open", "Bring the rope", "Nobody saw us"), phone.offered())
                assertEquals(refused, phone.lay(paper("Bring the lamp")))
                assertEquals(0, phone.tables(), "nothing has happened")
                assertEquals(missed, phone.lay(paper("Bring the rope")))
                phone.openAgain()
                assertEquals(kept, phone.board)
                assertEquals(listOf<Target>(paper("Bring the rope")), phone.table)
                assertEquals(refused, phone.lay(paper("Bring the lamp")))
                assertEquals(1, phone.tables())
                assertTrue(phone.frame.interaction != null, "the case waits")
            }
        }
    }

    /** Ann takes back a "yes" that somebody else has said as well. The paper that he lays is the one that still stands. */
    @Test
    fun aRefusedPaperIsNotTheChangedMessageThatOnceSaidTheSame() {
        val same = lines.take(4) + Op.Say(cal.id, Body.Text("Bring the lamp"), dusk + 3)
        phone(same, "The gate is open").use { phone ->
            phone.untilAsked()
            val still = paper("Bring the lamp", row = 4)
            assertEquals(missed, phone.lay(still))
            assertEquals(listOf<Target>(still), phone.table)
        }
    }

    /** The words he kept were said in that chat, and nobody said them in another one. */
    @Test
    fun whatHeKeptOfOneChatIsNoPaperOfAnother() {
        val there = OpContext.InThread(yard)
        val other = listOf(Op.Enter(there), Op.Say(cal.id, Body.Text("Nothing here"), dusk + 4), Op.Enter(open))
        phone(lines + other).use { phone ->
            phone.until { view.revealed == message }
            phone.keep(message)
            phone.until { view.revealed == lines.size.dec() }
            phone.look(there)
            phone.until { view.revealed == lines.size }
            phone.look()
            phone.untilAsked()
            assertEquals(listOf("Last winter", "Last spring", "Nothing here"), phone.offered(yard))
            assertEquals(refused, phone.lay(paper("Bring the lamp", thread = yard)))
            assertEquals(held, phone.lay(paper("Bring the lamp")))
        }
    }
}
