package studio.surfaces.field

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.kernel.AssetId
import studio.script.model.words.P65Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.say
import studio.ui.kit.components.Pressable
import studio.ui.kit.tokens.ColorTokens

/** A still of the title, or null while it loads and where there is none. */
internal typealias Stills = @Composable (AssetId) -> ImageBitmap?

/** The kept pictures in their order. Nothing comes off the roll again: that is what makes each of them cost something. */
@Stable
internal class Roll(
    val shots: Int,
    kept: List<Int> = emptyList(),
) {
    enum class Reply { KEPT, TWICE, FULL }

    var kept: PersistentList<Int> by mutableStateOf(kept.toPersistentList())
        private set
    val left: Int get() = shots - kept.size

    /** The same still a second time would cost a place and show nothing new. */
    fun keep(frame: Int): Reply =
        when {
            frame in kept -> {
                Reply.TWICE
            }

            left <= NONE -> {
                Reply.FULL
            }

            else -> {
                kept = kept.adding(frame)
                Reply.KEPT
            }
        }
}

/** A strip of film: the kept pictures, and the empty places that are left. */
@Composable
internal fun rollStrip(
    watch: Watch,
    stills: Stills,
    modifier: Modifier = Modifier,
) {
    val film = ColorTokens.Dark
    Row(
        modifier
            .fillMaxWidth()
            .background(film.surface0)
            .drawBehind { holes(film) }
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Studio.dimens.space12, vertical = RIM.dp),
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space8, Alignment.CenterHorizontally),
    ) {
        repeat(watch.roll.shots) { place ->
            val frame = watch.roll.kept.getOrNull(place)
            if (frame == null) emptyPlace() else keptPicture(watch, frame, stills)
        }
    }
}

@Composable
private fun emptyPlace() {
    val word = Studio.lexicon.text(P65Words.EMPTY)
    Box(
        Modifier
            .size(PLACE_WIDTH.dp, PLACE_HEIGHT.dp)
            .border(Studio.dimens.outline, ColorTokens.Dark.outline)
            .say(word),
    )
}

@Composable
private fun keptPicture(
    watch: Watch,
    frame: Int,
    stills: Stills,
) {
    val sight = watch.line.of(frame) ?: return
    val film = ColorTokens.Dark
    val label = Studio.lexicon.text(P65Words.KEPT, "time" to watch.line.clock(sight))
    val rim = if (watch.opened == sight) film.accent else film.onSurfaceMedium
    Pressable({ watch.open(frame) }, Modifier.size(PLACE_WIDTH.dp, PLACE_HEIGHT.dp), description = label) {
        Box(Modifier.fillMaxSize().background(film.surface2).border(Studio.dimens.space2, rim)) {
            sight.still?.let { stills(it) }?.let { picture ->
                Image(
                    picture,
                    null,
                    Modifier.fillMaxSize().padding(Studio.dimens.space2),
                    contentScale = ContentScale.Crop,
                )
            }
        }
    }
}

/** The holes a strip of film is pulled by. They say what it is before anybody reads a word. */
private fun DrawScope.holes(film: ColorTokens) {
    val hole = Size(HOLE_WIDTH.dp.toPx(), HOLE_HEIGHT.dp.toPx())
    val step = HOLE_STEP.dp.toPx()
    val inset = (RIM.dp.toPx() - hole.height) / HALF
    val round = CornerRadius(hole.height / ROUND)
    var x = step / HALF
    while (x < size.width) {
        drawRoundRect(film.surface3, Offset(x, inset), hole, round)
        drawRoundRect(film.surface3, Offset(x, size.height - inset - hole.height), hole, round)
        x += step
    }
}

private const val NONE = 0
private const val HALF = 2
private const val ROUND = 3
private const val PLACE_WIDTH = 68
private const val PLACE_HEIGHT = 50
private const val RIM = 14
private const val HOLE_WIDTH = 9
private const val HOLE_HEIGHT = 6
private const val HOLE_STEP = 20
