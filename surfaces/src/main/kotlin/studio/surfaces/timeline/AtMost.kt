package studio.surfaces.timeline

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

/** As high as its words, and never higher than [most]. What is longer scrolls, and nothing beside it loses its place. */
@Composable
internal fun Modifier.atMost(most: Dp): Modifier {
    val place = rememberScrollState()
    return heightIn(max = most).verticalScroll(place, enabled = place.canScrollForward || place.canScrollBackward)
}
