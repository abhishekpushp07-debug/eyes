package studio.ui.phone.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.query.fileAnswers
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.Target
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.phone.shell.LocalAnswerMiss
import studio.ui.phone.shell.rememberHandIn

/** What the story takes from a picture right now, in whatever app it lies open. Without a question nothing answers. */
@Immutable
public class PictureAnswers internal constructor(
    /** The place a finger showed, and the marked thing that lies there. Null: nothing the writer marked. */
    public val spot: ((AssetId, String?) -> Unit)?,
    public val sheet: (AssetId) -> SheetAnswers,
)

/** The question itself stays in the engine. Only what kind of thing it wants is known here, and never which. */
private data class Question(
    val index: Int,
    val spot: Boolean,
    val detail: Boolean,
)

private fun TitleSession.question(frame: SessionState): Question? {
    val kinds = fileAnswers(frame) ?: return null
    return frame.interaction?.let { Question(it.index, kinds.region, kinds.detail) }
}

/** The same answers for as long as the question is the same. */
@Composable
public fun rememberPictureAnswers(session: TitleSession): PictureAnswers {
    val asked by remember(session) { session.state.map(session::question).distinctUntilChanged() }
        .collectAsState(session.question(session.state.value))
    val board = LocalArgumentLinks.current
    val miss by rememberUpdatedState(LocalAnswerMiss.current)
    val handIn = session.rememberHandIn()
    return remember(session, asked, board, handIn) {
        val send =
            asked?.let { question ->
                { target: Target? -> session.answer(question, target, handIn) { miss(it) } }
            }
        val spot = send?.takeIf { asked?.spot == true }
        val detail = send?.takeIf { asked?.detail == true }
        PictureAnswers(
            spot = spot?.let { answer -> { asset, region -> answer(region?.let { Target.Hotspot(asset, it) }) } },
            sheet = { asset ->
                SheetAnswers(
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

/**
 * The story can have moved while the player read his choice again. An answer to an older question goes nowhere.
 * No target: the player showed a place without a mark. That is wrong like any other answer, and tells no more.
 */
private fun TitleSession.answer(
    question: Question,
    target: Target?,
    handIn: (SessionState, Input.Submit) -> Boolean,
    miss: (SessionState) -> Unit,
) {
    val now = state.value
    if (question(now) != question) return
    if (target == null || !handIn(now, Input.Submit(question.index, target))) miss(now)
}
