package studio.apps.social.story

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import studio.apps.social.PictureSlot
import studio.kernel.AssetId
import studio.ui.kit.Studio
import studio.ui.kit.components.Text

private const val CARD_LETTERS = 6.3f
private const val WORD_LINES = 4
private const val UPRIGHT = 0.74f

@Composable
internal fun cardWidth(): Dp {
    val letter = Studio.type.bodySmall.fontSize
    return with(LocalDensity.current) { letter.toDp() } * CARD_LETTERS
}

/** Everything of a person that is not a post lies in such a card, in its line. */
@Composable
internal fun UprightCard(
    ink: RingInk,
    part: () -> Float,
    content: @Composable () -> Unit,
) {
    val size = Studio.dimens
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(UPRIGHT)
            .burningRing(ink, size.space12, part)
            .padding(size.space8),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** The picture, or the words when there is none. */
@Composable
internal fun CardContent(
    asset: AssetId?,
    words: String,
    picture: PictureSlot,
) {
    val size = Studio.dimens
    val inside = Modifier.fillMaxSize().clip(RoundedCornerShape(size.space8))
    if (asset != null) {
        picture(asset, inside)
    } else {
        Box(inside.background(Studio.colors.surface2).padding(size.space8)) {
            Text(words, style = Studio.type.bodySmall, maxLines = WORD_LINES)
        }
    }
}

@Composable
internal fun Hole(
    words: String,
    type: TextStyle = Studio.type.bodySmall,
) {
    Text(
        words,
        style = remember(type) { type.copy(textAlign = TextAlign.Center) },
        color = Studio.colors.onSurfaceMedium,
    )
}
