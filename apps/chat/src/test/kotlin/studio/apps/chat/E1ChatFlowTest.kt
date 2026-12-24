package studio.apps.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.BottomKind
import studio.apps.chat.composer.ComposerActions
import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.ReplyOption
import studio.apps.chat.composer.composer
import studio.apps.chat.composer.replyChips
import studio.apps.chat.timeline.RowKind
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Drive the installed practice episode, then exercise the comparator with deliberately broken traces. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class E1ChatFlowTest {
    @Test
    fun coldOpenToTheFirstProofThroughInstalledControls() {
        val counts = installedExchange()
        assertEquals(10, counts.checkpoints)
        System.out.appendLine("Exchange actions=${counts.actions} virtualMs=${counts.elapsedMs}")
    }

    @Test
    fun fortySavedInputsThroughTheMountedPhone() {
        val counts = installedExchange(extended = true)
        assertEquals(10, counts.checkpoints)
        System.out.appendLine("Prefix actions=${counts.actions} virtualMs=${counts.elapsedMs}")
    }

    private fun samplePoint(): UiCheckpoint {
        val rows = List(3) { VisibleMessage(RowKind.BUBBLE, ContactId("sender")) }
        return UiCheckpoint(ThreadId("fixture"), rows, BottomKind.COMPOSER, StoryClock(10), emptyMap())
    }

    @Test
    fun semanticDriverInvokesOnlyAvailableControls() {
        val style = sampleComposer(false)
        val state = mutableStateOf<ComposerState>(ComposerState.Ready("Sample"))
        val pressed = mutableListOf<String>()
        val options = listOf(ReplyOption("First", "A"), ReplyOption("Second", "B", false))
        val actions = ComposerActions({ pressed.add("send") }, true)
        withConversation(content = {
            Column {
                composer(state, sampleWords, style, actions)
                replyChips(options.toPersistentList(), style, "Options", "Disabled") { pressed.add("choice $it") }
            }
        }) { view ->
            val driver = SemanticDriver(view)
            driver.tap(sampleWords.send)
            driver.tap(options.first().label)
            assertFailsWith<IllegalStateException> { driver.tap("Second, Disabled") }
            assertEquals(listOf("send", "choice 0"), pressed)
            assertEquals(2, driver.actions)
        }
    }

    @Test
    fun aNavigationActionCanUseItsSpokenClickLabel() {
        var taps = 0
        withConversation(content = {
            BasicText("⌂", Modifier.clickable(onClickLabel = "Navigate home") { taps++ })
        }) { view ->
            val driver = SemanticDriver(view)
            driver.tap("Navigate home")
            assertEquals(1, taps)
            assertEquals(1, driver.actions)
        }
    }

    @Test
    fun openingRequiresThreeRowsAndTheFullSetOfSemanticActions() {
        val point = samplePoint()
        val exchange = EpisodeProof(List(10) { point }, "earlier", 12, 97)
        val coverage = SemanticCoverage((1..12).toSet(), 0, 20, 1000)
        assertEquals(FlowCounts(20, 1000, 10), compareOpening(exchange, exchange, coverage))
        val incomplete = exchange.copy(checkpoints = List(10) { point.copy(tail = point.tail.drop(1)) })
        assertFailsWith<IllegalStateException> { compareOpening(incomplete, incomplete, coverage) }
        val missing = coverage.copy(committedByTap = coverage.committedByTap - 12)
        assertFailsWith<IllegalStateException> { compareOpening(exchange, exchange, missing) }
        assertFailsWith<IllegalStateException> { compareOpening(exchange, exchange, coverage.copy(directRoutes = 1)) }
    }

    @Test
    fun bothBoundariesAndEveryMountedInputAreRequired() {
        val point = samplePoint()
        val exchange = EpisodeProof(List(10) { point }, "earlier", 12, 97)
        val walk = ObservedWalk(exchange, InputPrefix(40, "later"))
        val coverage = SemanticCoverage((1..40).toSet(), 0, 46, 1000)
        assertEquals(FlowCounts(46, 1000, 10), compareWalk(walk, walk, coverage))
        val failures =
            listOf(
                walk.copy(exchange = exchange.copy(worldHash = "later")),
                walk.copy(exchange = exchange.copy(journalSize = 11)),
                walk.copy(exchange = exchange.copy(lastLine = 98)),
                walk.copy(prefix = InputPrefix(39, "later")),
                walk.copy(prefix = InputPrefix(40, "earlier")),
            )
        for (wrong in failures) assertFailsWith<IllegalStateException> { compareWalk(walk, wrong, coverage) }
        val missing = coverage.copy(committedByTap = coverage.committedByTap - 7 + 41)
        assertFailsWith<IllegalStateException> { compareWalk(walk, walk, missing) }
        assertFailsWith<IllegalStateException> { compareWalk(walk, walk, coverage.copy(directRoutes = 1)) }
    }

    @Test
    fun comparatorRejectsMissingEvidenceBadgeDriftAndDifferentWorlds() {
        val point = samplePoint()
        val trace = EpisodeProof(List(10) { point }, "synthetic", 40, 97)
        val wrong =
            listOf(
                trace.copy(checkpoints = emptyList()),
                trace.copy(checkpoints = trace.checkpoints.dropLast(1) + point.copy(clock = StoryClock(11))),
                trace.copy(
                    checkpoints = trace.checkpoints.dropLast(1) + point.copy(badges = mapOf(AppId("chat") to 1)),
                ),
                trace.copy(worldHash = "different"),
                trace.copy(journalSize = 39),
                trace.copy(lastLine = 96),
            )
        for (bad in wrong) assertFailsWith<IllegalStateException> { compareEpisode(trace, bad, 40, 1000) }
    }
}
