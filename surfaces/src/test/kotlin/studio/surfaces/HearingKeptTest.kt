package studio.surfaces

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.argumentMessage
import studio.script.model.ir.Body
import studio.script.model.ir.Nothing
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What he has done at his table lies in the save of the title: the room may be built anew at any moment (decision 133). */
@Suppress("MagicNumber") // Sizes of the letters and moments of one evening.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HearingKeptTest {
    /** Three voices: two hang, each with its line, and a message lies on the table for the third. */
    @Test
    fun theRowTheMarksAndWhatHeFetchedLieThereInANewRoom() =
        inTheRoom(chain, talk = chat + testimony) {
            lay(GATE_BOOK, VAN)
            lay(TICKET, WEIGHT)
            fetch()
            press(words("hearing.paper.back"))
            val before = table()
            assertEquals(
                listOf("Proof 1 of 3: Gate book. $VAN", "Proof 2 of 3: Weighbridge ticket. $WEIGHT", EMPTY),
                row(),
            )
            assertTrue(before.any { it.startsWith("Nell ") }, "$before")
            anotherRoom()
            assertEquals(before, table())
        }

    /** The hole he made stays where it is, and the next paper goes into it. */
    @Test
    fun anEmptyPlaceInTheMiddleIsStillThatPlace() =
        inTheRoom(chain, talk = chat + testimony) {
            lay(GATE_BOOK, VAN)
            lay(TICKET, WEIGHT)
            screen.nodes().single { it.description.startsWith("Proof 1 ") }.activate()
            answer()
            anotherRoom()
            assertEquals(
                listOf("Proof 1 of 3: still empty.", "Proof 2 of 3: Weighbridge ticket. $WEIGHT", EMPTY),
                row(),
            )
            lay(GATE_BOOK, VAN)
            assertEquals(
                listOf("Proof 1 of 3: Gate book. $VAN", "Proof 2 of 3: Weighbridge ticket. $WEIGHT", EMPTY),
                row(),
            )
        }

    /** What comes back is what goes before the bench, not only a picture of it. */
    @Test
    fun theWholeRowIsLaidDownFromTheNewRoom() =
        inTheRoom(chain, HearingQuestion(plainQuestion()), talk = chat + testimony) {
            lay(GATE_BOOK, VAN)
            lay(TICKET, WEIGHT)
            anotherRoom()
            fetch()
            press(LAY)
            answer()
            assertEquals(1, asked, "The bench has all three: ${row()}")
        }

    /** One paper is enough here, so there is no row. His mark and his message are work all the same. */
    @Test
    fun aMarkIsKeptWhereThereIsNoRow() =
        inTheRoom(paperQuestion(vanLine), talk = chat + testimony) {
            press(GATE_BOOK)
            press(VAN)
            press(words("hearing.paper.back"))
            fetch()
            press(words("hearing.paper.back"))
            answer()
            val before = table()
            assertTrue(before.any { MARKED in it }, "$before")
            anotherRoom()
            assertEquals(before, table())
        }

    /** He picks it in his chats, where the room is not drawn, and the phone ends the app before he is back. */
    @Test
    fun whatHePicksIsKeptBeforeTheRoomIsDrawnAgain() =
        inTheRoom(chain, talk = chat + testimony) {
            press(words("hearing.table.all"))
            val message =
                (FIRST..LAST_ROW).firstNotNullOf {
                    hearing.session.argumentMessage(
                        hearing.state,
                        ownChat,
                        it,
                    )
                }
            assertEquals(true, attach?.invoke(message))
            hearing.settle()
            assertEquals(
                1,
                hearing.state.viewState.player.laid
                    .count { it is Target.Sequence },
            )
        }

    @Test
    fun whoeverHasTouchedNothingLeavesNothingInTheSave() =
        inTheRoom(chain) {
            answer()
            assertEquals(
                emptyList<Target>(),
                hearing.state.viewState.player.laid
                    .toList(),
            )
        }

    @Test
    fun whatIsAnsweredIsGoneFromTheSave() =
        inTheRoom(paperQuestion(vanLine), HearingQuestion(plainQuestion())) {
            lay(GATE_BOOK, VAN)
            assertEquals(1, asked)
            assertEquals(
                emptyList<Target>(),
                hearing.state.viewState.player.laid
                    .filter { it != Nothing },
            )
        }

    private fun RoomHands.anotherRoom() {
        plugin = plugin(coached = false)
        answer()
    }

    private fun RoomHands.lay(
        paper: String,
        line: String,
    ) {
        press(paper)
        // A line that is marked from the first time is not marked twice.
        if (screen.nodes().none {
                it.label == line && it.config.getOrNull(
                    SemanticsProperties.Selected,
                ) == true
            }
        ) {
            press(line)
        }
        press(LAY)
        answer()
    }

    private fun RoomHands.fetch() {
        press(words("hearing.table.all"))
        val _ = screen.nodes()
        val message = (FIRST..LAST_ROW).firstNotNullOf { hearing.session.argumentMessage(hearing.state, ownChat, it) }
        assertEquals(true, attach?.invoke(message))
        answer(ms = 0)
    }

    private fun RoomHands.row() = screen.nodes().map { it.description }.filter { it.startsWith("Proof ") }

    /** Everything that lies there, with its flag. */
    private fun RoomHands.table() =
        row() + screen.nodes().filter { it.clickable }.map { "${it.label} ${it.state.orEmpty()}" }

    private val SemanticsNode.state: String? get() = config.getOrNull(SemanticsProperties.StateDescription)

    private companion object {
        const val SAID = "I had the keys on Tuesday."
        const val VAN = "21:12, in, one van"
        const val WEIGHT = "One van, 21:12, gross 2,140 kg."
        const val EMPTY = "Proof 3 of 3: still empty."
        const val VOICES = 3
        const val FIRST = 0
        const val LAST_ROW = 9
        val MARKED = words("hearing.table.marked")
        val chat =
            listOf(Op.Enter(OpContext.InThread(ownChat)), Op.Say(nell, Body.Text(SAID)), Op.Enter(OpContext.InScene))
        val slip = Target.Line(ticket, 1)
        val chain = chainQuestion(setOf(vanLine, slip, Target.Message(ownChat, SAID)), voices = VOICES)
    }
}
