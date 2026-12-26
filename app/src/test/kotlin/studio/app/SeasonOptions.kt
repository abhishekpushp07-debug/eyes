package studio.app

import androidx.compose.ui.semantics.SemanticsNode

private const val RETRY_FRAMES = 60

// Reply chips and card rows are composed eagerly. A previous answer can still be disabled during a retry.
// Scrolling the first available list here may move the conversation behind the question instead.
internal fun awaitSeasonOption(
    option: String,
    nodes: () -> List<SemanticsNode>,
    progress: () -> String = { "" },
    step: () -> Unit,
): SemanticsNode {
    repeat(RETRY_FRAMES) {
        nodes().firstOrNull { option in it.labels() && it.action() != null }?.let { return it }
        step()
    }
    val matches = nodes().filter { option in it.labels() }
    return checkNotNull(matches.firstOrNull { it.action() != null }) {
        "No enabled option after $RETRY_FRAMES frames, matching labels=${matches.size}. ${progress()}"
    }
}
