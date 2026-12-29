package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.SessionState
import studio.engine.sitting.Tender
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target
import studio.surfaces.hearing.HearingActs
import studio.surfaces.hearing.HearingPlugin
import studio.surfaces.hearing.HearingState
import studio.surfaces.hearing.answered
import studio.surfaces.hearing.hearing
import studio.surfaces.hearing.plan
import studio.surfaces.hearing.sheet
import studio.ui.phone.plugin.ArgumentOffers
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss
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
        HearingSession(talk).use { hearing ->
            val state = HearingState(talk.size).apply { table.has(papers) }
            val (sheet, plan) = hearing.view.run { sheet(hearing.cast) to plan() }
            spokenScreen({ hearingDesk { hearing(sheet, plan, state, HearingActs({ _, _, _ -> }, {})) } }) {
                state.table.pull(papers.first().id)
                state.answered(Tender.Late, HearingWords.ENGLISH.lexicon, hearing.view.called)
                assertEquals(papers.first(), state.table.reading)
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
                    talk,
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

    private class Desk(
        private val hearing: HearingSession,
    ) {
        lateinit var screen: SpokenScreen
        val laid = mutableListOf<Target>()
        val misses = mutableListOf<SessionState>()
        var attach: ((Target) -> Boolean)? = null

        fun nodes() = screen.nodes()

        fun pick(label: String) = screen.pick(label)

        /** Lays the paper down and waits until the room answers. */
        fun lay() {
            pick(LAY)
            screen.advance(QUIET)
        }

        fun pull(paper: String) = checkNotNull(nodes().find(paper)) { "No '$paper' on the table" }.activate()

        fun List<SemanticsNode>.find(label: String): SemanticsNode? = firstOrNull { it.clickable && it.label == label }

        val host =
            object : SurfaceHost<Target> {
                override fun submit(target: Target) {
                    laid.add(target)
                    hearing.play(target)
                }

                override fun choose(optionIndex: Int) = error("No list was open")

                override fun dismiss() = error("Nobody left")
            }
        val links =
            object : ArgumentOffers {
                override fun offer(target: Target) = null

                override fun find(
                    frame: SessionState,
                    attach: (Target) -> Boolean,
                ): AutoCloseable {
                    this@Desk.attach = attach
                    return AutoCloseable { this@Desk.attach = null }
                }
            }
    }

    private fun sit(
        vararg questions: HearingQuestion,
        play: Desk.() -> Unit,
    ) = HearingSession(talk, questions.toList()).use { hearing ->
        val desk = Desk(hearing)
        val plugin = HearingPlugin(hearing.session, hearing.cast, emptyList(), NoSitting)
        val request = SurfaceRequest(plugin.kind, checkNotNull(hearing.state.interaction))
        spokenScreen({ shown(plugin, request, desk) }) {
            desk.screen = this
            desk.play()
        }
    }

    @Composable
    private fun shown(
        plugin: HearingPlugin,
        request: SurfaceRequest,
        desk: Desk,
    ) = hearingDesk {
        CompositionLocalProvider(
            LocalArgumentLinks provides desk.links,
            LocalAnswerMiss provides { desk.misses.add(it) },
        ) {
            plugin.Surface(request, desk.host)
        }
    }

    private companion object {
        val talk =
            listOf(
                spoken("Theo: \"$ASKED\"", "10:02"),
                spoken("Nell: \"$AT_HOME\"", "10:03"),
                spoken("Kit: \"Thank you.\"", "10:04"),
            )
        const val ASKED = "Where were you that evening?"
        const val QUIET = 700L
        const val WITNESS = 2
        const val CHAIR = 3
        const val ONCE = 1
        const val VAN = "21:12, in, one van"
        val LAY = words("hearing.paper.lay")

        fun words(key: String): String = HearingWords.ENGLISH.lexicon.text(key)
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
