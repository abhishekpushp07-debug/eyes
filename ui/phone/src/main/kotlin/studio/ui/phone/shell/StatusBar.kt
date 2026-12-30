package studio.ui.phone.shell

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import studio.kernel.StoryInstant
import studio.ui.kit.Studio
import studio.ui.phone.clock.LocalStretch
import studio.ui.phone.clock.MinuteRing
import studio.ui.phone.clock.stretch
import studio.ui.phone.plugin.ImageServices

internal data class StatusProfile(
    val carrier: String,
    val charge: Int,
    val episodeStart: StoryInstant?,
) {
    fun chargeAt(time: StoryInstant?): Int {
        val initial = charge.coerceIn(RESERVE, FULL)
        if (time == null || episodeStart == null) return initial
        val elapsed = (time - episodeStart).coerceAtLeast(START)
        return (initial - elapsed / HALF_HOUR).coerceAtLeast(RESERVE.toLong()).toInt()
    }
}

@Composable
internal fun installedStatus(
    installation: PhoneInstallation,
    now: State<StoryInstant?>,
    pull: ShadePull?,
    images: () -> ImageServices?,
) {
    val phone = installation.title.manifest.phone
    val profile = remember(phone) { StatusProfile(phone.carrier, phone.battery, installation.start) }
    val style = Studio.type.meta.copy(color = Studio.colors.onSurfaceHigh)
    val label = installation.title.lexicon["notice.notifications"] ?: "Notifications"
    val stretch = installation.owner.stretch()
    CompositionLocalProvider(LocalStretch provides stretch.value) {
        statusBar(now, profile, style, pull?.openHandle(label, LocalAlertAccess.current) ?: Modifier) {
            // The bar inside the shade is a picture of this one and has no buttons.
            if (pull != null) installation.tools.button?.let { smallButton(it) }
            titleIndicators(installation, images)
        }
    }
}

/** 48 dp for a finger in a bar that is not as high. It stands over both edges of the bar, so nothing moves for it. */
@Composable
internal fun smallButton(button: @Composable () -> Unit) {
    val place =
        Modifier.layout { measurable, _ ->
            val side = BUTTON_DP.dp.roundToPx()
            val content = measurable.measure(Constraints.fixed(side, side))
            layout(side, FLAT) { content.place(FLAT, -side / HALVES) }
        }
    Box(place, Alignment.Center) { button() }
}

private const val HALF_HOUR = 30L
private const val START = 0L
private const val RESERVE = 5
private const val FULL = 100
private const val SINGLE_LINE = 1
private const val CARRIER_WEIGHT = 1f
private const val GUTTER_DP = 8
private const val BUTTON_DP = 48
private const val FLAT = 0
private const val HALVES = 2
private const val SEPARATION_DP = 4
private val gutter = GUTTER_DP.dp
private val separation = SEPARATION_DP.dp

/** Supply interpolated story minutes during waits. This composable never observes message state. */
@Composable
internal fun statusBar(
    time: State<StoryInstant?>,
    profile: StatusProfile,
    style: TextStyle,
    drag: (Float) -> Unit,
    indicators: @Composable RowScope.() -> Unit,
) {
    val onDrag by rememberUpdatedState(drag)
    val gestures =
        Modifier.pointerInput(Unit) {
            detectVerticalDragGestures { change, delta ->
                change.consume()
                onDrag(delta)
            }
        }
    statusBar(time, profile, style, gestures, indicators)
}

@Composable
internal fun statusBar(
    time: State<StoryInstant?>,
    profile: StatusProfile,
    style: TextStyle,
    gestures: Modifier,
    indicators: @Composable RowScope.() -> Unit,
) {
    val minute = time.value
    val clock = remember(minute) { minute?.clock?.format() }
    val battery = remember(minute, profile) { profile.chargeAt(minute).toString() + "%" }
    Row(
        Modifier
            .fillMaxWidth()
            .then(gestures)
            .padding(horizontal = gutter, vertical = separation),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(separation),
    ) {
        if (clock != null) MinuteRing(LocalStretch.current) { BasicText(clock, style = style, maxLines = SINGLE_LINE) }
        BasicText(
            profile.carrier,
            Modifier.weight(CARRIER_WEIGHT),
            style = style,
            maxLines = SINGLE_LINE,
            overflow = TextOverflow.Ellipsis,
        )
        questionIndicator()
        indicators()
        connectionGlyphs(style.color.takeOrElse { Color.Black })
        BasicText(battery, style = style, maxLines = SINGLE_LINE)
    }
}

private const val RADIO_WIDTH = 32
private const val RADIO_HEIGHT = 14
private const val BARS = 4
private const val STEP = 3f
private const val STROKE = 2f
private const val WIFI_X = 23f
private const val BOTTOM = 13f
private const val ARC_START = 225f
private const val ARC_SWEEP = 90f
private const val RINGS = 3

@Composable
private fun connectionGlyphs(ink: Color) {
    Canvas(Modifier.size(RADIO_WIDTH.dp, RADIO_HEIGHT.dp)) {
        val scale = size.height / RADIO_HEIGHT
        val width = STROKE * scale
        val baseline = BOTTOM * scale
        repeat(BARS) { bar ->
            val height = bar.inc() * STEP * scale
            drawRect(ink, Offset(bar * STEP * scale, baseline - height), Size(width, height))
        }
        val center = Offset(WIFI_X * scale, baseline)
        repeat(RINGS) { ring ->
            val radius = (ring.inc() * STEP + STROKE) * scale
            val diameter = radius + radius
            drawArc(
                ink,
                ARC_START,
                ARC_SWEEP,
                false,
                center - Offset(radius, radius),
                Size(diameter, diameter),
                style = Stroke(width),
            )
        }
        drawCircle(ink, scale, center)
    }
}
