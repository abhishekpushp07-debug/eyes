package studio.surfaces.hearing

import androidx.compose.animation.core.animate
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.ui.kit.tokens.HapticSpec
import studio.ui.kit.tokens.Haptics
import studio.ui.kit.tokens.MotionTokens

/** The sound of the room, as far as a paper can change it. Without one the still cursor and the touch carry the quiet. */
public interface RoomSound {
    /** Paper on wood. */
    public fun knock()

    /** The room falls silent within [ms]. */
    public fun sink(ms: Int)

    public fun rise()

    public companion object None : RoomSound {
        override fun knock(): Unit = Unit

        override fun sink(ms: Int): Unit = Unit

        override fun rise(): Unit = Unit
    }
}

internal class HushSenses(
    val sound: RoomSound,
    val touch: ((HapticSpec) -> Unit)?,
) {
    /** The paper touches the wood. */
    fun land() {
        sound.knock()
        touch?.invoke(Haptics.tick)
    }

    /** The sound belongs to the whole phone and outlives the room. It comes back when the quiet is over, wherever he is by then. */
    suspend fun quiet(ms: Long) {
        try {
            sound.sink(SINK_MS)
            delay(ms)
        } finally {
            sound.rise()
        }
    }
}

/**
 * From the moment a paper leaves his hand until the room answers. It is told which paper, and never what became of it:
 * the quiet cannot give away what it does not know.
 */
@Stable
internal class Hush(
    private val pen: RecordPen,
) {
    /** The paper on its way over the rail, and then lying there. */
    var paper: TablePaper? by mutableStateOf(null)
        private set

    val lying: Boolean get() = paper != null && way == END

    /** For the draw phase: 0 in his hand, 1 on the rail. */
    var way: Float by mutableFloatStateOf(START)
        private set

    /** Returns when it is the turn of the room. */
    suspend fun fall(
        paper: TablePaper,
        still: Boolean,
        senses: HushSenses,
        /** Waits while he is not there. */
        back: suspend () -> Unit = {},
    ) {
        way = if (still) END else START
        this.paper = paper
        try {
            if (!still) animate(START, END, animationSpec = MotionTokens.timed(SLIDE_MS)) { value, _ -> way = value }
            pen.stopped = true
            senses.land()
            senses.quiet(if (still) SHORT_MS else QUIET_MS)
            back()
        } finally {
            pen.stopped = false
            this.paper = null
        }
    }
}

/** The paper gets smaller as it goes away from him and lies down flat where the room begins. Nothing else can be touched meanwhile. */
@Composable
internal fun paperOnItsWay(
    paper: TablePaper,
    marked: Int?,
    hush: Hush,
    rail: () -> Int,
) {
    sheetOfPaper(
        paper,
        marked,
        Modifier
            .fillMaxSize()
            .pointerInput(
                Unit,
            ) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }
            .graphicsLayer {
                val way = hush.way
                val size = END - way * (END - FAR_SIZE)
                val half = this.size.height * FAR_SIZE * FLAT_HEIGHT * HALF
                val place = maxOf(rail() + OVER.dp.toPx() - half, half + SENTENCE.dp.toPx())
                scaleX = size
                scaleY = size
                rotationX = way * FLAT
                rotationZ = way * ASIDE
                cameraDistance = FAR_EYE
                translationY = way * (place - this.size.height * HALF)
            }.padding(horizontal = SIDE.dp)
            .drawBehind {
                for (depth in SHADOW downTo ONE) {
                    val fall = depth * SHADOW_STEP.dp.toPx()
                    drawRect(Color.Black, Offset(fall, fall), size, alpha = hush.way * SHADE)
                }
            }.clearAndSetSemantics {},
    )
}

private const val SLIDE_MS = 180
private const val SINK_MS = 120
private const val QUIET_MS = 1_200L
private const val SHORT_MS = 600L
private const val FAR_SIZE = 0.19f
private const val FLAT = 52f
private const val FLAT_HEIGHT = 0.62f
private const val FAR_EYE = 32f
private const val OVER = 14
private const val SENTENCE = 36
private const val SHADOW = 4
private const val SHADOW_STEP = 6
private const val SHADE = 0.12f
private const val ASIDE = -4f
private const val HALF = 0.5f
