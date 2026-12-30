package studio.ui.phone.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import studio.engine.query.fileAnswers
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.Target
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.phone.shell.LocalAnswerMiss
import studio.ui.phone.shell.rememberAsked
import studio.ui.phone.shell.rememberHandIn
import studio.ui.phone.shell.rememberYes

/** What the story takes from a picture right now, in whatever app it lies open. Without a question nothing answers. */
@Immutable
public class PictureAnswers internal constructor(
    /** The place a finger showed, and the marked thing that lies there. Null: nothing the writer marked. */
    public val spot: ((AssetId, String?) -> Unit)?,
    public val sheet: (AssetId) -> SheetAnswers,
)

/** The question itself stays in the engine. Only what kind of thing it wants is known here, and never which. */
private data class Question(
    val playback: Long,
    val index: Int,
    val spot: Boolean,
    val detail: Boolean,
)

private fun TitleSession.question(frame: SessionState): Question? {
    val kinds = fileAnswers(frame) ?: return null
    return frame.interaction?.let { Question(frame.playback, it.index, kinds.region, kinds.detail) }
}

/** The same answers for as long as the question is the same. */
@Composable
public fun rememberPictureAnswers(session: TitleSession): PictureAnswers {
    val asked = session.rememberAsked { question(it) }
    val yes = asked?.let { session.rememberYes(it.playback, it.index) }
    val board = LocalArgumentLinks.current
    val miss by rememberUpdatedState(LocalAnswerMiss.current)
    val handIn = session.rememberHandIn()
    return remember(session, asked, yes, board, handIn) {
        val send =
            yes?.let { hand -> { target: Target? -> hand { now -> session.took(now, target, handIn) { miss(it) } } } }
        val spot = send?.takeIf { asked.spot }
        val detail = send?.takeIf { asked.detail }
        PictureAnswers(
            spot = spot?.let { answer -> { asset, region -> answer(region?.let { Target.Hotspot(asset, it) }) } },
            sheet = { asset ->
                SheetAnswers(
                    asks = asked?.let { "${it.index}:${asset.value}" },
                    attach = { field -> board?.offer(DetailTarget(asset, field.wire)) },
                    answer =
                        detail?.let { answer ->
                            { field ->
                                answer(DetailTarget(asset, field.wire))
                                true
                            }
                        },
                )
            },
        )
    }
}

/** No target: the player showed a place without a mark. That is wrong like any other answer, and tells no more. */
private fun TitleSession.took(
    now: SessionState,
    target: Target?,
    handIn: (SessionState, Input.Submit) -> Boolean,
    miss: (SessionState) -> Unit,
): Boolean {
    val question = now.interaction ?: return true
    val heard = target != null && handIn(now, Input.Submit(question.index, target))
    if (!heard && state.value === now) miss(now)
    return heard
}
