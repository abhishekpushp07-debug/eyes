@file:Suppress("MagicNumber") // Papers and lines counted by hand.

package studio.surfaces

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.ir.Target
import studio.surfaces.hearing.HearingState
import studio.surfaces.hearing.TablePaper
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A finger that taps twice means one thing. What comes under it in between has not been touched. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HearingThumbTest {
    /** Under the second paper lies "Lay it down" as soon as it is open. */
    @Test
    fun whoTapsAPaperTwiceHasOnlyPulledItUp() {
        for (letters in everyLetters) {
            for (paper in listOf(GATE_BOOK, TICKET)) {
                sit(chain, letters = letters) {
                    screen.tapTwice(sheet(paper))
                    assertNotNull(nodes().find(LAY), "Letters $letters: '$paper' is in his hand")
                    screen.advance(OVER)
                    assertEquals(
                        emptyList(),
                        laid.toList<Any>() + misses + proofs(),
                        "Letters $letters: '$paper' unread",
                    )
                }
            }
        }
    }

    /** And under "Lay it down" lies the way out of the room. */
    @Test
    fun whoLaysAProofDownWithTwoTapsStaysInTheRoom() {
        for (letters in everyLetters) {
            sit(chain, letters = letters) {
                for (side in listOf(-60f, 0f, 60f)) {
                    pull(TICKET)
                    screen.advance(OVER)
                    screen.tapTwice(middle(LAY) + Offset(side, 0f))
                    assertNull(attach, "Letters $letters, $side: he is on his phone")
                    assertEquals(listOf("Proof 1 of 2: Weighbridge ticket. "), proofs(), "Letters $letters, $side")
                    assertNull(nodes().find(LAY), "Letters $letters, $side: another paper is in his hand")
                    nodes().first { it.description.startsWith("Proof 1") }.activate()
                }
            }
        }
    }

    @Test
    fun whoPutsAPaperBackWithTwoTapsDoesNotHoldItAgain() {
        for (letters in everyLetters) {
            sit(chain, letters = letters) {
                pull(GATE_BOOK)
                screen.advance(OVER)
                screen.tapTwice(middle(words("hearing.paper.back")))
                assertNull(nodes().find(LAY), "Letters $letters: it is up again")
            }
        }
    }

    /** The phone was slow: both taps arrive before the next picture. One paper is one proof, and the bench weighs nothing. */
    @Test
    fun onePaperIsNeverBothProofs() =
        sit(chain) {
            pull(TICKET)
            val button = nodes().single { it.label == LAY }.config[SemanticsActions.OnClick].action
            repeat(2) { val _ = button?.invoke() }
            screen.advance(OVER)
            assertEquals(listOf("Proof 1 of 2: Weighbridge ticket. "), proofs())
            assertNull(nodes().firstOrNull { it.label.startsWith("Both of these") }, "The bench has not looked yet")
        }

    /** A finger that means it is heard at once, the moment after. */
    @Test
    fun theNextTapCountsAgain() =
        sit(chain, letters = 1f) {
            screen.touch(sheet(TICKET))
            screen.advance(PAUSE)
            screen.touch(middle(LAY))
            screen.advance(PAUSE)
            assertEquals(listOf("Proof 1 of 2: Weighbridge ticket. "), proofs())
            screen.touch(middle(words("hearing.table.all")))
            screen.advance(PAUSE)
            assertNotNull(attach, "He goes to his phone")
        }

    /** He pulls a paper up and draws it along in one go. Only a tap is taken for the second of two. */
    @Test
    fun aFingerThatPullsIsFollowedAtOnce() {
        for (later in listOf(PAUSE, 0L)) {
            val book =
                TablePaper("long", "Night register", lines = List(12) { "2$it:12, in, one van" }.toPersistentList())
            val state = HearingState(lines.size).apply { table.has(listOf(book)) }
            smallRoom(state, letters = 2f) {
                screen.touch(nodes().single { it.label == book.title }.sight().center)
                screen.advance(later)
                val line = nodes().first { it.label == book.lines[1] }
                val from = line.sight().center
                val before = line.positionInRoot.y
                screen.touch(List(STEPS) { from - Offset(0f, it * STEP) })
                val now = nodes().first { it.label == line.label }
                assertTrue(now.positionInRoot.y < before - STEP, "After $later ms it stands still under his finger")
            }
        }
    }

    private fun Desk.sheet(paper: String): Offset = middle(paper)

    private fun Desk.middle(label: String): Offset {
        val node = nodes().single { it.clickable && it.label == label }
        val whole = node.inSight()
        assertTrue(whole.width > 0f && whole.height > 0f, "$label: $whole")
        return whole.center
    }

    private fun SemanticsNode.inSight(): Rect = sight()

    private fun Desk.proofs() = nodes().map { it.description }.filter { it.startsWith("Proof ") && "empty" !in it }

    private companion object {
        const val OVER = 1_500L
        const val PAUSE = 400L
        const val STEPS = 8
        const val STEP = 8f
        val chain = chainQuestion(setOf(vanLine, Target.File(ticket)))
    }
}
