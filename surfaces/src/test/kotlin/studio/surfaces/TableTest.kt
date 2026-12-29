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
            pick(LAY)
            assertEquals(listOf<Target>(Target.Against(atHome, vanLine)), laid)
        }

    @Test
    fun withoutAMarkItIsTheWholePaper() =
        sit(paperQuestion(vanLine, whole), paperQuestion(whole)) {
            pull(GATE_BOOK)
            pick(VAN)
            pick(VAN)
            pick(LAY)
            assertEquals(listOf<Target>(Target.Against(atHome, whole)), laid)
        }

    @Test
    fun afterAMissThePaperIsBackOnTheTableWithItsMark() =
        sit(paperQuestion(Target.File(ticket))) {
            pull(GATE_BOOK)
            pick(VAN)
            pick(LAY)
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
            pick(LAY)
            assertEquals(emptyList(), laid)
            nodes().single { it.description.startsWith("Line $WITNESS.") }.activate()
            pull(GATE_BOOK)
            assertNotNull(nodes().firstOrNull { "Against line $WITNESS" in it.label })
            pick(LAY)
            assertEquals(ONCE, laid.size)
        }

    @Test
    fun theBenchSaysWhoseTurnItIsAndHeKeepsHisPaper() =
        HearingSession(talk).use { hearing ->
            val state = HearingState(talk.size).apply { table.has(papers) }
            val (sheet, plan) = hearing.view.run { sheet(hearing.cast) to plan(hearing.cast) }
            spokenScreen({ hearingDesk { hearing(sheet, plan, state, HearingActs({ _, _ -> }, {})) } }) {
                state.table.pull(papers.first().id)
                state.answered(Tender.Late, HearingWords.ENGLISH.lexicon, hearing.cast)
                assertEquals(papers.first(), state.table.reading)
                state.answered(Tender.OutOfTurn(theo), HearingWords.ENGLISH.lexicon, hearing.cast)
                assertNull(state.table.reading)
                assertNotNull(nodes().firstOrNull { it.label == "It is Theo's turn." })
            }
        }

    @Test
    fun whatHeFetchesComesToTheTableAndIsPulledUp() =
        sit(paperQuestion(vanLine), paperQuestion(whole)) {
            pick(words("hearing.table.all"))
            nodes()
            assertEquals(true, attach?.invoke(vanLine))
            pick(LAY)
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
                ).use { Triple(it.view.move, it.view.sheet(it.cast), it.view.plan(it.cast)) }
            }
        val (window, none) = views
        assertNotNull(window.first)
        assertNull(none.first)
        assertEquals(window.second, none.second)
        assertEquals(window.third, none.third)
        for ((_, sheet, plan) in views) {
            everyWay("table-window") {
                val state = remember { HearingState(sheet.rows.size).apply { table.has(papers) } }
                hearing(sheet, plan, state, HearingActs({ _, _ -> }, {}))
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

    private object NoSitting : SurfacePlugin {
        override val kind = "none"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = error(NO_SITTING)
    }

    private companion object {
        val talk =
            listOf(
                spoken("Theo: \"Where were you that evening?\"", "10:02"),
                spoken("Nell: \"$AT_HOME\"", "10:03"),
                spoken("Kit: \"Thank you.\"", "10:04"),
            )
        const val WITNESS = 2
        const val CHAIR = 3
        const val ONCE = 1
        const val NO_SITTING = "The sitting is open"
        const val VAN = "21:12, in, one van"
        val LAY = words("hearing.paper.lay")

        fun words(key: String): String = HearingWords.ENGLISH.lexicon.text(key)
    }
}
