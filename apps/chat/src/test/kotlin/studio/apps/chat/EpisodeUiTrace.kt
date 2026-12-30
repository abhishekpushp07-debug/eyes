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

/** Four frames each: nobody reads for more than forty seconds. */
private const val PAGES = 625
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

internal data class InputPrefix<H : Any>(
    val count: Int,
    val hash: H,
)

internal data class ObservedWalk<H : Any>(
    val exchange: EpisodeProof<H>,
    val prefix: InputPrefix<H>,
)

/** Each committed ordinal is recorded at most once and only after a mounted action succeeds. */
internal data class SemanticCoverage(
    val committedByTap: Set<Int>,
    val directRoutes: Int,
    val actions: Int,
    val elapsedMs: Long,
)

/** The last exchange instruction and the fortieth accepted command can occur in different VM steps. */
internal fun <H : Any> compareWalk(
    expected: ObservedWalk<H>,
    actual: ObservedWalk<H>,
    coverage: SemanticCoverage,
): FlowCounts {
    check(expected.prefix.count == INPUTS && actual.prefix.count == INPUTS)
    check(expected.prefix.hash == actual.prefix.hash) { "Input prefix mismatch" }
    coverage.requireInputs(maxOf(INPUTS, expected.exchange.journalSize))
    return compareExchange(expected.exchange, actual.exchange, coverage.actions, coverage.elapsedMs)
}

/** The cold-open check ends at the exchange itself, before any later proof choices. */
internal fun <H : Any> compareOpening(
    expected: EpisodeProof<H>,
    actual: EpisodeProof<H>,
    coverage: SemanticCoverage,
): FlowCounts {
    coverage.requireInputs(expected.journalSize)
    return compareExchange(expected, actual, coverage.actions, coverage.elapsedMs)
}

private fun SemanticCoverage.requireInputs(required: Int) {
    check(actions >= required && actions >= committedByTap.size)
    check(directRoutes == FIRST)
    check((FIRST.inc()..required).all { it in committedByTap }) { "Missing semantic input" }
}

/** Retain the stricter single-boundary comparator for runs in which the two events coincide. */
internal fun <H : Any> compareEpisode(
    expected: EpisodeProof<H>,
    actual: EpisodeProof<H>,
    actions: Int,
    elapsedMs: Long,
): FlowCounts {
    check(actual.journalSize == INPUTS && expected.journalSize == INPUTS)
    return compareExchange(expected, actual, actions, elapsedMs)
}

/** The private integration run supplies an independently reviewed trace and an engine-only terminal hash. */
private fun <H : Any> compareExchange(
    expected: EpisodeProof<H>,
    actual: EpisodeProof<H>,
    actions: Int,
    elapsedMs: Long,
): FlowCounts {
    check(expected.checkpoints.size == CHECKPOINTS && actual.checkpoints.size == CHECKPOINTS)
    check(expected.journalSize > FIRST && expected.journalSize == actual.journalSize)
    check(expected.lastLine == LAST_LINE && actual.lastLine == LAST_LINE)
    check(actions > FIRST && elapsedMs >= FIRST)
    expected.checkpoints.forEachIndexed { index, point ->
        check(point.tail.size == TAIL)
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

    fun hold(message: String) {
        val entry =
            view.chatNodes().single { node ->
                node.config.contains(SemanticsActions.OnLongClick) &&
                    node.boundsInRoot.height > FIRST && node.boundsInRoot.width > FIRST &&
                    node.config
                        .getOrNull(SemanticsProperties.ContentDescription)
                        .orEmpty()
                        .any { message in it }
            }
        check(entry.config[SemanticsActions.OnLongClick].action?.invoke() == true)
        actions++
        view.settleChat()
    }

    /** The introduction of a tool waits until the last lines can have been read, and so does whoever answers it. */
    fun readUntil(label: String) {
        repeat(PAGES) { if (label !in view.visibleLabels()) view.settleChat() }
    }

    fun tap(label: String) {
        val matches =
            view.chatNodes().filter { node ->
                val config = node.config
                val textMatch = config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true
                val click = config.getOrNull(SemanticsActions.OnClick) ?: return@filter false
                val enabled = config.getOrNull(SemanticsProperties.Disabled) == null
                val bounds = node.boundsInRoot
                val visible = bounds.width > FIRST && bounds.height > FIRST
                visible && click.action != null && enabled &&
                    (node.chatLabel() == label || textMatch || click.label == label)
            }
        val target = checkNotNull(matches.singleOrNull()) { "Expected one visible enabled action" }
        check(target.config[SemanticsActions.OnClick].action?.invoke() == true)
        actions++
        view.settleChat()
    }
}

internal fun ComposeView.visibleLabels(): List<String> =
    chatNodes()
        .filterNot { it.boundsInRoot.isEmpty }
        .flatMap { node ->
            val descriptions = node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
            val texts =
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .map { it.text }
            descriptions + texts
        }
