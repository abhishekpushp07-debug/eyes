package studio.apps.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import studio.script.model.words.P64Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons

private const val FULL = 1f
private const val KEY = 56
private const val ICON = 24
private const val BOX = 24f
private const val LINE = 1.8f
private const val LEVEL = 0f
private const val TURNED = 135f
private const val ONE_LINE = 1

private val loud by lazy {
    ImageVector
        .Builder("Speaker", ICON.dp, ICON.dp, BOX, BOX)
        .addPath(
            addPathNodes("M4 9H8L13 5V19L8 15H4ZM16.5 9Q18.5 12 16.5 15M19 6.5Q22.5 12 19 17.5"),
            stroke = SolidColor(Color.White),
            strokeLineWidth = LINE,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
}

/** The furniture of a phone. A key that the story has no use for shakes, and none is grey before it has been tried. */
@Composable
internal fun callKeys(
    hand: TalkHand,
    face: TalkHand.Face,
    live: Boolean,
) = BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = Studio.dimens.space8)) {
    val lex = Studio.lexicon
    val words = CallKey.entries.map { lex.text(it.word) }
    val label = Studio.type.label.fitting(words, maxWidth / words.size - Studio.dimens.space8)
    Row {
        for (key in CallKey.entries) {
            callKey(key, label, face.refused?.takeIf { it.key == key }, live) { hand.press(key) }
        }
    }
}

@Composable
private fun RowScope.callKey(
    key: CallKey,
    label: TextStyle,
    refused: TalkHand.Refusal?,
    live: Boolean,
    press: () -> Unit,
) = Pressable(press, Modifier.weight(FULL).refusal(refused), live) {
    val colors = Studio.colors
    val ends = key == CallKey.End
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(KEY.dp).background(if (ends) colors.danger else colors.surface2, Studio.shapes.pill),
            Alignment.Center,
        ) {
            val lies = Modifier.size(ICON.dp).graphicsLayer { rotationZ = if (ends) TURNED else LEVEL }
            Icon(key.icon, null, lies, if (ends) colors.surface0 else colors.onSurfaceHigh)
        }
        val word = Modifier.padding(top = Studio.dimens.space4)
        Text(Studio.lexicon.text(key.word), word, label, colors.onSurfaceMedium, ONE_LINE)
    }
}

private val CallKey.icon: ImageVector
    get() =
        when (this) {
            CallKey.Mute -> Icons.Mic
            CallKey.Keypad -> Icons.Grid
            CallKey.Speaker -> loud
            CallKey.End -> Icons.Phone
        }

private val CallKey.word: String
    get() =
        when (this) {
            CallKey.Mute -> P64Words.MUTE
            CallKey.Keypad -> P64Words.KEYPAD
            CallKey.Speaker -> P64Words.SPEAKER
            CallKey.End -> P64Words.END
        }
