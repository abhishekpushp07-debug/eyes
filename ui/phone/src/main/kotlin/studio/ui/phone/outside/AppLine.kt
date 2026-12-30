package studio.ui.phone.outside

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import kotlinx.collections.immutable.persistentListOf
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.phone.scene.narrationCard

private const val REST = 1f

/**
 * One line that stands in an app and in none of its conversations. What the app says itself can have a [head]. The
 * narrator has neither head nor [minute].
 */
@Immutable
public data class AppLine(
    val seq: Int,
    val text: String,
    val head: String? = null,
    val minute: String? = null,
    val narrated: Boolean = false,
) {
    public companion object {
        /** The story writes the parts of such a line with this between them. */
        public const val BETWEEN: String = " · "
    }
}

/** The narrator looks here as he does in a conversation. The words of the app lie on a card. [arrived] is read out. */
@Composable
public fun appLine(
    line: AppLine,
    arrived: Boolean,
) {
    val size = Studio.dimens
    val ink = Studio.colors
    val spoken =
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            if (arrived) liveRegion = LiveRegionMode.Polite
        }
    if (line.narrated) {
        Box(spoken) {
            val body = Studio.type.narration.copy(color = ink.onSurfaceHigh)
            narrationCard(persistentListOf(line.text), body, ink.surface1, ink.outline)
        }
        return
    }
    val card = spoken.padding(horizontal = size.space16).background(ink.surface2, Studio.shapes.card)
    Row(card.padding(size.space16), Arrangement.spacedBy(size.space12)) {
        Column(Modifier.weight(REST), Arrangement.spacedBy(size.space4)) {
            if (line.head != null) Text(line.head, style = Studio.type.header)
            Text(line.text, style = Studio.type.body, color = ink.onSurfaceHigh)
        }
        if (line.minute != null) BasicText(line.minute, style = Studio.type.meta.copy(color = ink.onSurfaceMedium))
    }
}
