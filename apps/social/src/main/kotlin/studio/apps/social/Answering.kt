package studio.apps.social

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import studio.apps.social.comments.WordButton
import studio.apps.social.feed.Said
import studio.apps.social.feed.spoken
import studio.engine.query.fileAnswers
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.LexKeys
import studio.script.model.ir.CommentTarget
import studio.script.model.ir.PostTarget
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.phone.plugin.rememberAnswerPrompt
import studio.ui.phone.shell.Submission
import studio.ui.phone.shell.rememberSubmission

/** A question waits for something of these pages. It says of which kind, and never which one. */
@Immutable
internal data class Answering(
    private val posts: Boolean,
    private val comments: Boolean,
    private val send: Submission,
) {
    fun takes(what: Target): Boolean = if (what is CommentTarget) comments else what is PostTarget && posts

    fun hand(what: Target): Unit = send { question -> Input.Submit(question, what) }
}

/** Null on every page that nobody asks about. */
internal val LocalAnswering = staticCompositionLocalOf<Answering?> { null }

@Composable
internal fun TitleSession.rememberAnswering(frame: SessionState): Answering? {
    val send = rememberSubmission(frame) ?: return null
    val asks = remember(frame, this) { fileAnswers(state.value) } ?: return null
    return Answering(asks.post, asks.comment, send).takeIf { asks.post || asks.comment }
}

/**
 * "Use as answer" for [what], as under a message. The first touch asks in the same place whether he means it, and shows
 * [preview], the words of the thing. The second one hands it in.
 */
@Composable
internal fun AnswerWord(
    what: Target,
    preview: String,
    place: @Composable (@Composable () -> Unit) -> Unit = { it() },
) {
    val way = LocalAnswering.current?.takeIf { it.takes(what) && preview.isNotEmpty() } ?: return
    key(way, what) {
        val prompt = rememberAnswerPrompt()
        if (prompt.visible) {
            prompt.Show()
        } else {
            place {
                WordButton(
                    Studio.lexicon.text(LexKeys.EVIDENCE_USE),
                ) { prompt.select(preview) { way.hand(what) } }
            }
        }
    }
}

/** Nothing for what is gone, so that nobody hands in what he cannot see. */
internal fun SocialWords.preview(said: Said?): String =
    said?.words.orEmpty().ifEmpty { said?.picture?.let(::spoken).orEmpty() }
