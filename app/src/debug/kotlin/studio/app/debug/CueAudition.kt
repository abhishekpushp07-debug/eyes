package studio.app.debug

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.Haptics
import studio.ui.kit.tokens.Sounds

@Composable
internal fun CueAudition(
    play: (String) -> Unit,
    close: () -> Unit,
) {
    val haptic = LocalHapticPlayer.current
    val entries = remember(play, haptic) { samples(play, haptic) }
    var running by remember { mutableStateOf(false) }
    var current by remember { mutableStateOf("Select a sample") }
    BackHandler { close() }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        entries.forEach { entry ->
            current = entry.first
            entry.second()
            delay(INTERVAL_MS)
        }
        running = false
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(Studio.colors.surface0)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(Studio.dimens.space16),
    ) {
        Text("Sounds and touch", style = Studio.type.header)
        Text(current)
        CompositionLocalProvider(LocalHapticPlayer provides { _ -> }) {
            QuietButton(if (running) "Stop" else "Play all", { running = !running })
            QuietButton("Close", close)
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for ((name, sample) in entries) {
                    QuietButton(name, {
                        running = false
                        current = name
                        sample()
                    })
                }
            }
        }
    }
}

private fun samples(
    play: (String) -> Unit,
    haptic: ((studio.ui.kit.tokens.HapticSpec) -> Unit)?,
): List<Pair<String, () -> Unit>> =
    buildList {
        for (id in Sounds.all) add(id to { play(id) })
        with(Haptics) {
            val touch =
                mapOf(
                    "Tick" to tick,
                    "Soft" to soft,
                    "Confirm" to confirm,
                    "Reject" to reject,
                    "Thud" to thud,
                    "Heartbeat" to heartbeat,
                    "Ring" to ring,
                )
            for ((name, spec) in touch) add(name to { haptic?.invoke(spec) })
        }
    }

private const val INTERVAL_MS = 1_300L
