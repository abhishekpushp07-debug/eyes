@file:Suppress("MagicNumber") // Lines counted by hand, and pixels of the smallest phone.

package studio.surfaces

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.script.model.ir.Target
import studio.script.model.story.Clause
import studio.script.model.story.Statement
import studio.surfaces.hearing.RecordInk
import studio.surfaces.statement.StatementPlugin
import studio.ui.kit.components.LocalTextLayoutAudit
import studio.ui.kit.tokens.ColorTokens
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The statement on the smallest phone and up to the largest letters, written by a finger in the real session. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class StatementLargestTest {
    /** He has pulled the slip up to leave a line out. The sentences for the next line begin with the first. */
    @Test
    fun theNextLineIsReadFromItsFirstSentence() {
        for (letters in everyLetters) {
            writing(letters) {
                touch(seek(LEAVE))
                val first = nodes().single { it.label == "Of lamp 1: $SHORT" }
                assertTrue(
                    first.sight().top >= slip().sight().top,
                    "Letters $letters: it begins above the slip, $first",
                )
                assertTrue(first.sight().height >= 48f, "Letters $letters: ${first.sight()}")
            }
        }
    }

    /** With one sentence in sight he would think that there is no other. */
    @Test
    fun itShowsThatMoreSentencesFollow() {
        for (letters in everyLetters) {
            writing(letters) {
                val all = nodes().single { it.label == LEAVE }.let { it.sight().height >= it.size.height }
                assertEquals(letters == 1f, all, "Letters $letters: how much he sees")
                assertEquals(!all, points(), "Letters $letters: whether it says that it goes on")
                val _ = seek(LEAVE)
                repeat(6) { pull() }
                assertTrue(!points(), "Letters $letters: it ends here")
            }
        }
    }

    /** Every sentence of every line takes a touch, the line he writes on is in sight, and no word is maimed. */
    @Test
    fun aStatementOfFortyLinesIsWrittenByAFinger() {
        for (letters in listOf(1f, 2f)) {
            writing(letters, lines = 40) {
                for (line in 0 until 40) {
                    val open = nodes().single { it.chosen && it.description.isNotEmpty() }
                    assertTrue(
                        open.description.startsWith("Line ${line + 1}."),
                        "Letters $letters: ${open.description}",
                    )
                    assertTrue(
                        open.sight().height >= 48f && open.sight().bottom <= slip().sight().top,
                        "Letters $letters, line $line: ${open.sight()}, slip ${slip().sight()}",
                    )
                    val words = if (line % 2 == 0) "Of lamp $line: $SHORT" else "Of lamp $line: $LONG"
                    touch(seek(words))
                }
                assertEquals(40, office.written.size)
                assertEquals(emptyList(), laid.maimed())
                assertTrue(nodes().none { it.label == LEAVE }, "Nothing is left to write")
            }
        }
    }

    /** The phone is put down and taken up again, a call comes and is over: he is still at his page. */
    @Test
    fun aPauseAndTheLockLeaveThePageBeforeHim() =
        writing(2f) {
            touch(seek("Of lamp 0: $SHORT"))
            nodes().first { it.description.startsWith("Line 1.") }.activate()
            val before = nodes().map { it.description to it.label }
            office.session.intent(Intent.Pause)
            office.settle()
            assertEquals(before, nodes().map { it.description to it.label }, "while it lies there")
            office.session.intent(Intent.Resume)
            office.settle()
            assertEquals(before, nodes().map { it.description to it.label }, "and after")
            touch(seek("Of lamp 0: $LONG"))
            assertEquals(1, office.written.count { !it.startsWith("~") })
        }

    private class Writing(
        val office: StatementSession,
        val screen: SpokenScreen,
        val laid: List<TextLayoutResult>,
        private val light: Int,
    ) {
        fun nodes(): List<SemanticsNode> {
            screen.advance(300)
            return screen.nodes()
        }

        fun slip() = nodes().single { it.config.getOrNull(SemanticsProperties.PaneTitle) != null }

        /** A finger on the slip moves up and rests before it lifts, so nothing slides on. */
        fun pull() {
            val slip = slip().sight()
            screen.touch(List(24) { slip.center - Offset(0f, minOf(it, 8) * 8f) })
            screen.advance(500)
        }

        fun seek(words: String): SemanticsNode {
            repeat(30) {
                val slip = slip().sight()
                val found = nodes().singleOrNull { it.clickable && it.label == words }
                val seen = found?.sight()?.intersect(slip)
                if (seen != null && seen.height >= minOf(found.size.height.toFloat(), slip.height - 24f)) return found
                pull()
            }
            error("'$words' never comes: ${nodes().map { it.label to it.sight() }}")
        }

        fun touch(row: SemanticsNode) {
            screen.touch(row.sight().intersect(slip().sight()).center)
            screen.advance(100)
            office.settle()
            // The screen is laid out in every step while the page moves, as on a phone.
            repeat(10) { val _ = screen.nodes() }
        }

        /** The arrow of the house stands at the foot of the slip. */
        fun points(): Boolean {
            val foot = slip().sight()
            val picture = screen.picture()
            return (foot.bottom.toInt() - 8 until foot.bottom.toInt()).any { y ->
                (-8..8).any { x -> picture.getPixel(foot.center.x.toInt() + x, y) == light }
            }
        }
    }

    private fun writing(
        letters: Float,
        lines: Int = 4,
        play: Writing.() -> Unit,
    ) = StatementSession(form(lines)).use { office ->
        val laid = mutableListOf<TextLayoutResult>()
        val plugin = StatementPlugin(office.session, office.cast, NoSitting)
        val request = SurfaceRequest("statement", checkNotNull(office.state.interaction))
        spokenScreen({
            hearingDesk {
                CompositionLocalProvider(LocalTextLayoutAudit provides { laid += it }) {
                    smallestPhone(letters) { plugin.Surface(request, Nobody) }
                }
            }
        }) {
            val _ = nodes()
            Writing(office, this, laid, RecordInk(ColorTokens.Light).own.toArgb()).play()
        }
    }

    private object Nobody : SurfaceHost<Target> {
        override fun submit(target: Target) = error("Nothing is signed yet")

        override fun choose(optionIndex: Int) = error("No list was open")

        override fun dismiss() = error("Nobody left")
    }

    private companion object {
        val LEAVE = words("statement.none")
        const val SHORT = "it was lit."
        const val LONG = "it was out, and I told nobody, because nobody asked me and nobody ever goes down there."
        val SemanticsNode.chosen: Boolean get() = config.getOrNull(SemanticsProperties.Selected) == true

        /** So many lamps on the stairs, and for each of them what he could say of it. */
        fun form(lines: Int): Statement {
            val clauses =
                (0 until lines).flatMap { lamp ->
                    listOf(SHORT, LONG, "I do not know.").mapIndexed { at, words ->
                        Clause("lamp$lamp-$at", "Of lamp $lamp: $words", slot = "lamp$lamp")
                    }
                }
            return statementForm.copy(clauses = clauses, rules = emptyList())
        }
    }
}
