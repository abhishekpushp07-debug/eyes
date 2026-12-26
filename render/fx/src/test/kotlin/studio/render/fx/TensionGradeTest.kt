package studio.render.fx

import android.os.Looper
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.ComposeView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.render.fx.grade.GradeParams
import studio.render.fx.grade.TensionGrade
import studio.ui.kit.effects.DeviceTier
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TensionGradeTest {
    @Test
    fun gradientOnApi31AndBoundedUniforms() {
        val registry = FxRegistry(ShaderCache({ error("unused") }, {}))
        val old = Conditions(OLD, DeviceTier.HIGH, ALL, false)
        assertEquals(Form.FALLBACK, registry.form(Effects.GRADE, old))
        assertEquals(Form.FULL, registry.form(Effects.GRADE, old.copy(api = SHADER_API)))
        checkUniforms(ZERO, ZERO, ZERO)
        checkUniforms(START, ZERO, ZERO)
        checkUniforms(MIDPOINT, HALF_EDGE, HALF_GRAIN)
        checkUniforms(PEAK, EDGE, GRAIN)
        checkUniforms(Float.NaN, ZERO, ZERO)
        assertTrue(TensionGrade.PERIOD_MS * MAX_FPS >= SECOND_MS)
    }

    @Test
    fun mountedGrainHonorsTheFrameLimitAndStopsWhenTheBudgetDrops() {
        val full = Conditions(SHADER_API, DeviceTier.HIGH, ALL, false)
        val (running, restricted, resumed) = full.grainFrameTimes(full.copy(allowance = ALL.dec()))
        assertTrue(restricted.isEmpty())
        for (times in listOf(running, resumed)) {
            assertTrue(times.size in TWO..MAX_FPS, "Grain timestamps: $times")
            for ((first, second) in times.zipWithNext()) {
                assertTrue((second - first) * MAX_FPS >= SECOND_MS, "Grain timestamps: $times")
            }
        }
    }

    private fun checkUniforms(
        level: Float,
        edge: Float,
        grain: Float,
    ) {
        assertEquals(edge, TensionGrade.darkness(level), ERROR)
        assertEquals(grain, TensionGrade.grain(level, true), ERROR)
        assertEquals(ZERO, TensionGrade.grain(level, false))
    }

    private companion object {
        const val OLD = 31
        const val ALL = 4
        const val MAX_FPS = 24
        const val TWO = 2
        const val ERROR = 0.000001f
        const val ZERO = 0f
        const val START = 0.2f
        const val MIDPOINT = 0.6f
        const val PEAK = 1f
        const val EDGE = 0.38f
        const val HALF_EDGE = 0.19f
        const val GRAIN = 0.04f
        const val HALF_GRAIN = 0.02f
    }
}

/** Retain one composition while the policy changes and then recovers. */
internal fun Conditions.grainFrameTimes(restricted: Conditions): List<List<Long>> =
    Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
        val effects = registry(owner.get().assets)
        val conditions = mutableStateOf(this)
        val params = GradeParams({ FULL_TENSION })
        val clock = BroadcastFrameClock()
        val scope = CoroutineScope(Dispatchers.Main.immediate + clock)
        val recomposer = Recomposer(scope.coroutineContext)
        val view = ComposeView(owner.get())
        try {
            view.setParentCompositionContext(recomposer)
            owner.get().setContentView(view)
            scope.launch(start = CoroutineStart.UNDISPATCHED) { recomposer.runRecomposeAndApplyChanges() }
            view.setContent { Box(effects.modifier(Effects.GRADE, params, conditions.value)) }
            val samples =
                listOf(this, restricted, this).map { mode ->
                    assertEquals(Form.FULL, effects.form(Effects.GRADE, mode))
                    conditions.value = mode
                    clock.advance(SETTLE_MS)
                    clock.timerWrites()
                }
            val repeated = samples.first().filterValues { it.size > ONCE }
            assertEquals(ONCE, repeated.size, "Expected one grain timer, saw timestamps ${samples.first().values}")
            val timer = repeated.keys.single()
            samples.map { sample ->
                val timers = sample.filter { (state, times) -> state === timer || times.size > ONCE }
                if (timers.isEmpty()) emptyList() else timers.values.single()
            }
        } finally {
            view.disposeComposition()
            recomposer.cancel()
            scope.cancel()
        }
    }

/** Main runs delayed ticks. The frame clock applies policy changes to the same composition. */
private fun BroadcastFrameClock.advance(durationMs: Long) {
    val main = shadowOf(Looper.getMainLooper())
    val step = Duration.ofMillis(STEP_MS)
    repeat((durationMs / STEP_MS).toInt()) {
        Snapshot.sendApplyNotifications()
        main.idleFor(step)
        sendFrame(Duration.ofMillis(SystemClock.uptimeMillis()).toNanos())
        main.idle()
    }
}

/** Only the mounted grade changes an integer repeatedly on this otherwise empty screen. */
private fun BroadcastFrameClock.timerWrites(): Map<MutableIntState, List<Long>> {
    val writes = mutableMapOf<MutableIntState, MutableList<Long>>()
    val observer =
        Snapshot.registerGlobalWriteObserver { state ->
            if (state is MutableIntState) {
                writes.getOrPut(state) { mutableListOf() }.add(SystemClock.uptimeMillis())
            }
        }
    try {
        advance(SECOND_MS)
    } finally {
        observer.dispose()
    }
    return writes
}

private const val FULL_TENSION = 1f
private const val ONCE = 1
private const val STEP_MS = 2L
private const val SETTLE_MS = 100L
private const val SECOND_MS = 1_000L
