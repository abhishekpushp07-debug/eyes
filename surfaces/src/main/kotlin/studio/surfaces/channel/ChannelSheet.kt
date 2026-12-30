package studio.surfaces.channel

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.script.model.ir.Target
import studio.ui.kit.Studio

private const val INSET_DP = 16
private const val ROW_DP = 64
private const val GAP_DP = 8
private const val FILL = 1f

// The same field as in the composer below a conversation: the words lie ready, and only the way is still open.
private const val FOOT_DP = 6
private const val FIELD_DP = 48
private const val FIELD_INSET_DP = 10
private const val FIELD_RADIUS_DP = 24
private const val HALF = 2

/** Every row looks the same, whoever it is. What tells them apart is what the chats themselves would show. */
@Composable
internal fun channelSheet(
    prompt: String,
    words: String,
    ways: List<ChannelWay>,
    face: WayFace,
    choose: (Target) -> Unit,
) {
    val colors = Studio.colors
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.surface0)) {
        val half = maxHeight / HALF
        Column {
            BasicText(
                prompt,
                Modifier.padding(INSET_DP.dp).semantics { heading() },
                Studio.type.header.copy(color = colors.onSurfaceHigh),
            )
            LazyColumn(Modifier.weight(FILL)) {
                items(ways, key = { it.target.toString() }) { way ->
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = ROW_DP.dp)
                            .clickable(role = Role.Button) { choose(way.target) }
                            .padding(horizontal = INSET_DP.dp, vertical = GAP_DP.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) { face.Face(way.target, way.last) }
                }
            }
            foot(words, half)
        }
    }
}

/** Long words scroll in the lower half, so the first ways are always on the screen. */
@Composable
private fun foot(
    words: String,
    limit: Dp,
) {
    val colors = Studio.colors
    Box(Modifier.fillMaxWidth().background(colors.surface1).padding(FOOT_DP.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(colors.surface2, RoundedCornerShape(FIELD_RADIUS_DP.dp))
                .heightIn(min = FIELD_DP.dp, max = limit)
                .padding(horizontal = FIELD_INSET_DP.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicText(
                words,
                Modifier.verticalScroll(rememberScrollState()).padding(vertical = FOOT_DP.dp),
                Studio.type.body.copy(color = colors.onSurfaceHigh),
            )
        }
    }
}
