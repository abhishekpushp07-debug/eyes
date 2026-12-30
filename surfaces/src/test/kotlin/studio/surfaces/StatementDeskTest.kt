@file:Suppress("MagicNumber") // Numbers of lines, counted by hand.

package studio.surfaces

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.paper.Composition
import studio.engine.paper.StatementReader
import studio.surfaces.statement.PageLine
import studio.surfaces.statement.Pen
import studio.surfaces.statement.PlaceChoice
import studio.surfaces.statement.StatementActs
import studio.surfaces.statement.StatementSheet
import studio.surfaces.statement.statementDesk
import studio.ui.kit.components.LocalTextLayoutAudit
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The page and the slip on the narrow phone, with the letters of somebody who needs large ones. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class StatementDeskTest {
    /** Whoever cannot see the line he writes on writes blind. */
    @Test
    fun theOpenLineIsNeverBehindTheSlip() =
        desk(struckPage, choice(3, SHORT)) {
            assertInSight(4)
            page = struckPage.write(3, PageLine(SHORT)).copy(open = 4)
            choice = choice(4, SHORT, LONG, LONGER)
            assertInSight(5)
            page = page.copy(open = 0)
            assertInSight(1)
        }

    /** The slip never shrinks, so the page does not jump from line to line, and it leaves him half of the phone. */
    @Test
    fun thePageStandsStillFromLineToLine() =
        desk(struckPage, choice(3, SHORT, LONG), letters = 1f) {
            val edge = slip().boundsInRoot.top
            choice = choice(4, SHORT)
            assertEquals(edge, slip().boundsInRoot.top)
            choice = choice(4, SHORT, LONG, LONGER, LONG, LONGER, LONG, LONGER)
            assertEquals(ShotConfig.PhoneSmall.heightDp / 2f, slip().boundsInRoot.top)
        }

    @Test
    fun everySentenceCanBeReadInFullBeforeItIsChosen() {
        for (words in HearingWords.entries) {
            val choice = if (words == HearingWords.ENGLISH) choice(3, LONG, LONGER, SHORT) else words.choice()
            desk(words.page(), choice, words) {
                val offers = choice.sentences.map { it.words } + words.lexicon.text("statement.none")
                assertEquals(offers, slipRows().map { it.label })
                for (offer in offers) {
                    val row = row(offer)
                    val slip = slip().boundsInRoot
                    assertTrue(row.size.height <= slip.height, "'$offer' is higher than the slip")
                    scroll(row.positionInRoot.y - slip.top)
                    assertEquals(row.size.height.toFloat(), row(offer).boundsInRoot.height, "'$offer'")
                }
                assertTrue(laid.none { it.hasVisualOverflow })
            }
        }
    }

    /** However far he had gone down for the last line, the slip of the next one begins with its first sentence. */
    @Test
    fun theNextLineBeginsWithItsFirstSentence() =
        desk(struckPage, choice(3, LONG, LONGER, SHORT)) {
            scroll(FAR)
            page = struckPage.write(3, PageLine(SHORT)).copy(open = 4)
            choice = choice(4, LONGER, LONG, SHORT)
            screen.advance(SETTLE)
            assertTrue(row(LONGER).positionInRoot.y >= slip().boundsInRoot.top, "he sees the end of the slip first")
        }

    /** A picture proves no word: this is the paper as text, in all three languages. */
    @Test
    fun everyWordOfThePaperStandsOnIt() {
        for (words in HearingWords.entries) {
            val page = words.page()
            desk(page, null, words) {
                val written = page.places.flatten().map { it.words }
                assertEquals(
                    listOf(page.title) + page.head + written + page.foot,
                    laid.map { it.layoutInput.text.text }.distinct(),
                )
                assertTrue(laid.none { it.hasVisualOverflow })
            }
        }
    }

    /** What the phone's own reader finds: the paper line by line, then the slip. Nothing twice, nothing hidden. */
    @Test
    fun allOfItIsReadAloud() =
        desk(struckPage, choice(3, SHORT, LONG), letters = 1f) {
            val page =
                listOf(
                    "Statement",
                    "Lock and key office, desk two",
                    "Taken down in the words of whoever signs it.",
                    "Line 1. It was Monday evening.",
                    "Line 2. I opened the box. Struck out: I never opened it.",
                    "Line 3. The key was in it, and beside the key lay the list with all our names.",
                    "Line 4. Empty.",
                    "Line 5. Empty.",
                    "Read through, true, and signed by my own hand.",
                )
            assertEquals((page + SHORT + LONG + "Leave this line out").sorted(), screen.readAloud().sorted())
            assertEquals("For line 4", slip().config[SemanticsProperties.PaneTitle])
            assertEquals(
                listOf("Write this", "Write this", null),
                slipRows().map { it.config[SemanticsActions.OnClick].label },
            )
            assertEquals(
                "Write on this line",
                screen
                    .nodes()
                    .first {
                        it.description == "Line 5. Empty."
                    }.config[SemanticsActions.OnClick]
                    .label,
            )
            assertNotNull(
                screen
                    .nodes()
                    .single { it.label == "Statement" }
                    .config
                    .getOrNull(SemanticsProperties.Heading),
            )
        }

    /** The phone stores every page he writes. One that says the same is none. */
    @Test
    fun whatChangesNothingIsNotStoredAgain() =
        StatementSession().use { office ->
            val kept = mutableListOf<Composition>()
            val pen = Pen(office, checkNotNull(StatementReader(office.session).open(office.state)), keep = kept::add)
            pen.none()
            pen.write(OPENED)
            pen.open(1)
            pen.write(OPENED)
            assertEquals(1, kept.size)
        }

    private class Desk(
        page: StatementSheet,
        choice: PlaceChoice?,
    ) {
        lateinit var screen: SpokenScreen
        var page by mutableStateOf(page)
        var choice by mutableStateOf(choice)
        val laid = mutableListOf<TextLayoutResult>()

        fun slip() = screen.nodes().single { it.config.getOrNull(SemanticsProperties.PaneTitle) != null }

        fun slipRows() = screen.nodes().filter { it.clickable && it.label.isNotEmpty() }

        fun row(words: String) = slipRows().single { it.label == words }

        fun scroll(by: Float) {
            val slip = screen.nodes().last { it.config.getOrNull(SemanticsActions.ScrollBy) != null }
            assertEquals(true, slip.config[SemanticsActions.ScrollBy].action?.invoke(0f, by))
            screen.advance(SETTLE)
        }

        fun assertInSight(line: Int) {
            screen.advance(SETTLE)
            val place = screen.nodes().single { it.description.startsWith("Line $line.") }
            assertEquals(place.size.height.toFloat(), place.boundsInRoot.height, "Line $line is cut")
            assertTrue(place.boundsInRoot.bottom <= slip().boundsInRoot.top, "Line $line is behind the slip")
        }
    }

    private fun desk(
        page: StatementSheet,
        choice: PlaceChoice?,
        words: HearingWords = HearingWords.ENGLISH,
        letters: Float = ShotConfig.ACCESSIBLE_FONT,
        play: Desk.() -> Unit,
    ) {
        val desk = Desk(page, choice)
        spokenScreen({
            hearingDesk(words) {
                CompositionLocalProvider(LocalTextLayoutAudit provides { desk.laid += it }) {
                    smallPhone(letters) { statementDesk(desk.page, desk.choice, ready = true, StatementActs()) }
                }
            }
        }) {
            desk.screen = this
            val _ = nodes()
            desk.play()
        }
    }

    private companion object {
        const val SETTLE = 1_000L
        const val FAR = 5_000f
        const val OPENED = 2
        const val SHORT = "I put it back before eight."
        const val LONG = "I never put it back, and I told nobody, because nobody asked me."
        const val LONGER =
            "I gave it to the man at the gate, who said that he would put it back before anybody missed it."
    }
}
