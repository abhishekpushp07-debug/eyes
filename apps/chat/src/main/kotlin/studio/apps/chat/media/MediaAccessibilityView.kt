package studio.apps.chat.media

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import kotlinx.collections.immutable.PersistentList
import studio.apps.chat.live.messageTime
import studio.apps.chat.timeline.spokenMark
import studio.engine.world.Item
import studio.script.model.Cast
import studio.script.model.LexKeys
import studio.script.model.ir.AssetRef
import studio.ui.phone.media.mediaSender

@Composable
internal fun Modifier.photoDescription(
    alt: String?,
    sender: String,
    time: String,
): Modifier {
    val label = MediaA11y.photo(alt, sender, time, LocalMediaWords.current)
    return semantics { contentDescription = label }
}

@Composable
internal fun regionChoices(
    regions: PersistentList<PictureRegion>,
    onRegionTap: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (onRegionTap == null) return
    val items = MediaA11y.choices(comparing = true, regions)
    if (items.isEmpty()) return
    val surface = LocalMediaPalette.current.surface
    Column(modifier.background(surface, MediaTokens.rounded).verticalScroll(rememberScrollState())) {
        mediaText(
            LocalMediaWords.current.text(LexKeys.MEDIA_DIFFERENCES),
            Modifier.semantics { heading() }.padding(MediaTokens.inset),
            MediaTokens.title,
        )
        for (choice in items) {
            key(choice, onRegionTap) {
                val action = Modifier.fillMaxWidth().mediaAction { onRegionTap(choice.id) }.padding(MediaTokens.inset)
                mediaText(choice.label, action)
            }
        }
    }
}

@Composable
internal fun Cast.photoLabel(
    target: PhotoPage,
    asset: AssetRef,
): String {
    val item = target.item as? Item.Bubble
    val sender = mediaSender(target.thread, item?.from).orEmpty()
    val time =
        item
            ?.messageTime
            ?.clock
            ?.format()
            .orEmpty()
    val words = LocalMediaWords.current
    val photo = MediaA11y.photo(asset.picture?.alt, sender, time, words)
    return listOfNotNull(photo, item?.spokenMark(words)).joinToString("\n")
}
