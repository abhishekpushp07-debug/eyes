package studio.ui.testkit

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalTextLayoutAudit
import java.io.File

/** Android owns the font scale in ShotConfig. Leave the in-app multiplier at its default. */
public fun Shot.matrix(
    name: String,
    themes: List<Boolean> = listOf(true, false),
    scales: List<Float> = listOf(STANDARD, ShotConfig.LARGE_FONT),
    devices: List<ShotConfig> = listOf(ShotConfig.PhoneTall),
    content: @Composable () -> Unit,
): List<File> {
    require(themes.isNotEmpty() && scales.isNotEmpty() && devices.isNotEmpty())
    val configs =
        themes.flatMap { dark ->
            scales.flatMap { scale ->
                devices.map { it.copy(dark = dark, fontScale = scale) }
            }
        }
    require(configs.distinct().size == configs.size) { "Duplicate screenshot configuration" }
    return configs.map { config ->
        captureFile(name, config, audit = true) {
            CompositionLocalProvider(LocalTextLayoutAudit provides ::checkTextLayout) {
                StudioTheme(dark = config.dark, content = content)
            }
        }
    }
}

/** Sample the actual Compose spec at an absolute time, without waiting for a frame callback. */
@Immutable
public class ShotClock internal constructor(
    public val timeMs: Long,
) {
    public fun progress(spec: FiniteAnimationSpec<Float>): Float {
        val animation = TargetBasedAnimation(spec, Float.VectorConverter, START, END)
        return animation.getValueFromNanos(timeMs * NANOS_PER_MS)
    }
}

public fun Shot.frames(
    name: String,
    times: List<Long>,
    config: ShotConfig = ShotConfig.PhoneTall,
    reduceMotion: Boolean = false,
    content: @Composable (ShotClock) -> Unit,
): List<File> =
    clocks(times).map { clock ->
        captureFile("$name-t${clock.timeMs}ms", config) {
            StudioTheme(dark = config.dark, reduceMotion = reduceMotion) { content(clock) }
        }
    }

/** Stack isolated frames in time order, with each transform clipped to its own viewport. */
public fun Shot.frameStrip(
    name: String,
    times: List<Long>,
    config: ShotConfig,
    reduceMotion: Boolean,
    content: @Composable (ShotClock) -> Unit,
): File {
    val frames = clocks(times)
    val strip = config.copy(heightDp = Math.multiplyExact(config.heightDp, frames.size))
    return captureFile(name, strip) {
        StudioTheme(dark = config.dark, reduceMotion = reduceMotion) {
            Column {
                for (clock in frames) {
                    Box(Modifier.size(config.widthDp.dp, config.heightDp.dp).clipToBounds()) {
                        content(clock)
                    }
                }
            }
        }
    }
}

private fun clocks(times: List<Long>): List<ShotClock> {
    require(times.isNotEmpty() && times.distinct().size == times.size)
    require(times.all { it in ZERO..(Long.MAX_VALUE / NANOS_PER_MS) })
    return times.map(::ShotClock)
}

private const val STANDARD = 1f
private const val START = 0f
private const val END = 1f
private const val ZERO = 0L
private const val NANOS_PER_MS = 1_000_000L
