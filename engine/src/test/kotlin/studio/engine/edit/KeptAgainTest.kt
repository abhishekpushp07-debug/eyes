package studio.engine.edit

import kotlinx.serialization.json.JsonObject
import studio.engine.query.Cases
import studio.engine.session.Intent
import studio.engine.session.SessionNotice
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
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
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.CallScript
import studio.script.model.story.Edit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * What he kept, where its words alone do not say which paper it is: the same words twice, a call, a message that came down
 * and an update.
 */
@Suppress("MagicNumber")
internal class KeptAgainTest {
    private val call = ThreadId("line")
    private val title =
        studio.engine.edit.title.copy(
            cast =
                Cast(
                    cast.contacts,
                    cast.threads + ThreadDef(call, "Ann", ThreadKind.CALL, "Ann", AppId("calls"), listOf(ann.id)),
                ),
        )
    private val gate = said("The gate is open", 0)
    private val lamp = said("Bring the lamp", 1)
    private val wanted = "Bring the lamp"
    private val held = true to 0
    private val missed = true to 1
    private val refused = false to 0

    private fun said(
        words: String,
        minute: Long,
        from: Contact = ann,
    ) = Op.Say(from.id, Body.Text(words), dusk + minute)

    private fun down() = Op.Sys(SysEvent(Edit.DELETED), dusk + 2)

    private fun paper(
        words: String,
        row: Int,
        thread: ThreadId = well,
    ) = Target.Message(thread, words, row)

    /** An evening of these lines and the case at its end, which [wanted] solves. Operation and row are the same in one chat. */
    private fun pack(
        lines: List<Op>,
        thread: ThreadId = well,
        vararg edits: Edit,
    ): EpisodePack {
        val option =
            OptionDef("It", targets = listOf(Grounds(listOf(SetOf(setOf(Target.Message(thread, wanted)))))))
        val case = InteractionDef(Presentation.TOOL, Cases.KIND, Resolution.RETRY, "It was so.", null, listOf(option))
        val ops = listOf(Op.Enter(open)) + lines
        val script = episode(1, ops + Op.Ask(0) + Op.Enter(open) + said("Then I know enough", 9), *edits)
        val asked = "choice.${ops.size}" to JsonObject(emptyMap())
        return EpisodePack(script.header, script.ops, listOf(case), direction = script.direction + asked).withHashes()
    }

    private fun changed(vararg lines: Int) = lines.map { Edit(line(it), line(2)) }.toTypedArray()

    /** She changes it and changes it back. The paper he kept before both is still his, and it still solves the case. */
    @Test
    fun aMessageThatSaysItsFirstWordsAgainIsStillHisPaper() {
        val lines = listOf(gate, lamp, edited(ann, "Bring the rope", 2), edited(ann, wanted, 3))
        EveningPhone(pack(lines, well, *changed(3, 4))).use { phone ->
            phone.until { view.revealed == 2 }
            phone.keep(2)
            phone.untilAsked()
            assertEquals(listOf("The gate is open", wanted), phone.offered().distinct())
            assertEquals(1, phone.board.size)
            assertEquals(missed, phone.lay(phone.board.single(), paper("The gate is open", 1)))
            phone.openAgain()
            assertEquals(phone.board + paper("The gate is open", 1), phone.table)
            assertEquals(held, phone.lay(phone.board.single()))
        }
    }

    /** Of one marked word his paper is the whole message, in the words it had then. With the message itself it is one paper. */
    @Test
    fun aWordThatHeMarkedHoldsItsMessageAsItWas() {
        val lines = listOf(gate, lamp, edited(ann, "Bring the rope", 2))
        EveningPhone(pack(lines, well, *changed(3))).use { phone ->
            phone.until { view.revealed == 2 }
            val word = Input.SavePin(well, 2, Target.Message(well, "lamp"))
            for (pins in listOf(listOf(word), listOf(Input.SavePin(well, 2), Input.DropPin(well, 2, word.part)))) {
                pins.forEach { phone.act(Intent.Play(it)) }
                phone.untilAsked()
                assertEquals(listOf<Target>(paper(wanted, 2)), phone.board)
                assertEquals(listOf("The gate is open", "Bring the rope", wanted), phone.offered())
            }
            assertEquals(refused, phone.lay(paper("lamp", 2)))
            assertEquals(missed, phone.lay(paper(wanted, 2), paper("Bring the rope", 3)))
            phone.openAgain()
            assertEquals(listOf<Target>(paper(wanted, 2), paper("Bring the rope", 3)), phone.table)
            assertEquals(held, phone.lay(paper(wanted, 2)))
        }
    }

    /** Ann takes her words back, and Cal says the same ones. They are two papers, and each comes back as itself. */
    @Test
    fun ofTwoMessagesWithTheSameWordsHeLaysTheOneHeMeans() {
        val lines = listOf(gate, lamp, edited(ann, "Bring the rope", 2), said(wanted, 3, cal))
        EveningPhone(pack(lines, well, *changed(3))).use { phone ->
            phone.until { view.revealed == 2 }
            phone.keep(2)
            phone.untilAsked()
            val (hers, his) = listOf(2, 4).map { paper(wanted, it) }
            val door = paper("The gate is open", 1)
            assertEquals(listOf(door, paper("Bring the rope", 3), his, hers), phone.pieces())
            assertEquals(listOf<Target>(hers), phone.board)
            for ((tables, one) in listOf(hers, his).withIndex()) {
                assertEquals(missed, phone.lay(one, door))
                assertEquals(tables.inc(), phone.tables(), "the other one is another table")
                phone.openAgain()
                assertEquals(listOf<Target>(one, door), phone.table)
            }
            assertEquals(missed, phone.lay(hers, door))
            assertEquals(2, phone.tables(), "he has heard that already")
            phone.act(Intent.Play(Input.DropPin(well, 2)))
            assertEquals(refused, phone.lay(hers), "he gave it back, and what Cal says is not what she said")
            assertEquals(held, phone.lay(his))
        }
    }

    /** It came down after he had kept it. He lays it, is refused, closes the app, and it is still his. */
    @Test
    fun aMessageThatCameDownStaysOnTheTableOfHimWhoKeptIt() {
        for (kept in listOf(true, false)) {
            EveningPhone(pack(listOf(gate, lamp, down()), well, *changed(3))).use { phone ->
                phone.until { view.revealed == 2 }
                if (kept) phone.keep(2)
                phone.untilAsked()
                val gone = paper(wanted, 2)
                val door = paper("The gate is open", 1)
                assertEquals(listOf(door) + listOf(gone).filter { kept }, phone.pieces())
                assertEquals(if (kept) missed else refused, phone.lay(gone, door))
                phone.openAgain()
                assertEquals(listOf<Target>(gone, door).takeIf { kept }, phone.table)
                assertEquals(if (kept) held else refused, phone.lay(gone))
                if (kept) assertEquals(wanted, phone.told())
            }
        }
    }

    /** Nobody recorded the call. What he kept of it is his only paper from it, and no other word of it can be laid. */
    @Test
    fun ofACallHeLaysOnlyWhatHeKeptOfIt() {
        val there = OpContext.InThread(call)
        val over = Op.Sys(SysEvent(CallScript.ENDED, mapOf("who" to ann.name, "dur" to "0 min 52 sec")))
        val lines = listOf(gate, Op.Enter(there), said("I hid the map", 1), said(wanted, 2), over, Op.Enter(open))
        EveningPhone(pack(lines, call), title).use { phone ->
            phone.until { view.revealed == 1 }
            phone.look(there)
            phone.until { view.revealed >= 3 }
            phone.keep(3, call)
            phone.look()
            phone.untilAsked()
            val spoken = paper(wanted, 3, call)
            assertEquals(listOf(spoken), phone.pieces(call))
            assertEquals(listOf<Target>(spoken), phone.board)
            assertEquals(refused, phone.lay(paper("I hid the map", 2, call)))
            assertEquals(missed, phone.lay(spoken, paper("The gate is open", 1)))
            phone.openAgain()
            assertEquals(listOf<Target>(spoken, paper("The gate is open", 1)), phone.table)
            assertEquals(held, phone.lay(spoken))
            phone.until { status == SessionStatus.EPISODE_ENDED }
            assertEquals(wanted, phone.told())
        }
    }

    /** An update mends a word, or tells the phone at last which message a line changes. His papers are the same lines. */
    @Test
    fun anUpdateLeavesHimHisPapersInTheWordsOfNow() {
        val lines = listOf(gate, lamp, edited(cal, "Bring the rope", 2), said("Nobody saw us", 3))
        val mended = lines.map { if (it === gate) said("The gate was open", 0) else it }
        val before = pack(lines)
        EveningPhone(before).use { phone ->
            phone.until { view.revealed == 2 }
            phone.keep(2)
            phone.untilAsked()
            assertEquals(missed, phone.lay(paper(wanted, 2), paper("The gate is open", 1)))
            phone.openAgain(pack(mended, well, *changed(3)))
            val door = paper("The gate was open", 1)
            val now = listOf(door, paper("Bring the rope", 3), paper("Nobody saw us", 4))
            assertEquals(now + paper(wanted, 2), phone.pieces())
            assertEquals(listOf<Target>(paper(wanted, 2), door), phone.table)
            assertEquals(1, phone.tables())
            assertEquals(held, phone.lay(paper(wanted, 2)))
        }
    }

    /** One line more, and every row after it has another number. The evening begins again and no paper of then lies there. */
    @Test
    fun anUpdateWithOneLineMoreBeginsTheEveningAgainWithoutOldPapers() {
        EveningPhone(pack(listOf(gate, lamp))).use { phone ->
            phone.until { view.revealed == 2 }
            phone.keep(2)
            phone.untilAsked()
            assertEquals(missed, phone.lay(paper("The gate is open", 1)))
            phone.openAgain(pack(listOf(said("Are you there?", 0), gate, lamp)))
            assertEquals(SessionNotice.EPISODE_RESTARTED_BY_UPDATE, phone.frame.notice)
            assertEquals(emptyList(), phone.board)
            assertNull(phone.table)
            assertEquals(listOf(1, 2, 3), phone.pieces().map { it.row })
            assertEquals(held, phone.lay(paper(wanted, 3)))
        }
    }
}
