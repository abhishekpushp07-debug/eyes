package studio.apps.chat.timeline

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import studio.apps.chat.live.messageTime
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.script.model.words.P63Words
import studio.ui.kit.icons.Icons

/** A ring and two hands that do not meet. Nobody was there when the minute came. */
private const val DIAL = "M21 12A9 9 0 1 1 3 12A9 9 0 1 1 21 12ZM12 8.8V6M14.8 13.6L16.5 14.6"
private const val SIDE = 24
private const val STROKE = 1.7f

private val hollow =
    ImageVector
        .Builder("Set", SIDE.dp, SIDE.dp, SIDE.toFloat(), SIDE.toFloat())
        .addPath(
            addPathNodes(DIAL),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = STROKE,
            strokeLineCap = StrokeCap.Round,
        ).build()

/** The small clock before a minute. */
internal enum class TimeMark(
    val glyph: ImageVector,
) {
    /** The minute is when it was typed. It went later. */
    TYPED(Icons.Clock),

    /** It was set beforehand and went at this minute by itself. */
    SET(hollow),
}

internal val Item.Bubble.mark: TimeMark? get() = TimeMark.SET.takeIf { meta.sendsItself }

/** What the mark says to somebody who does not see it. The moment of setting stands on the sheet, for everybody. */
internal fun Item.Bubble.spokenMark(words: Lexicon): String? {
    val sent = messageTime?.takeIf { meta.sendsItself } ?: return null
    return words.text(P63Words.A11Y_ITSELF, "time" to sent.clock.format())
}
