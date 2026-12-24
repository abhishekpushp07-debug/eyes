// Fixed device sizes, motion samples and neutral fixtures. Story text stays outside the screenshots.
@file:Suppress("MagicNumber")

package studio.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.phone.lock.EndingStage
import studio.ui.phone.lock.EndingTiming
import studio.ui.phone.lock.EpisodeEnding
import studio.ui.phone.lock.SleepWake
import studio.ui.phone.lock.endingSurface
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.NoticeTheme
import studio.ui.phone.notify.rememberNoticeTheme
import studio.ui.phone.shell.PhoneTitle
import studio.ui.phone.shell.WallpaperLayer
import studio.ui.phone.shell.WallpaperPalette
import studio.ui.phone.shell.wallpaper

private val fixture = NoticeProgram(emptyList(), true)
internal val arrivalTitle = fixture.title

internal fun arrivalTime(minute: Long): StoryInstant =
    StoryInstant(fixture.episode.header.date, StoryClock(minute.toInt()))

internal val sleepSample = SleepWake(false)
internal val finalArrival = Arrival(9L, Unit, "Messages", "Someone is still here.")
internal val endingTiming = EndingTiming(0L, sleepSample.sleepMs, sleepSample.arrivalMs)

@Composable
internal fun arrivalTheme() =
    rememberNoticeTheme(PhoneTitle(arrivalTitle)) {
        val colors = Studio.colors
        val palette = WallpaperPalette(colors.accent, colors.surface3, Color.Transparent, 0.dp)
        wallpaper({ null }, palette, WallpaperLayer.Locked)
    }

@Composable
internal fun arrivalEnding(
    stage: EndingStage,
    theme: NoticeTheme,
) {
    val state = EpisodeEnding(finalArrival, endingTiming, stage)
    endingSurface(state, theme.ending, "1 · After hours · Continue", { overConversation {} }) {}
}

@Composable
internal fun overConversation(overlay: @Composable () -> Unit) {
    val colors = Studio.colors
    Box(
        Modifier.fillMaxSize().background(colors.surface0).padding(horizontal = 14.dp, vertical = 40.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.align(Alignment.Center), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val bubble = Modifier.background(colors.bubbleIn, Studio.shapes.bubble).padding(12.dp)
            Text("Are you on your way?", bubble, color = colors.onBubbleIn)
            Text("I left the key on the table.", bubble, color = colors.onBubbleIn)
        }
        overlay()
    }
}
