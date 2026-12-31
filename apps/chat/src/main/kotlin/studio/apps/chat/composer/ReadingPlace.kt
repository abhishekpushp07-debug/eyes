package studio.apps.chat.composer

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import kotlin.math.roundToInt

private const val BEGINNING = 0f

/**
 * Where he is in words that are too long for their field. It is a share of the way and no number of pixels, for a turned
 * phone has a shorter way. When all of them stand there for a while, he is still where he was once they no longer do.
 * Words he does not [read] stay at their end.
 */
@Composable
internal fun rememberPlace(read: Boolean): ScrollState {
    val place = rememberScrollState()
    if (!read) return place
    val share = rememberSaveable { mutableFloatStateOf(BEGINNING) }
    LaunchedEffect(place, share) {
        var way = Int.MAX_VALUE // Nobody has measured it yet.
        var stands = place.value
        snapshotFlow { place.value to place.maxValue }.collect { (now, measured) ->
            if (measured != way) {
                way = measured
                place.dispatchRawDelta((share.floatValue * way).roundToInt() - place.value.toFloat())
                stands = place.value
            } else if (now != stands) {
                stands = now
                share.floatValue = now / way.toFloat()
            }
        }
    }
    return place
}
