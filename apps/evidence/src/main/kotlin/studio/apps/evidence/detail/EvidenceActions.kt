package studio.apps.evidence.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import studio.apps.evidence.board.EvidenceBookmarks
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.PrimaryButton

/** Install per playback. Only a held key reaches these slots. The conversation owns the delayed send. */
@Stable
public class EvidenceActions(
    internal val answers: EvidenceAnswers? = null,
    internal val source: (String) -> (() -> Unit)? = { null },
    internal val shownTo: (String) -> List<String> = { emptyList() },
    internal val savedAt: (String) -> String? = { null },
    internal val media: EvidenceMedia? = null,
    internal val bookmarks: EvidenceBookmarks? = null,
)

public class EvidenceAnswers(
    private val destinations: @Composable (String) -> List<PinDestination>,
    private val route: (String) -> Unit,
    private val attach: (String, String) -> Unit,
) {
    @Composable
    internal fun Answers(key: String) {
        val open = destinations(key)
        val chooser = remember(this, key, open) { UseFromDetail(key, open) }
        DisposableEffect(chooser) { onDispose { chooser.retire() } }
        val words = Studio.lexicon
        for (destination in chooser.choices) {
            val label =
                destination.name
                    ?.takeIf { it.isNotBlank() }
                    ?.let { words.text(LexKeys.EVIDENCE_SHOW_TO, "name" to it) }
                    ?: words.text(LexKeys.EVIDENCE_USE)
            PrimaryButton(label, { chooser.choose(destination.interaction, route, attach) })
        }
    }
}
