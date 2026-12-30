package studio.engine.paper

import studio.engine.sitting.Room
import studio.engine.sitting.SittingBook
import studio.engine.sitting.at
import studio.engine.sitting.chair
import studio.engine.sitting.closed
import studio.engine.sitting.desk
import studio.engine.sitting.enter
import studio.engine.sitting.line
import studio.engine.sitting.nell
import studio.engine.sitting.register
import studio.engine.sitting.says
import studio.engine.sitting.sitting
import studio.engine.vm.Input
import studio.kernel.PinId
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class EveningPapersTest {
    private val pin = PinId("P01")
    private val ops =
        listOf(
            enter(desk),
            says(nell, "I will be there.", "09:00"),
            Op.Grant(pin),
            Op.Sys(SysEvent("event", mapOf("text" to "All rise")), at("10:00")),
            says(nell, "I closed at six.", "10:01"),
            Op.Ask(SHOWS),
            Op.Ask(SHOWS_AGAIN),
            says(chair, "Go on.", "10:05"),
            says(nell, "On the steps.", "10:20"),
            Op.Ask(SIGNS),
            says(chair, "Thank you.", "10:30"),
            Op.Sys(SysEvent("event", mapOf("text" to "Rise again")), at("11:00")),
            says(chair, "Next.", "11:00"),
            Op.Lock("End", true),
        )
    private val cut = Target.Against(closed, Target.Pin(pin))
    private val shown = Target.Against(closed, Target.Line(register, SECOND_LINE))
    private val exhibit = tool("exhibit", OptionDef("Shown", targets = listOf(cut, shown)))
    private val signed = tool("statement", OptionDef("Signed", targets = listOf(ClauseTarget(listOf("tuesday")))))
    private val hearing =
        sitting(FROM, UNTIL, listOf(SHOWS, SHOWS_AGAIN).map { move(ops.indexOf(Op.Ask(it))) })
            .copy(degrees = listOf(Sitting.Degree("heard", "Heard.")))
    private val room =
        Room(
            ops,
            listOf(exhibit, exhibit, signed),
            pins = mapOf(pin.value to "message(desk, 09:00, \"I will\")"),
            sittings = mapOf("first" to hearing, "second" to sitting(AGAIN, ops.lastIndex)),
            statements = mapOf("form" to Desk.form.copy(at = line(ops.indexOf(Op.Ask(SIGNS))))),
        )
    private val book = SittingBook(room.pack)

    private fun tool(
        kind: String,
        option: OptionDef,
    ) = InteractionDef(Presentation.TOOL, kind, Resolution.COMMIT, "Which?", null, listOf(option))

    private fun move(pc: Int) = Sitting.Move(line(pc), Sitting.MoveKind.EXHIBIT)

    private fun papers(revealed: Int = room.world.seq) = room.frame(revealed).papers(book, room.title.files)

    private fun WrittenPaper.words() = lines.map { listOf(it.mark, it.by, it.called, it.at, it.struck, it.text) }

    private fun play() {
        room.play(Input.Submit(SHOWS, shown))
        room.play(Input.Submit(SHOWS_AGAIN, cut))
        room.play(Input.Submit(SIGNS, ClauseTarget(listOf("tuesday"))))
    }

    @Test
    fun whateverHasBegunIsAmongHisPapersTheNewestFirst() {
        play()
        val seen = (NOTHING..room.world.seq).map { revealed -> papers(revealed).map { it.id.value } }.distinct()
        val growing =
            listOf("record.first", "form", "record.second").runningFold(emptyList<String>()) { all, id ->
                listOf(id) +
                    all
            }
        assertEquals(growing, seen)
    }

    /** The outcome was the last thing he saw of it. What he does later adds nothing and takes nothing away. */
    @Test
    fun aFinishedRecordStaysTheOneHeSaw() {
        play()
        val live = (NOTHING..room.world.seq).mapNotNull { book.open(room.frame(it), room.title.files)?.view }
        val last = live.last { it.id == "first" }.record
        assertEquals("Heard.", last.lines.last().text)
        assertEquals(listOf("D-1", "D-2"), last.lines.mapNotNull { it.mark })
        assertTrue(last.lines.any { it.text == "Pin P01 · put to “I closed at six.”" })
        assertTrue(last.lines.any { it.text == "Register, “Closed at eight” · put to “I closed at six.”" })
        assertEquals(last.words(), papers().single { it.id == last.id }.words())
        val end = room.end().papers(room.title)
        assertEquals(papers().map { it.id to it.words() }, end.map { it.id to it.words() })
        assertEquals(papers().map { it.signed?.at }, end.map { it.signed?.at })
    }

    /** An old save knows which option he took and not which of its papers. The first one stands there. */
    @Test
    fun anOldSaveStillGivesARecord() {
        room.play(Input.Choose(SHOWS, NOTHING))
        room.play(Input.Choose(SHOWS_AGAIN, NOTHING))
        room.play(Input.Choose(SIGNS, NOTHING))
        val record =
            room
                .end()
                .papers(room.title)
                .single { it.id.value == "record.first" }
        val put = "Pin P01 · put to “I closed at six.”"
        assertEquals(
            listOf("D-1" to put, "D-1" to put),
            record.lines.filter { it.mark != null }.map {
                it.mark to
                    it.text
            },
        )
    }

    private companion object {
        const val NOTHING = 0
        const val SHOWS = 0
        const val SHOWS_AGAIN = 1
        const val SIGNS = 2
        const val SECOND_LINE = 2
        const val FROM = 3
        const val UNTIL = 8
        const val AGAIN = 11
    }
}
