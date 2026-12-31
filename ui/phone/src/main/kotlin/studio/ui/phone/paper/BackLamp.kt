package studio.ui.phone.paper

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import studio.script.model.story.PaperLayer
import studio.script.model.story.PaperLayers
import studio.script.model.words.P59Words
import studio.ui.kit.Studio
import kotlin.math.roundToInt

/** The lamp behind the page, from 0 to 100, and what it has brought up so far. A page without layers only glows. */
@Stable
public class BackLamp(
    private val sheet: PaperLayers?,
    strength: Int = DARK,
    private var most: Int = strength,
) {
    public var strength: Int by mutableIntStateOf(strength)
        private set
    public val shown: List<PaperLayer> by derivedStateOf { through(this.strength) }

    internal val layers: List<PaperLayer> get() = sheet?.layers.orEmpty()

    /** What came up last. Each layer is named once, however often the lamp goes up and down. */
    public var risen: List<PaperLayer> by mutableStateOf(emptyList())
        private set

    public fun set(to: Int) {
        strength = to.coerceIn(DARK, BRIGHT)
        if (strength <= most) return
        val known = through(most)
        most = strength
        risen = shown.filter { it !in known }.ifEmpty { risen }
    }

    private fun through(strength: Int) = sheet?.shown(strength).orEmpty()

    public companion object {
        public const val DARK: Int = 0
        public const val BRIGHT: Int = 100

        /** What another build of the app wrote may be no lamp at all. Then it is dark behind the page, as on the first day. */
        public fun saver(sheet: PaperLayers?): Saver<BackLamp, *> =
            Saver<BackLamp, Any>({ intArrayOf(it.strength, it.most) }) { kept ->
                val lit = (kept as? IntArray)?.takeIf { it.size == LIT }?.map { it.coerceIn(DARK, BRIGHT) }
                lit?.let { (strength, most) -> BackLamp(sheet, strength, most) }
            }

        private const val LIT = 2
    }
}

/** The finger sets the lamp anywhere. A screen reader goes in steps of ten. */
@Composable
public fun BackLampSlider(
    lamp: BackLamp,
    modifier: Modifier = Modifier,
) {
    val name = Studio.lexicon.text(P59Words.BEHIND)
    val rail = Studio.colors.outline
    val lit = Studio.colors.accent
    Box(
        modifier
            .height(TOUCH.dp)
            .semantics {
                contentDescription = name
                progressBarRangeInfo = ProgressBarRangeInfo(lamp.strength.toFloat(), RANGE, BETWEEN)
                setProgress {
                    lamp.set(it.roundToInt())
                    true
                }
            }.pointerInput(lamp) {
                val inset = KNOB.dp.toPx()

                fun set(x: Float) =
                    lamp.set(((x - inset) / (size.width - inset - inset) * BackLamp.BRIGHT).roundToInt())
                awaitEachGesture {
                    val down = awaitFirstDown().also { it.consume() }
                    set(down.position.x)
                    drag(down.id) {
                        it.consume()
                        set(it.position.x)
                    }
                }
            }.drawBehind {
                val inset = KNOB.dp.toPx()
                val start = Offset(inset, center.y)
                val end = Offset(this.size.width - inset, center.y)
                val knob = start + (end - start) * (lamp.strength.toFloat() / BackLamp.BRIGHT)
                drawLine(rail, start, end, RAIL.dp.toPx(), StrokeCap.Round)
                drawLine(lit, start, knob, RAIL.dp.toPx(), StrokeCap.Round)
                drawCircle(lit, inset, knob)
            },
    )
}

private val RANGE = BackLamp.DARK.toFloat()..BackLamp.BRIGHT.toFloat()
private const val BETWEEN = 9 // Stops between dark and bright, so that one step is ten.
private const val TOUCH = 48
private const val RAIL = 4
private const val KNOB = 10
