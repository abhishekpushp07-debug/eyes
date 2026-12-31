package studio.app

import android.content.res.Configuration
import android.os.Bundle
import android.os.Parcel
import android.view.Display
import androidx.compose.ui.semantics.SemanticsNode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDisplayManager
import org.robolectric.shadows.ShadowSystemClock
import studio.engine.director.DirectorMode
import studio.engine.session.SessionStatus
import java.time.Duration

private const val BASE = 1f
private const val LARGE = 1.5f
private const val HALF = 2
private const val CHANGE_FRAMES = 30
private const val SINGLE_HOUR = 1L
private val HOUR = Duration.ofHours(SINGLE_HOUR)

internal open class InterruptionApp : FrameApp() {
    open val ports by lazy { TestGraph(tasks, source()) }

    override fun createGraph() = AppGraph(ports)
}

// The session can already be typing while PlayPhone still displays the loading preview.
internal fun SlicePlayer.awaitOpeningLock() {
    val initial = state.committedInputs
    val unlock = openingLabel()
    advanceUntil("mounted opening lock") {
        check(state.committedInputs == initial)
        hasOpeningLock(state.director.locked, unlock, nodes())
    }
}

internal fun SlicePlayer.openingLabel(): String = title.lexicon["lock.unlock"]?.takeIf { it.isNotBlank() } ?: "Unlock"

internal fun hasOpeningLock(
    locked: Boolean,
    label: String,
    nodes: List<SemanticsNode>,
): Boolean = locked && nodes.any { it.visibleAtCheckpoint() && label in it.labels() && it.action() != null }

internal fun SlicePlayer.disturb(
    event: Disturbance,
    verify: () -> Unit,
) {
    val original = Configuration(activity.resources.configuration)
    when (event) {
        Disturbance.RECREATE -> reopen()
        Disturbance.BACKGROUND_HOUR -> leave()
        else -> change(event)
    }
    resumed(event)
    verify()
    if (event != Disturbance.RECREATE && event != Disturbance.BACKGROUND_HOUR) {
        configure(original, event)
        resumed(event)
        verify()
    }
}

private fun SlicePlayer.resumed(event: Disturbance) {
    advanceUntil("resume $event") {
        host.state.value is RootState.InTitle && host.title.value != null && state.status == SessionStatus.PLAYING &&
            state.director.mode != DirectorMode.PAUSED
    }
    settle(CHANGE_FRAMES)
}

/**
 * Simulate losing the reader and application after the normal OS save barrier. Only storage and the test clock survive, and
 * what the system [kept] of the activity. Whoever swipes the app away and comes back after [away] has the disc alone.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun SlicePlayer.reopen(
    kept: Boolean = true,
    away: Duration = Duration.ZERO,
) {
    val initial = RuntimeEnvironment.getApplication() as InterruptionApp
    val graph = host.graph
    val previous = session
    val saved = Bundle()
    owner.pause().saveInstanceState(saved).stop()
    advanceUntil("pause before recreation") { state.director.mode == DirectorMode.PAUSED }
    settle()
    val restored = saved.parceled()
    host.scope.cancel()
    owner.destroy()
    advanceUntil("discard reader") { previous.state.value.status == SessionStatus.CLOSED }
    val fresh =
        object : StudioApp() {
            override fun createGraph() = AppGraph(initial.ports)
        }
    shadowOf(fresh).callAttach(initial.baseContext)
    fresh.onCreate()
    ShadowSystemClock.advanceBy(away)
    initial.tasks.scheduler.advanceTimeBy(away.toMillis())
    owner = Robolectric.buildActivity(StudioActivity::class.java)
    shadowOf(activity).setApplication(fresh)
    if (kept) owner.setup(restored) else owner.setup()
    check(host.graph !== graph && activity.application === fresh)
    // Without what the system kept the app opens in the library.
    if (!kept) return
    advanceUntil("new session") { host.state.value is RootState.InTitle }
    check(session !== previous)
}

private fun Bundle.parceled(): Bundle {
    val parcel = Parcel.obtain()
    try {
        parcel.writeBundle(this)
        parcel.setDataPosition(START)
        return checkNotNull(parcel.readBundle(StudioActivity::class.java.classLoader))
    } finally {
        parcel.recycle()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun SlicePlayer.leave() {
    owner.pause().stop()
    advanceUntil("pause") { state.director.mode == DirectorMode.PAUSED }
    val reveal = state.director.revealed
    val clock = (RuntimeEnvironment.getApplication() as FrameApp).tasks.scheduler
    ShadowSystemClock.advanceBy(HOUR)
    clock.advanceTimeBy(HOUR.toMillis())
    clock.runCurrent()
    check(state.director.revealed == reveal)
    owner
        .restart()
        .start()
        .resume()
        .visible()
}

private fun SlicePlayer.change(event: Disturbance) {
    val before = Configuration(activity.resources.configuration)
    val config = Configuration(before)
    when (event) {
        Disturbance.ROTATE -> config.rotate()
        Disturbance.HALF_WIDTH -> config.screenWidthDp = before.screenWidthDp / HALF
        Disturbance.FONT_SCALE -> config.fontScale = if (before.fontScale == BASE) LARGE else BASE
        Disturbance.THEME -> config.switchTheme()
        else -> error("No configuration for $event")
    }
    configure(config, event)
    check(activity.resources.configuration != before) { "Configuration unchanged for $event" }
}

private fun SlicePlayer.configure(
    config: Configuration,
    event: Disturbance,
) {
    val size = event == Disturbance.ROTATE || event == Disturbance.HALF_WIDTH
    val width = config.screenWidthDp
    val height = config.screenHeightDp
    if (size) {
        val orientation = if (width > height) "land" else "port"
        ShadowDisplayManager.changeDisplay(Display.DEFAULT_DISPLAY, "w${width}dp-h${height}dp-$orientation-mdpi")
    }
    owner.configurationChange(config).visible()
    if (size) {
        val window = activity.window
        window.setLayout(width, height)
        advanceUntil("window $event") { window.decorView.width == width && window.decorView.height == height }
    }
    val current = activity.resources.configuration
    check(current.fontScale == config.fontScale && current.uiMode == config.uiMode)
}

private fun Configuration.rotate() {
    val width = screenWidthDp
    screenWidthDp = screenHeightDp
    screenHeightDp = width
    orientation =
        if (screenWidthDp > screenHeightDp) Configuration.ORIENTATION_LANDSCAPE else Configuration.ORIENTATION_PORTRAIT
}

private fun Configuration.switchTheme() {
    val dark = Configuration.UI_MODE_NIGHT_YES
    val mode = uiMode and Configuration.UI_MODE_NIGHT_MASK
    val other = if (mode == dark) Configuration.UI_MODE_NIGHT_NO else dark
    uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or other
}

private const val START = 0
