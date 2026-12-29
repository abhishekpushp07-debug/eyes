package studio.apps.chat.media

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import studio.kernel.StoryInstant
import studio.script.model.ir.AssetRef
import studio.script.model.story.PictureFacts
import studio.ui.kit.Studio
import studio.ui.kit.layout.safeBottom
import studio.ui.phone.media.pictureSheet

/** The file precedes its message. Without a time of its own, the message says when the picture was sent. */
internal fun AssetRef.facts(at: StoryInstant?): PictureFacts {
    val file = fileInfo(at)
    return PictureFacts(file.taken, file.sent ?: at, file.device)
}

/** A picture in a message has the same sheet as in the photos app. */
@Composable
internal fun viewerInfo(
    details: ViewerDetails,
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
            pictureSheet(sheet, Modifier.verticalScroll(rememberScrollState()))
        }
    }
}
