package studio.apps.chat.composer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.ui.kit.Studio
import studio.ui.phone.clock.FuseLine
import studio.ui.phone.clock.LetItPass
import studio.ui.phone.clock.burning
import studio.ui.phone.clock.passable

/** The answers to a question that does not wait: its time above them, or "let it pass" as the last of them. */
@Composable
internal fun timedReplies(
    session: TitleSession,
    frame: SessionState,
    style: ComposerStyle,
    replies: @Composable () -> Unit,
) {
    val room = Modifier.padding(horizontal = Studio.dimens.space8)
    Column(Modifier.background(style.surface)) {
        FuseLine(frame.director.burning, room)
        replies()
        LetItPass(
            frame.director.passable,
            { taken -> session.letPass(frame, taken) },
            room.padding(bottom = Studio.dimens.space8),
        )
    }
}
