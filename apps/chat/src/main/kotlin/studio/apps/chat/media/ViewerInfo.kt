package studio.apps.chat.media

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import studio.apps.chat.chatPlayback
import studio.kernel.AssetId
import studio.script.model.ir.AssetRef
import studio.ui.kit.Studio
import studio.ui.kit.layout.safeBottom
import studio.ui.phone.media.PictureSheetState
import studio.ui.phone.media.pictureSheet
import studio.ui.phone.media.rememberPictureAnswers
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.shell.answersClose
import studio.ui.phone.shell.missesHere

internal typealias ViewerSheet = @Composable (PictureSheetState, Modifier) -> Unit

/** The window of a picture. A wrong answer in it is told beside the finger, and a right one gives the chat free. */
@Composable
internal fun AppPluginHost.answeredHere(
    close: () -> Unit,
    content: @Composable () -> Unit,
) {
    val session = chatPlayback()?.session ?: return content()
    missesHere(session) { answersClose(close, content) }
}

/** The sheet in a message answers the story like the one in the photos app. */
@Composable
internal fun AppPluginHost.askedSheet(asset: AssetRef): ViewerSheet {
    val session = chatPlayback()?.session ?: return { state, modifier -> pictureSheet(state, modifier) }
    val id = AssetId(asset.id)
    return { state, modifier ->
        val answers = rememberPictureAnswers(session)
        pictureSheet(state, modifier, remember(answers, id) { answers.sheet(id) })
    }
}

/** A picture in a message has the same sheet as in the photos app. */
@Composable
internal fun viewerInfo(
    details: ViewerDetails,
    draw: ViewerSheet,
    place: Modifier,
    below: Dp = MediaTokens.inset,
) {
    val inset = MediaTokens.inset
    val sheet = details.sheet
    val ground = if (sheet == null) Color.Black else Studio.colors.surface2
    val panel = place.fillMaxWidth().background(ground).safeBottom()
    Box(panel.padding(inset, inset, inset, below)) {
        if (sheet == null) {
            mediaText(details.info, color = Color.White)
        } else {
            draw(sheet, Modifier.verticalScroll(rememberScrollState()))
        }
    }
}
