@file:Suppress("MagicNumber") // Pixels of the smallest phone, and lines counted by hand.

package studio.surfaces

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.surfaces.hearing.Chain
import studio.surfaces.hearing.ChainLink
import studio.surfaces.hearing.HearingActs
import studio.surfaces.hearing.HearingPlugin
import studio.surfaces.hearing.HearingState
import studio.surfaces.hearing.RecordSheet
import studio.surfaces.hearing.hearing
import studio.ui.kit.Studio
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What he can say is reached at every size of letters, and it takes no place from his papers and the record. All by a real finger. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HearingAnswersTest {
    /** Two long answers that do not go on, and under them the only one that does. */
    @Test
    fun theOnlyAnswerThatGoesOnIsReached() {
        for (letters in listOf(1f, 1.5f, 2f)) {
            asked(SHUTTER, letters) {
                val question = hearing.state.interaction?.index
                touch(SHUTTER.last())
                assertTrue(hearing.state.interaction?.index != question, "Letters $letters: he still sits before it")
            }
        }
    }

    @Test
    fun theLastOfSixIsReached() {
        for (letters in listOf(1f, 1.5f, 2f)) asked(SIX, letters) { touch(SIX.last()) }
    }

    /** Three misses on a question for two proofs: the answers in words come on top of everything that lies there already. */
    @Test
    fun hisPapersAndTheRecordKeepTheirRoom() {
        for (letters in listOf(1f, 1.5f, 2f)) {
            afterThreeMisses(letters) {
                val folder = assertNotNull(screen.nodes().singleOrNull { it.label == words("hearing.table.all") })
                assertTrue(
                    folder.sight().height >= 48f && folder.sight().width >= 48f,
                    "Letters $letters: ${folder.sight()}",
                )
                val record = screen.nodes().filter { it.description.startsWith("Line ") }.map { it.sight() }
                assertTrue(record.any { it.height >= 20f }, "Letters $letters: $record")
                val word = assertNotNull(screen.nodes().singleOrNull { it.label == WORD })
                assertEquals(word.size.height.toFloat(), word.sight().height, "Letters $letters: the word of the bench")
                val _ = seek(SIX[3])
            }
        }
    }

    /** What lies under the edge is announced by the arrow of the house, and at the end nothing is announced. */
    @Test
    fun itShowsThatMoreFollows() =
        asked(SIX, 1.5f) {
            assertTrue(points(), "Nothing says that it goes on")
            val _ = seek(SIX.last())
            repeat(3) { pull() }
            assertTrue(!points(), "It ends here")
        }

    private class Room(
        val screen: SpokenScreen,
        val hearing: HearingSession,
        val accent: Color,
        val answers: List<String>,
    ) {
        /** The page in which the answers lie, as far as it can be seen. */
        fun page(): Rect =
            screen
                .nodes()
                .single { node ->
                    val inside = node.sight()
                    node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) != null &&
                        screen.nodes().any { it.label in answers && inside.contains(it.sight().center) }
                }.sight()

        /** The finger lies on the answers and moves up. */
        fun pull() {
            val seen = screen.nodes().filter { it.label in answers && it.sight().height > 0f }.map { it.sight() }
            val from = seen.last().center
            screen.touch(List(8) { from - Offset(0f, it * 12f) })
            screen.advance(400)
        }

        fun seek(answer: String): Rect {
            repeat(12) {
                val found = screen.nodes().singleOrNull { it.clickable && it.label == answer }?.takeUnless { it.cut() }
                if (found != null) return found.sight()
                pull()
            }
            error(
                "'$answer' is never whole: ${screen.nodes().filter {
                    it.label in answers
                }.map { it.label to it.sight() }}",
            )
        }

        fun touch(answer: String) {
            val place = seek(answer)
            assertTrue(place.height >= 48f, "$answer: $place")
            screen.touch(place.center)
            screen.advance(100)
            hearing.settle()
            screen.advance(100)
        }

        fun points(): Boolean {
            val page = page()
            val picture = screen.picture()
            val foot = page.bottom.toInt()
            return (foot - 8 until foot).any { y ->
                (-8..8).any { x -> picture.getPixel(page.center.x.toInt() + x, y) == accent.toArgb() }
            }
        }
    }

    private fun asked(
        answers: List<String>,
        letters: Float,
        play: Room.() -> Unit,
    ) = HearingSession(testimony, listOf(HearingQuestion(question(answers)), HearingQuestion(plainQuestion()))).use {
        val plugin = HearingPlugin(it.session, it.cast, emptyList(), sessionCard(it.session, emptySet()))
        var accent = Color.Unspecified
        spokenScreen({
            accent = Studio.colors.accent
            hearingDesk { phone(letters) { plugin.Scene(covered = false) {} } }
        }) {
            val _ = nodes()
            Room(this, it, accent, answers).play()
        }
    }

    private fun afterThreeMisses(
        letters: Float,
        play: Room.() -> Unit,
    ) = HearingSession(testimony, listOf(HearingQuestion(question(SIX.take(4))))).use {
        val card = sessionCard(it.session, emptySet())
        val desk = Desk(it)
        val state =
            HearingState(lines.size).apply {
                table.has(papers)
                pen.stopped = true
                chain = Chain(2).apply { lay(ChainLink("Gate book, page forty", "21:12 · in, one van", "book", 1)) }
                word = WORD
            }
        val sheet = RecordSheet(TITLE, lines.toPersistentList(), asked = 3)
        spokenScreen({
            hearingDesk {
                phone(letters) {
                    hearing(sheet, hearingRoom, state, HearingActs({ _, _, _ -> }, {})) {
                        card.Surface(SurfaceRequest(card.kind, checkNotNull(it.state.interaction)), desk.host)
                    }
                }
            }
        }) {
            val _ = nodes()
            Room(this, it, Color.Unspecified, SIX).play()
        }
    }

    private companion object {
        const val WORD = "The bench does not see yet how these two carry it."
        val SHUTTER =
            listOf("Who else has a key to the shutter?", "How long have you kept that counter?", "Say nothing")
        val SIX = listOf("The gate book", "The ticket", "The key list", "The photo", "The receipt", "The last of them")

        fun question(answers: List<String>): InteractionDef {
            val options =
                answers.mapIndexed { at, words ->
                    val right = at == answers.lastIndex
                    OptionDef(words, result = if (right) ChoiceResult.RIGHT else ChoiceResult.WRONG)
                }
            return InteractionDef(Presentation.CARD, null, Resolution.RETRY, "What do you ask her?", null, options)
        }

        /** The smallest phone, without the bars of the system. */
        const val WIDE = 360
        const val TALL = 568

        @Composable
        fun phone(
            letters: Float,
            content: @Composable () -> Unit,
        ) = CompositionLocalProvider(LocalDensity provides Density(1f, letters)) {
            Box(Modifier.size(WIDE.dp, TALL.dp)) { content() }
        }

        /** What of it can be seen there. */
        fun SemanticsNode.sight(): Rect = boundsInRoot.intersect(Rect(0f, 0f, WIDE.toFloat(), TALL.toFloat()))

        fun SemanticsNode.cut() = size.height < 48 || sight().height < size.height
    }
}
