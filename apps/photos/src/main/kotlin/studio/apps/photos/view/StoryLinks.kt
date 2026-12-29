package studio.apps.photos.view

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.query.GalleryView
import studio.engine.query.fileAnswers
import studio.engine.query.submitAnswer
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.Details
import studio.script.model.ir.Target
import studio.script.model.words.P58Words
import studio.ui.phone.media.SheetAnswers
import studio.ui.phone.media.SheetOrigin
import studio.ui.phone.media.mediaSender
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.phone.shell.LocalAnswerMiss

/** What the story takes from a picture right now. Without a question nothing in a picture answers. */
internal class StoryLinks(
    /** The place a finger showed, and the marked thing that lies there. Null: nothing the writer marked. */
    val spot: ((AssetId, String?) -> Unit)? = null,
    val sheet: (AssetId) -> SheetAnswers = { SheetAnswers() },
    val read: (AssetId) -> Unit = {},
    val origins: (GalleryView.Picture) -> List<SheetOrigin> = { emptyList() },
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

@Composable
internal fun rememberStoryLinks(
    session: TitleSession,
    host: AppPluginHost,
): StoryLinks {
    val asked by remember(session) { session.state.map(session::question).distinctUntilChanged() }
        .collectAsState(session.question(session.state.value))
    val board = LocalArgumentLinks.current
    val miss by rememberUpdatedState(LocalAnswerMiss.current)
    return remember(session, host, asked, board) {
        val send = asked?.let { question -> { target: Target? -> session.answer(question, target) { miss(it) } } }
        StoryLinks(
            spot =
                send?.takeIf { asked?.spot == true }?.let { answer ->
                    { asset, region -> answer(region?.let { Target.Hotspot(asset, it) }) }
                },
            sheet = { asset ->
                SheetAnswers(
                    attach = { field -> board?.offer(DetailTarget(asset, field.wire)) },
                    answer =
                        send?.takeIf { asked?.detail == true }?.let { answer ->
                            { field ->
                                answer(DetailTarget(asset, field.wire))
                                true
                            }
                        },
                )
            },
            read = { asset -> host.read(session, asset) },
            origins = host::origins,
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
    miss: (SessionState) -> Unit,
) {
    val now = state.value
    if (question(now) != question) return
    if (target == null || !submitAnswer(now, Input.Submit(question.index, target), miss)) miss(now)
}

/** Some stories go on as soon as the player has read what a picture says about itself. */
private fun AppPluginHost.read(
    session: TitleSession,
    asset: AssetId,
) {
    val offered =
        session.state.value.interaction
            ?.actTargets ?: return
    val file = Target.File(asset)
    listOf(Details(file), file).firstOrNull { it in offered }?.let { intent(Intent.Play(Input.Act(it))) }
}

/** The messages that brought it, by the name their conversation shows. */
private fun AppPluginHost.origins(picture: GalleryView.Picture): List<SheetOrigin> =
    picture.senders.mapNotNull { sender ->
        val name = title.cast.mediaSender(sender.thread, sender.from) ?: return@mapNotNull null
        val app =
            title.cast.threads
                .singleOrNull { it.id == sender.thread }
                ?.host ?: return@mapNotNull null
        SheetOrigin(lex.text(P58Words.MESSAGE, "sender" to name)) {
            nav.open(app, AppRoute(app, sender.thread, sender.seq.toLong()))
        }
    }
