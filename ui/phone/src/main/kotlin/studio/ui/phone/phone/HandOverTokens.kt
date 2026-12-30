package studio.ui.phone.phone

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.unit.dp

/** The five moments of a change of phone, each until its place on the full timeline. The last one waits for the player. */
internal enum class HandOverMoment(
    val untilMs: Long,
) {
    SLEEP(240),
    LOWER(900),
    DARK(1_500),
    RAISE(HandOverTokens.WHOLE_MS),
    HELD(Long.MAX_VALUE),
}

/** Every movement of the picture on the full timeline. */
internal enum class HandOverPart(
    val fromMs: Long,
    val toMs: Long,
    val easing: Easing,
) {
    ASLEEP(0, 240, LinearEasing),
    AWAY(60, 560, FastOutSlowInEasing),
    FALLEN(360, 880, CubicBezierEasing(0.7f, 0f, 0.84f, 0f)),
    HOUR(820, 940, LinearEasing),
    TURNED(1_020, 1_460, FastOutSlowInEasing),
    RISEN(1_500, 2_040, CubicBezierEasing(0.16f, 1f, 0.3f, 1f)),
    NEAR(1_980, HandOverTokens.WHOLE_MS, FastOutSlowInEasing),
    LIT(1_900, 2_340, LinearEasing),
}

internal object HandOverTokens {
    const val WHOLE_MS = 2_400L
    const val BRIEF_MS = 1_200L

    /** After two changes in one sitting the player knows what a dark screen means. */
    const val TOLD_IN_FULL = 2

    /** One hiccup slows the picture down instead of tearing a piece out of it. */
    const val LONGEST_FRAME_MS = 50L

    /** A phone held at arm's length, and how it lies while it leaves the picture. Height and width are parts of the screen. */
    const val AWAY_SCALE = 0.84f
    const val DROP = 1.02f
    const val ASIDE = 0.10f
    const val PITCH = 16f
    const val ROLL = 5f
    const val CAMERA = 14f

    /** The case around the glass, from the screen outwards. */
    val corner = 40.dp
    val bezel = 5.dp
    val case = 15.dp
    val line = 1.dp
    val edge = 3.dp
    val keyHeight = 64.dp
    val keyDepth = 3.dp
    const val KEY_TOP = 0.24f
    const val LIGHT = 0.35f
    const val SHADE = 0.45f
    const val EDGE_LIGHT = 0.6f

    /** Light that is still in the screen when it has just gone out, and the room mirrored in dark glass. */
    const val AFTERGLOW = 0.5f
    const val SHEEN = 0.07f
    const val SHEEN_END = 0.55f
}
