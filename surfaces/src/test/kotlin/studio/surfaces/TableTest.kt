package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.sitting.SittingReader.Tender
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target
import studio.surfaces.hearing.HearingActs
import studio.surfaces.hearing.HearingState
import studio.surfaces.hearing.answered
import studio.surfaces.hearing.hearing
import studio.surfaces.hearing.plan
import studio.surfaces.hearing.sheet
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The real session, the real plugin, and the hands of a player who uses a screen reader. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TableTest {
    private val whole = Target.File(gateBook)

    @Test
    fun theMarkedLineIsWhatIsLaidDown() =
        sit(paperQuestion(vanLine), paperQuestion(whole)) {
            pull(GATE_BOOK)
            assertTrue(nodes().none { it.description.startsWith("Line ") }, "Covered lines are read")
            pick(VAN)
            lay()
            assertEquals(listOf<Target>(Target.Against(atHome, vanLine)), laid)
        }

    @Test
    fun withoutAMarkItIsTheWholePaper() =
        sit(paperQuestion(vanLine, whole), paperQuestion(whole)) {
            pull(GATE_BOOK)
            pick(VAN)
            pick(VAN)
            lay()
            assertEquals(listOf<Target>(Target.Against(atHome, whole)), laid)
        }

    @Test
    fun afterAMissThePaperIsBackOnTheTableWithItsMark() =
        sit(paperQuestion(Target.File(ticket))) {
            pull(GATE_BOOK)
            pick(VAN)
            lay()
            assertEquals(emptyList(), laid)
            assertEquals(ONCE, misses.size)
            assertNull(nodes().find(LAY))
            val sheet = assertNotNull(nodes().find(GATE_BOOK))
            assertEquals(words("hearing.table.marked"), sheet.config.getOrNull(SemanticsProperties.StateDescription))
            pull(GATE_BOOK)
            assertEquals(true, nodes().find(VAN)?.config?.getOrNull(SemanticsProperties.Selected))
        }

    @Test
    fun aHeldLineIsWhatThePaperAnswers() =
        sit(paperQuestion(whole), paperQuestion(whole)) {
            val lines = nodes().filter { it.config.getOrNull(SemanticsProperties.Selected) != null }
            lines.single { it.description.startsWith("Line $CHAIR.") }.activate()
            pull(GATE_BOOK)
            lay()
            assertEquals(emptyList(), laid)
            nodes().single { it.description.startsWith("Line $WITNESS.") }.activate()
            pull(GATE_BOOK)
            lay()
            assertEquals(ONCE, laid.size)
        }

    @Test
    fun theStripShowsTheLineThatThePaperIsPutTo() {
        val asked = ClaimId("asked")
        val claims = mapOf(asked to ASKED, atHome to AT_HOME)
        for (held in listOf(null, ASKED, AT_HOME)) {
            sit(paperQuestion(whole, claims = claims), paperQuestion(whole)) {
                if (held != null) nodes().single { it.description.contains(held) && it.clickable }.activate()
                pull(GATE_BOOK)
                val strip = nodes().single { it.description.startsWith("Against line ") }.description
                lay()
                val claim = (laid.single() as Target.Against).claim
                assertTrue(strip.endsWith(claims.getValue(claim)), "$strip, but it was put to $claim")
                assertEquals(held ?: AT_HOME, claims.getValue(claim))
            }
        }
    }

    @Test
    fun theBenchSaysWhoseTurnItIsAndHeKeepsHisPaper() =
        HearingSession(testimony).use { hearing ->
            val state = HearingState(testimony.size).apply { table.has(papers) }
            val (sheet, plan) = hearing.view.run { sheet(hearing.cast) to plan() }
            spokenScreen({ hearingDesk { hearing(sheet, plan, state, HearingActs({ _, _, _ -> }, {})) } }) {
                state.table.pull(papers.first().id)
                for ((tender, words) in listOf(
                    Tender.Late to "Let that be said first.",
                    Tender.Gone to "That is not there any more.",
                )) {
                    state.table.pull(papers.first().id)
                    state.answered(tender, HearingWords.ENGLISH.lexicon, hearing.view.called)
                    assertNull(state.table.reading, "Under the paper he would not see the word")
                    assertNotNull(nodes().firstOrNull { it.label == words }, words)
                }
                state.table.pull(papers.first().id)
                state.answered(Tender.OutOfTurn(theo), HearingWords.ENGLISH.lexicon, hearing.view.called)
                assertNull(state.table.reading)
                assertNotNull(nodes().firstOrNull { it.label == "It is Theo's turn." })
                state.answered(Tender.OutOfTurn(theo), HearingWords.ENGLISH.lexicon, emptyMap())
                assertNotNull(nodes().firstOrNull { it.label == "It is somebody else's turn." })
            }
        }

    @Test
    fun whatHeFetchesComesToTheTableAndIsPulledUp() =
        sit(paperQuestion(vanLine), paperQuestion(whole)) {
            pick(words("hearing.table.all"))
            nodes()
            assertEquals(true, attach?.invoke(vanLine))
            lay()
            assertEquals(listOf<Target>(Target.Against(atHome, vanLine)), laid)
        }

    /** The honest part: whoever waits for a sign that a paper is wanted now gets none. Both pictures are held against one file. */
    @Test
    fun theTableLooksTheSameWithAndWithoutAnOpenWindow() {
        val open = paperQuestion(whole)
        val views =
            listOf(open, HearingQuestion(open.def, move = null, open.note)).map { question ->
                HearingSession(
                    testimony,
                    listOf(question),
                ).use { Triple(it.view.move, it.view.sheet(it.cast), it.view.plan()) }
            }
        val (window, none) = views
        assertNotNull(window.first)
        assertNull(none.first)
        assertEquals(window.second, none.second)
        assertEquals(window.third, none.third)
        for ((_, sheet, plan) in views) {
            everyWay("table-window") {
                val state = remember { HearingState(sheet.rows.size).apply { table.has(papers) } }
                hearing(sheet, plan, state, HearingActs({ _, _, _ -> }, {}))
            }
        }
    }

    private companion object {
        const val WITNESS = 2
        const val CHAIR = 3
        const val ONCE = 1
        const val VAN = "21:12, in, one van"
    }
}

/** Where no sitting is open somebody else draws the question. That never happens in here. */
internal object NoSitting : SurfacePlugin {
    override val kind = "none"

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) = error(NO_SITTING)
}

private const val NO_SITTING = "The sitting is open"
