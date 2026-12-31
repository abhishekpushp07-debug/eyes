@file:Suppress("MagicNumber") // Papers, lines and pixels of the smallest phone.

package studio.surfaces

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.hearing.Chain
import studio.surfaces.hearing.ChainLink
import studio.surfaces.hearing.HearingState
import studio.surfaces.hearing.RecordInk
import studio.surfaces.hearing.TablePaper
import studio.ui.kit.tokens.ColorTokens
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What he has laid down, put back or not yet read: on the smallest phone he sees where it is, up to the largest letters. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HearingInSightTest {
    /** The line he looks for may be the last one. A paper that ends at the edge by chance would look as if it had no more. */
    @Test
    fun aPaperShowsThatItGoesOn() {
        val light = RecordInk(ColorTokens.Light).own.toArgb()
        for (letters in everyLetters) {
            val book =
                TablePaper("long", "Night register", lines = List(12) { "2$it:12 · in, one van" }.toPersistentList())
            val state = HearingState(lines.size).apply { table.has(listOf(book)) }
            state.table.pull("long")
            smallRoom(state, letters) {
                fun points(): Boolean {
                    val foot =
                        nodes()
                            .single { it.label == words("hearing.paper.back") }
                            .sight()
                            .top
                            .toInt() - 12
                    val picture = screen.picture()
                    return (foot - 8 until foot).any { y -> (172..188).any { x -> picture.getPixel(x, y) == light } }
                }
                assertTrue(points(), "Letters $letters: nothing says that it goes on")
                val _ = seek(book.lines.last(), upTo = 40, among = book.lines)
                repeat(3) { pull(book.lines) }
                assertTrue(!points(), "Letters $letters: it ends here")
            }
        }
    }

    /** Three misses, and the answers in words stand over the places. What he lays down has to be seen lying there. */
    @Test
    fun whatHeLaysIsInSight() {
        for (voices in listOf(2, 3)) {
            for (letters in everyLetters) {
                val row = Chain(voices)
                val state =
                    HearingState(lines.size).apply {
                        table.has(papers)
                        chain = row
                    }
                smallRoom(state, letters, answers = sixAnswers) {
                    assertTrue(
                        nodes().first { it.label == sixAnswers.first() }.sight().height >= 48f,
                        "The question comes first",
                    )
                    repeat(voices) { at ->
                        row.lay(ChainLink("Gate book, page forty", "21:12 · in, one van", "book$at", at))
                        settled()
                        val proof = nodes().single { it.description.startsWith("Proof ${at + 1} ") }
                        val seen = proof.sight()
                        assertTrue(
                            seen.height >= 40f && seen.width >= proof.size.width * 0.9f,
                            "Letters $letters, proof ${at + 1} of $voices: $seen",
                        )
                    }
                }
            }
        }
    }

    /** Forty papers: he finds the last one, and when he has put it back it lies under his thumb. */
    @Test
    fun fortyPapersAreOneHand() {
        for (letters in listOf(1f, 2f)) {
            val many = List(40) { TablePaper("p$it", "Paper number $it", "Nothing.") }
            val state = HearingState(lines.size).apply { table.has(many) }
            smallRoom(state, letters) {
                val last = many.last().title
                for (turn in 1..60) {
                    if ((nodes().firstOrNull { it.label == last }?.sight()?.width ?: 0f) > 60f) break
                    val row = nodes().first { "Paper number" in it.label && it.sight().width > 0f }.sight()
                    screen.touch(List(9) { Offset(260f - it * 24f, row.center.y) })
                    // A finger on a table that still slides only holds it.
                    screen.advance(2_000)
                }
                screen.touch(nodes().single { it.label == last }.sight().center)
                screen.advance(400)
                assertEquals("p39", state.table.open)
                state.table.putBack()
                settled()
                val back = assertNotNull(nodes().firstOrNull { it.label == last }, "Letters $letters: it is gone")
                assertTrue(back.sight().width > 60f, "Letters $letters: ${back.sight()}")
            }
        }
    }
}
