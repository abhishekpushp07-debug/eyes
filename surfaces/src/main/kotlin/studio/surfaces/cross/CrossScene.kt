package studio.surfaces.cross

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import studio.engine.query.ArgumentView
import studio.engine.query.InteractionView
import studio.engine.query.argumentFiles
import studio.engine.query.argumentView
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.LexKeys
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target
import studio.surfaces.compare.label
import studio.ui.kit.Studio

/** What the story shows of one question in one [frame], and everything he can lay before it. */
@Immutable
internal class CrossScene(
    val frame: SessionState,
    val view: ArgumentView,
    val claims: PersistentMap<ClaimId, String>,
    val evidence: PersistentList<EvidenceRow>,
)

/** The phone lies there for an hour, and the story shows no question. His board stands on the last frame that did. */
@Composable
internal fun TitleSession.crossScene(question: InteractionView): CrossScene? {
    val frame by state.collectAsState()
    val separator = Studio.lexicon.text(LexKeys.MEDIA_SEPARATOR)
    val now =
        remember(this, frame, question, separator) {
            argumentView(frame, question)?.let { view ->
                CrossScene(frame, view, view.claims().toPersistentMap(), view.sources(this, frame, separator))
            }
        }
    val last = remember(this, question.index) { mutableStateOf(now) }
    SideEffect { if (now != null) last.value = now }
    return now ?: last.value
}

/** Everything that he may lay before a listener, under keys that survive a restart. */
internal fun ArgumentView.sources(
    session: TitleSession,
    state: SessionState,
    separator: String,
): PersistentList<EvidenceRow> {
    val files =
        session.argumentFiles(state).flatMap { source ->
            val name = source.file.details.name
            val card = Target.File(source.file.id) to name
            listOf(card) + source.passages.map { (target, line) -> target to (name + separator + line) }
        }
    return (evidence + files).identified().toPersistentList()
}

private fun ArgumentView.claims(): Map<ClaimId, String> =
    (fields["claim"] as? JsonArray)
        .orEmpty()
        .mapNotNull { entry ->
            val claim = entry as? JsonObject ?: return@mapNotNull null
            val id = claim.label("id").takeIf(String::isNotBlank) ?: return@mapNotNull null
            val words = claim.label("from").substringAfter('"').substringBeforeLast('"')
            ClaimId(id) to words
        }.toMap()
