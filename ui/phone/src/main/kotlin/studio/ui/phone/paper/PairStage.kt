package studio.ui.phone.paper

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.components.Text

/** The pair above the hand that holds it. The two cuts slide together before the player's eyes; without motion they lie there at once. */
@Composable
internal fun <T : Any> BoxScope.pairStage(
    id: T,
    words: PairLooks<T>,
    cut: @Composable (Cut<T>, Modifier) -> Unit,
) {
    val still = Studio.reduceMotion
    var laid by remember(id) { mutableStateOf(still) }
    val haptics = LocalHapticPlayer.current
    val tick = Studio.haptics.tick
    LaunchedEffect(id) {
        laid = true
        haptics?.invoke(tick)
    }
    Column(
        Modifier
            .align(Alignment.TopCenter)
            .layout { stage, limits ->
                val placed = stage.measure(limits.copy(minWidth = NOTHING, minHeight = NOTHING))
                layout(placed.width, NOTHING) { placed.place(NOTHING, -placed.height - PAD.dp.roundToPx()) }
            }.background(Studio.colors.surface3, Studio.shapes.card)
            .padding(STAGE.dp),
        Arrangement.spacedBy(PAD.dp),
        Alignment.CenterHorizontally,
    ) {
        val lie = words.lay(id)
        val first = words.height(id, lie.height, LARGE, BROAD)
        CutPair(
            laid,
            Modifier.background(Studio.colors.paper).padding(GROUND.dp),
            lie,
            { cut(Cut(id, false), Modifier.height(first.dp)) },
            { cut(Cut(id, true), Modifier.height((first * lie.height).dp)) },
        )
        Text(words.name(id), style = Studio.type.meta, color = Studio.colors.onSurfaceHigh)
    }
}

private const val NOTHING = 0
private const val PAD = 8
private const val LARGE = 150

/** Two cuts of this width lie beside each other on a narrow phone, before the one slides over the other. */
private const val BROAD = 136

/** Paper around the pair, so that a cut that is leaned does not reach over the edge. */
private const val GROUND = 16
private const val STAGE = 12
