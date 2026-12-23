package studio.ui.phone.scene

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import studio.kernel.PinId
import studio.kernel.PlaceId

internal fun interface SceneBackdrop {
    @Composable
    fun draw(place: PlaceId)
}

internal data class SceneText(
    val heading: TextStyle,
    val body: TextStyle,
    val advanceLabel: String,
)

private const val FILL = 1f
private const val GUTTER_DP = 20
private const val BEAT_GAP_DP = 8

@Composable
internal fun sceneLayer(
    scene: SceneUi,
    style: SceneText,
    backdrop: SceneBackdrop,
    hurry: () -> Unit,
    pin: @Composable (PinId) -> Unit,
) {
    val list = rememberLazyListState()
    LaunchedEffect(scene.place, scene.beats.size) {
        if (scene.beats.isNotEmpty()) list.scrollToItem(scene.beats.lastIndex)
    }
    Box(Modifier.fillMaxSize()) {
        backdrop.draw(scene.place)
        Column(
            Modifier
                .fillMaxSize()
                .clickable(onClickLabel = style.advanceLabel, onClick = hurry)
                .padding(GUTTER_DP.dp),
        ) {
            Row {
                BasicText(scene.heading, Modifier.weight(FILL), style = style.heading)
                BasicText(scene.time.format(), style = style.heading)
            }
            LazyColumn(Modifier.weight(FILL), state = list) {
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
