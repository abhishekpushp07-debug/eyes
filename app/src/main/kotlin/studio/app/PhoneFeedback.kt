package studio.app

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import studio.app.cues.deliveryFor
import studio.engine.session.TitleSession
import studio.platform.device.deviceTierName
import studio.script.model.ir.OpContext
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import studio.ui.kit.tokens.HapticSpec

internal val LocalTitleFeedback = staticCompositionLocalOf<Feedback?> { null }

@Composable
internal fun PhoneFeedback(
    host: RootHost,
    content: @Composable () -> Unit,
) {
    val activity = LocalActivity.current as? ComponentActivity ?: return content()
    val route by host.state.collectAsState()
    val loaded by host.startup.collectAsState()
    val settings by host.settingsVisible.collectAsState()
    val session = (route as? RootState.InTitle)?.session
    val eligible = activity.allowsFeedback(loaded != null, session != null) { settings }
    val player =
        if (eligible) {
            rememberFeedback(host, activity, session)
        } else {
            null
        }
    val preferences by host.preferences.collectAsState()
    val forced by host.forcedTier.collectAsState()
    val level =
        when {
            host.graph.recovery.rendering.lowQuality -> DeviceTier.LOW
            loaded == null -> startupTier(activity)
            else -> DeviceTier.entries.find { it.name == forced } ?: preferences.tier
        }
    ProvideFeedback(level, player, hapticAction(preferences, player), content)
}

private inline fun ComponentActivity.allowsFeedback(
    loaded: Boolean,
    inTitle: Boolean,
    settingsVisible: () -> Boolean,
): Boolean {
    val demo = BuildConfig.BUILD_TYPE == "benchmark" && intent.getBooleanExtra("studio.effects.enabled", false)
    return loaded && (inTitle || settingsVisible() || BuildConfig.DEBUG || demo)
}

@Composable
private fun rememberFeedback(
    host: RootHost,
    activity: ComponentActivity,
    session: TitleSession?,
): Feedback? {
    val cues =
        if (session == null) {
            remember { TitleCues() }
        } else {
            val result =
                key(session) {
                    produceState<TitleCues?>(null) {
                        val io = host.graph.dispatchers.io
                        // Android makes the cache folder as soon as somebody asks for its name.
                        val evening = withContext(io) { SoundFolder(activity.applicationContext.cacheDir) }
                        evening.during(io) { value = loadTitleCues(host, session, evening) }
                    }
                }
            result.value ?: return null
        }
    val feedback = remember(host, session, cues) { Feedback(host, activity, cues) }
    BindFeedback(host, activity, session, feedback)
    return feedback
}

private fun hapticAction(
    preferences: PhonePreferences,
    player: Feedback?,
): ((HapticSpec) -> Unit)? =
    when {
        !preferences.haptics -> { _ -> }
        player != null -> player::play
        else -> null
    }

@Composable
private fun startupTier(activity: ComponentActivity): DeviceTier {
    val view = LocalView.current
    return remember(activity) {
        val manager = activity.getSystemService(ActivityManager::class.java) ?: return@remember DeviceTier.LOW
        DeviceTier.valueOf(deviceTierName(manager, view.display?.refreshRate ?: UNKNOWN_RATE))
    }
}

@Composable
private fun ProvideFeedback(
    level: DeviceTier,
    player: Feedback?,
    play: ((HapticSpec) -> Unit)?,
    content: @Composable () -> Unit,
) {
    val layer = Modifier.fillMaxSize()
    val target =
        if (player == null) {
            layer
        } else {
            layer.pointerInput(player) {
                try {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            player.touch.touch(event.changes.any { it.pressed })
                        }
                    }
                } finally {
                    player.touch.touch(false)
                }
            }
        }
    CompositionLocalProvider(
        LocalDeviceTier provides level,
        LocalHapticPlayer provides play,
        LocalTitleFeedback provides player,
    ) {
        Box(target) { content() }
    }
}

private const val UNKNOWN_RATE = 0f

@Composable
private fun BindFeedback(
    host: RootHost,
    activity: ComponentActivity,
    session: TitleSession?,
    player: Feedback,
) {
    FeedbackLifecycle(player, activity)
    LaunchedEffect(player) {
        launch { withContext(host.graph.dispatchers.io) { player.audio.preload() } }
        launch { player.render() }
        launch { host.previews.collect { (id, gain) -> player.audio.cue(id, gain) } }
        launch {
            host.graph.settings.state.collect {
                player.settings = it
                player.audio.update(it)
                player.refresh()
            }
        }
        if (session == null) {
            host.tension.reset()
        } else {
            launch { player.follow(host, session) }
            launch {
                val audio = activity.getSystemService(AudioManager::class.java)
                session.cues.collect { cue ->
                    val state = session.state.value
                    if (visibleForCue(state.status, state.director.mode, cue.id)) {
                        player.router.live(
                            player.tone(cue.id, (cue.context as? OpContext.InThread)?.id?.value),
                            state.director.focus == cue.context,
                            deliveryFor(cue.id) { audio?.ringerMode },
                            player.cues.notices?.resolve(cue, state),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackLifecycle(
    player: Feedback,
    activity: ComponentActivity,
) {
    DisposableEffect(player, activity) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME || event == Lifecycle.Event.ON_PAUSE) {
                    player.visible = event == Lifecycle.Event.ON_RESUME
                    player.refresh()
                }
            }
        val manager = activity.getSystemService(AudioManager::class.java)
        val outputs =
            manager?.let {
                HeadphoneMonitor(it) {
                    player.audio.headphones()
                    player.wake.trySend(Unit)
                }
            }
        val unplug =
            object : BroadcastReceiver() {
                override fun onReceive(
                    context: Context,
                    intent: Intent,
                ) {
                    if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                        outputs?.routes?.unplugged()
                        player.audio.unplug()
                    }
                }
            }
        player.touch.bind(activity.lifecycle)
        activity.lifecycle.addObserver(observer)
        activity.registerReceiver(unplug, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        onDispose {
            outputs?.close()
            activity.unregisterReceiver(unplug)
            activity.lifecycle.removeObserver(observer)
            player.close()
        }
    }
}
