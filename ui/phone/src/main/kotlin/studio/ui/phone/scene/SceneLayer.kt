package studio.ui.phone.scene

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import studio.engine.session.SessionStatus
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.ui.phone.shell.PhoneSession

@Stable
internal fun interface SceneBackdrop {
    @Composable
    fun draw(place: PlaceId)
}

internal data class SceneText(
    val heading: TextStyle,
    val body: TextStyle,
    val advanceLabel: String,
    val heightFraction: Float = FILL,
)

private const val FILL = 1f
private const val GUTTER_DP = 20
private const val BEAT_GAP_DP = 8
private const val TIME_GAP_DP = 16

/** The whole page is the target. It must not shrink and fade like a button under the reader's finger. */
@Suppress("PressIndication")
@Composable
internal fun sceneLayer(
    scene: SceneUi,
    style: SceneText,
    backdrop: SceneBackdrop,
    hurry: () -> Unit,
    pin: @Composable (PinId) -> Unit,
) {
    val list = rememberLazyListState()
    LaunchedEffect(scene.place, scene.beats.size, style.heightFraction) {
        if (scene.beats.isNotEmpty()) {
            // The sheet or a window resize can move the final line below the viewport.
            snapshotFlow { list.layoutInfo.viewportSize }.collect { list.requestScrollToItem(scene.beats.lastIndex) }
        }
    }
    Box(Modifier.fillMaxSize()) {
        backdrop.draw(scene.place)
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(style.heightFraction)
                .clickable(null, indication = null, onClickLabel = style.advanceLabel, onClick = hurry)
                .padding(GUTTER_DP.dp),
        ) {
            if (scene.heading != null || scene.time != null) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(TIME_GAP_DP.dp, Alignment.End)) {
                    scene.heading?.let { BasicText(it, Modifier.weight(FILL), style = style.heading) }
                    scene.time?.let { BasicText(it.format(), style = style.heading) }
                }
            }
            LazyColumn(Modifier.fillMaxWidth().weight(FILL), state = list) {
                items(scene.beats) { text ->
                    BasicText(text, Modifier.padding(vertical = BEAT_GAP_DP.dp), style = style.body)
                }
            }
            LazyRow {
                items(scene.pins, key = { it.value }) { id -> pin(id) }
            }
        }
    }
}

/** Scope scroll position and taps to this visit, including consecutive visits to the same place. */
@Composable
internal fun PhoneSession.sceneLayer(
    heading: (PlaceId) -> String?,
    content: @Composable (SceneUi, () -> Unit) -> Unit,
) {
    val frame by owner.state.collectAsState()
    if (frame.status != SessionStatus.PLAYING) return
    val visible = frame.director.sceneUi(frame.view, heading) ?: return
    key(frame.playback, frame.director.scene?.headerSeq) {
        content(visible) { owner.advanceScene(frame) }
    }
}
