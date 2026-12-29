package studio.surfaces.grounds

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import studio.script.model.words.P72Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.TitlePictures

/**
 * The listener's line in his own bubble. It stands where the button stood: a conversation goes on downwards, and nothing
 * on the table moves. Whatever changes on the table gives the button back.
 */
@Composable
internal fun Refusal(
    refused: Stage.Refused,
    sight: CaseSight,
    pictures: TitlePictures,
    modifier: Modifier = Modifier,
) {
    val key = if (sight.laid.lacks) P72Words.MISSING else P72Words.STRANGE
    val line = refused.line ?: Studio.lexicon.text(key)
    val meant = sight.papers.firstOrNull { it.target == sight.laid.strange }?.name
    val spoken = listOfNotNull(sight.listener.name, line, meant).joinToString(PAUSE)
    val colors = Studio.colors
    Row(
        modifier.heightIn(min = Studio.dimens.minTouchTarget).clearAndSetSemantics {
            contentDescription = spoken
            liveRegion = LiveRegionMode.Assertive
        },
        Arrangement.spacedBy(Studio.dimens.space8),
        Alignment.CenterVertically,
    ) {
        pictures.Face(sight.listener, Studio.dimens.space32)
        Text(
            line,
            Modifier
                .background(colors.bubbleIn, Studio.shapes.bubble)
                .padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space12),
            style = Studio.type.body,
            color = colors.onBubbleIn,
        )
    }
}

private const val PAUSE = ". "
