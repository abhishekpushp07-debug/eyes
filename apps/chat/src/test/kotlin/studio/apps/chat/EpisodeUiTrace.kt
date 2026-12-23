package studio.apps.chat

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import studio.apps.chat.composer.BottomKind
import studio.apps.chat.timeline.RowKind
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.StoryClock
import studio.kernel.ThreadId

private const val CHECKPOINTS = 10
private const val INPUTS = 40
private const val LAST_LINE = 97
private const val FIRST = 0
private const val TAIL = 3

internal data class VisibleMessage(
    val kind: RowKind,
    val sender: ContactId?,
)

internal data class UiCheckpoint(
    val thread: ThreadId,
    val tail: List<VisibleMessage>,
    val bottom: BottomKind,
    val clock: StoryClock,
    val badges: Map<AppId, Int>,
)

internal data class EpisodeProof<H : Any>(
    val checkpoints: List<UiCheckpoint>,
    val worldHash: H,
    val journalSize: Int,
    val lastLine: Int,
)

internal data class FlowCounts(
    val actions: Int,
    val elapsedMs: Long,
    val checkpoints: Int,
)

/** The private integration run supplies an independently reviewed trace and an engine-only terminal hash. */
internal fun <H : Any> compareEpisode(
    expected: EpisodeProof<H>,
    actual: EpisodeProof<H>,
    actions: Int,
    elapsedMs: Long,
): FlowCounts {
    check(expected.checkpoints.size == CHECKPOINTS && actual.checkpoints.size == CHECKPOINTS)
    check(actual.journalSize == INPUTS && expected.journalSize == INPUTS)
    check(expected.lastLine == LAST_LINE && actual.lastLine == LAST_LINE)
    check(actions > FIRST && elapsedMs >= FIRST)
    expected.checkpoints.forEachIndexed { index, point ->
        check(point.tail.size <= TAIL)
        check(point == actual.checkpoints[index]) { "Checkpoint mismatch at index $index" }
    }
    check(expected.worldHash == actual.worldHash) { "World hash mismatch" }
    return FlowCounts(actions, elapsedMs, CHECKPOINTS)
}

/** Resolve by current, enabled semantics only. Never include a private target label in failure text. */
internal class SemanticDriver(
    private val view: ComposeView,
) {
    var actions = FIRST
        private set

    fun tap(label: String) {
        val matches =
            view.chatNodes().filter { node ->
                val config = node.config
                val textMatch = config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true
                val clickable = config.getOrNull(SemanticsActions.OnClick)?.action != null
                val enabled = config.getOrNull(SemanticsProperties.Disabled) == null
                val bounds = node.boundsInRoot
                val visible = bounds.width > FIRST && bounds.height > FIRST
                visible && clickable && enabled && (node.chatLabel() == label || textMatch)
            }
        val target = checkNotNull(matches.singleOrNull()) { "Expected one visible enabled action" }
        check(target.config[SemanticsActions.OnClick].action?.invoke() == true)
        actions++
        view.settleChat()
    }
}
