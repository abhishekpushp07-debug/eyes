package studio.app

import android.app.Activity
import android.hardware.SensorManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.director.DirectorMode
import studio.engine.session.SessionState
import studio.platform.device.DeviceTilt
import studio.render.fx.Effects
import studio.render.fx.LocalFxAllowance
import studio.render.fx.depth.LocalTilt
import studio.render.fx.depth.Tilt
import studio.render.fx.fault.Fault
import studio.render.fx.fault.FaultGate
import studio.render.fx.fx
import studio.render.fx.governor.Allowance
import studio.render.fx.governor.Governor
import studio.render.fx.governor.Thermal
import studio.render.fx.grade.GradeParams
import studio.render.fx.watch.FrameTag
import studio.render.fx.watch.FrameWatch
import studio.render.fx.watch.WindowFrames
import studio.ui.kit.Studio
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import studio.ui.kit.effects.LocalGlassAllowed

internal val LocalMetrics = staticCompositionLocalOf<LiveFrames?> { null }

@Stable
internal class LiveFrames(
    tier: DeviceTier,
) {
    val frames = FrameWatch()
    val governor = Governor(tier)
    var level by mutableIntStateOf(governor.allowance.level)
        private set
    var tag by mutableStateOf(FrameTag("startup", null))
        private set
    private var source: WindowFrames? = null
    private var heat = Thermal.NORMAL

    var pressed by mutableStateOf(false)
        private set

    fun touch(down: Boolean) {
        if (pressed == down) return
        pressed = down
        governor.touch(down, SystemClock.uptimeMillis())
    }

    fun attached(activity: Activity) {
        source = WindowFrames(activity.window, frames).also { it.navigate(tag) }
    }

    fun detached() {
        source?.close()
        source = null
        touch(false)
    }

    fun navigate(next: FrameTag) {
        if (tag == next) return
        tag = next
        source?.navigate(next)
        tick(true)
    }

    fun thermal(next: Thermal) {
        heat = next
        tick()
    }

    fun tick(navigation: Boolean = false) {
        val now = SystemClock.uptimeMillis()
        if (governor.update(now, frames.jankRatio(now), heat, navigation)) level = governor.allowance.level
    }
}

private class SensorTilt(
    manager: SensorManager,
) : Tilt {
    private var horizontal by mutableFloatStateOf(NEUTRAL)
    private var vertical by mutableFloatStateOf(NEUTRAL)
    val source =
        DeviceTilt(manager) { x, y ->
            horizontal = x
            vertical = y
        }

    override fun read(): Offset = Offset(horizontal, vertical)

    override fun subscribe(): () -> Unit = source.subscribe()
}

@Composable
internal fun WindowEffects(
    host: RootHost,
    content: @Composable () -> Unit,
) {
    val activity = LocalActivity.current as? ComponentActivity ?: return content()
    val tier = LocalDeviceTier.current
    val metrics = remember(activity, tier) { LiveFrames(tier) }
    val tilt = remember(activity) { activity.getSystemService(SensorManager::class.java)?.let(::SensorTilt) }
    val preferences by host.preferences.collectAsState()
    LaunchedEffect(host) { host.observeMotionScale() }
    var active by remember(
        activity,
    ) { mutableStateOf(activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(activity, metrics) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> {
                        metrics.attached(activity)
                        active = true
                    }

                    Lifecycle.Event.ON_PAUSE -> {
                        active = false
                        metrics.detached()
                    }

                    else -> {
                        return@LifecycleEventObserver
                    }
                }
            }
        activity.lifecycle.addObserver(observer)
        onDispose {
            activity.lifecycle.removeObserver(observer)
            metrics.detached()
        }
    }
    DisposableEffect(tilt, active, preferences.reduceMotion) {
        tilt?.source?.lifecycle(active, preferences.reduceMotion)
        onDispose { tilt?.source?.lifecycle(false, true) }
    }
    if (active) ObserveWindow(host, metrics)
    WithEffects(metrics, tilt, active, content)
}

@Composable
private fun WithEffects(
    metrics: LiveFrames,
    tilt: Tilt?,
    active: Boolean,
    content: @Composable () -> Unit,
) {
    val level = if (active) metrics.level else DISABLED
    CompositionLocalProvider(
        LocalMetrics provides metrics,
        LocalFxAllowance provides level,
        LocalGlassAllowed provides Allowance(level).blur,
        LocalTilt provides tilt,
    ) {
        Box(
            Modifier.fillMaxSize().pointerInput(metrics) {
                try {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            metrics.touch(event.changes.any { it.pressed })
                        }
                    }
                } finally {
                    metrics.touch(false)
                }
            },
        ) { content() }
    }
}

@Composable
private fun ObserveWindow(
    host: RootHost,
    metrics: LiveFrames,
) {
    val activity = LocalActivity.current
    val state by host.state.collectAsState()
    val settings by host.settingsVisible.collectAsState()
    LaunchedEffect(metrics, state, settings) {
        val session = (state as? RootState.InTitle)?.session
        when {
            settings -> {
                metrics.navigate(FrameTag("hub", "settings"))
            }

            session != null -> {
                session.state
                    .map { it.frameTag() }
                    .distinctUntilChanged()
                    .collect(metrics::navigate)
            }

            state is RootState.Booting -> {
                metrics.navigate(FrameTag("boot", null))
            }

            else -> {
                metrics.navigate(FrameTag("hub", null))
            }
        }
    }
    LaunchedEffect(metrics) {
        while (true) {
            delay(SAMPLE_MS)
            metrics.tick()
        }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && activity != null) {
        DisposableEffect(activity, metrics) {
            val power = activity.getSystemService(PowerManager::class.java)
            val thermal = PowerManager.OnThermalStatusChangedListener { metrics.thermal(it.heat()) }
            power?.addThermalStatusListener(thermal)
            onDispose { power?.removeThermalStatusListener(thermal) }
        }
    }
}

private fun SessionState.frameTag(): FrameTag {
    val screen =
        when {
            director.locked -> "lock"
            director.scene != null -> "scene"
            director.focus != null -> "chat"
            else -> "home"
        }
    val surface =
        when {
            director.gate != null -> "gate"
            director.recap != null -> "recap"
            director.ending != null -> "ending"
            else -> null
        }
    return FrameTag(screen, surface)
}

private fun Int.heat() =
    when {
        this >= PowerManager.THERMAL_STATUS_MODERATE -> Thermal.THROTTLED
        this == PowerManager.THERMAL_STATUS_LIGHT -> Thermal.LIGHT
        else -> Thermal.NORMAL
    }

@Composable
internal fun PhoneEffects(
    host: RootHost,
    tension: () -> Float,
    content: @Composable () -> Unit,
) {
    val state by host.state.collectAsState()
    val session = (state as? RootState.InTitle)?.session
    if (session == null || !host.graph.recovery.rendering.effectsEnabled) return content()
    val gate = remember(session) { FaultGate() }
    val reduced = Studio.reduceMotion
    var fault by remember(session, reduced) { mutableStateOf<Fault?>(null) }
    LaunchedEffect(session, reduced) {
        session.cues.collect { cue ->
            if (session.state.value.director.mode != DirectorMode.PAUSED) {
                gate.request(cue.id, SystemClock.elapsedRealtime(), reduced)?.let { fault = it }
            }
        }
    }
    val target = fault?.let { Modifier.fx(it.id, it) } ?: Modifier
    Box(target.fillMaxSize().fx(Effects.GRADE, GradeParams(tension))) { content() }
}

private const val DISABLED = 0
private const val NEUTRAL = 0f
private const val SAMPLE_MS = 500L
