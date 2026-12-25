package studio.app

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.SystemClock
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import studio.app.cues.CueRouter
import studio.app.cues.CueTarget
import studio.app.cues.resolveCue
import studio.engine.director.DirectorMode
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.media.audio.TitleSound
import studio.media.haptics.DeviceHaptics
import studio.media.haptics.Pattern
import studio.media.tension.Band
import studio.platform.Settings
import studio.platform.device.deviceTierName
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import studio.ui.kit.tokens.HapticSpec
import studio.ui.kit.tokens.Haptics
import studio.ui.phone.notify.NotificationHaptics

private fun HapticSpec.pattern() =
    Pattern(
        primitives.map { Pattern.Part(it.primitive.name, it.scale, it.delayMs) },
        fallbackTimingsMs,
        fallbackAmplitudes,
    )

private fun arrivalPattern(id: String): HapticSpec? =
    when (id) {
        "heartbeat" -> Haptics.heartbeat
        "long_soft" -> NotificationHaptics.longSoft
        "pair" -> NotificationHaptics.pair
        "knock" -> NotificationHaptics.knock
        else -> null
    }

internal class Feedback(
    private val host: RootHost,
    context: Context,
    val cues: TitleCues,
) : CueTarget,
    AutoCloseable {
    private val sounds = cues.sounds
    val touch = DeviceHaptics(context, Haptics.heartbeat.pattern())
    val wake = Channel<Unit>(Channel.CONFLATED)
    val audio = TitleSound(context, sounds) { wake.trySend(Unit) }
    val router =
        CueRouter<Pair<Long, Int>>(
            { id, focused ->
                resolveCue(id, focused) ?: id.takeIf { it in sounds.cues }?.let { studio.app.cues.CuePair(it, "soft") }
            },
            this,
            if (BuildConfig.DEBUG) { _ -> android.util.Log.d("Studio", "Unresolved cue") } else null,
        )
    var visible = false
    var settings = Settings()
    private var peakSince: Long? = null

    fun tone(
        id: String,
        thread: String?,
    ): String {
        if (id != "message.elsewhere" || thread == null) return id
        return sounds.contacts[thread] ?: id
    }

    fun refresh() {
        val running = visible && !router.paused
        audio.foreground(running)
        touch.configure(running, settings.haptics, settings.lightHaptics)
        wake.trySend(Unit)
    }

    fun play(spec: HapticSpec) = touch.play(spec.pattern(), spec == Haptics.ring)

    override fun sound(id: String) = audio.cue(id)

    override fun haptic(id: String) {
        if (!cues.heartbeat.allows(id)) return
        val spec =
            when (id) {
                "tick" -> Haptics.tick
                "confirm" -> Haptics.confirm
                "reject" -> Haptics.reject
                "thud" -> Haptics.thud
                "ring" -> Haptics.ring
                "soft" -> Haptics.soft
                else -> arrivalPattern(id) ?: return
            }
        play(spec)
    }

    override fun bed(
        id: String?,
        fadeMs: Int,
    ) {
        audio.bed(id, fadeMs)
        wake.trySend(Unit)
    }

    override fun tension(level: Float) {
        cues.target(host.tension, level)
        wake.trySend(Unit)
    }

    suspend fun render() {
        for (signal in wake) {
            while (visible && currentCoroutineContext().isActive) {
                val moving = host.tension.tick()
                val pulse = updatePulse()
                val playing = audio.tick()
                when {
                    moving -> withFrameNanos { }
                    playing || pulse -> delay(TICK_MS)
                    else -> break
                }
            }
        }
    }

    private fun updatePulse(): Boolean {
        val band = cues.heartbeat.sustained(host.tension.band.value)
        val now = SystemClock.elapsedRealtime()
        peakSince = if (band == Band.PEAK) peakSince ?: now else null
        if (!router.paused && !router.restoring) {
            touch.pulse(band, host.tension.level.floatValue)
            audio.tension(host.tensionGain)
        }
        return peakSince?.let { now - it < HEART_LIMIT } == true && settings.haptics
    }

    override fun close() {
        touch.close()
        wake.close()
        audio.close()
    }

    private companion object {
        const val TICK_MS = 20L
        const val HEART_LIMIT = 20_000L
    }
}

internal fun visibleForCue(
    status: SessionStatus,
    mode: DirectorMode,
    id: String? = null,
): Boolean {
    if (mode == DirectorMode.PAUSED) return false
    return when (status) {
        SessionStatus.PLAYING -> true
        SessionStatus.EPISODE_ENDED -> id == null || id == "episode.end"
        else -> false
    }
}

internal suspend fun Feedback.follow(
    host: RootHost,
    session: TitleSession,
) {
    var playback: Long? = null
    var ambient: String? = null
    var target = SILENCE
    session.state.collect { state ->
        val director = state.director
        val before = router.paused
        router.paused = !visibleForCue(state.status, director.mode)
        if (before != router.paused) refresh()
        if (router.paused) return@collect
        if (state.status == SessionStatus.EPISODE_ENDED) {
            // End the bed and pulse immediately. Leave the live channel open for the final lock.
            host.tension.reset()
            router.bed(null, CUT)
            wake.trySend(Unit)
            playback = null
            return@collect
        }
        val now = director.tension?.level?.toFloat() ?: SILENCE
        if (playback != state.playback) {
            playback = state.playback
            host.tension.reset(now)
            target = now
            ambient = null
            router.bed(null, CUT)
            wake.trySend(Unit)
        }
        if (target != now) {
            target = now
            router.tension(now)
        }
        val next = director.ambient?.id
        if (next != ambient) {
            ambient = next
            if (next == "none") router.bed(null, CUT) else router.bed(next, CROSSFADE)
        }
    }
}

private const val CROSSFADE = 1500

private const val SILENCE = 0f
private const val CUT = 0
