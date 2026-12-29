package studio.app.debug

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import studio.app.LocalMetrics
import studio.app.RootHost
import studio.app.RootState
import studio.app.playtest.rememberPlaytest
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier

@Composable
internal fun DebugMenu(
    host: RootHost,
    content: @Composable () -> Unit,
) {
    val activity = LocalActivity.current
    val launch = remember(activity) { DebugIntents.from(activity?.intent) }
    val state by host.state.collectAsState()
    val active = (state as? RootState.InTitle)?.session
    val export = rememberPlaytest({ active }, host.graph.clock::monotonicMs)
    val menu = remember(host, export) { Tools(launch, export) }
    LaunchedEffect(host) {
        host.startup.filterNotNull().first()
        launch.title?.let(host::open)
    }
    LaunchedEffect(active) {
        menu.live = null
        menu.preview = null
    }
    val inspect = menu.visible || menu.play
    LaunchedEffect(active, inspect) {
        if (active != null && inspect && menu.live == null) {
            menu.live = withContext(host.graph.dispatchers.io) { host.startProbe() }
        }
    }
    LaunchedEffect(active, menu.play, menu.live) {
        val live = menu.live
        if (active != null && live != null && menu.play) menu.run(host, active, live)
    }
    Box(Modifier.fillMaxSize().developerGesture { menu.visible = true }) {
        PlainMode(host, content)
        StudioTheme { DebugPanels(host, active, menu) }
    }
}

@Composable
private fun DebugPanels(
    host: RootHost,
    active: TitleSession?,
    menu: Tools,
) {
    if (menu.visible && !menu.cues) Panel(host, active, menu)
    if (menu.frames) FrameTime()
    if (menu.cues) {
        CueAudition(host::previewCue) { menu.cues = false }
    }
}

private class Tools(
    private val launch: DebugIntents,
    val export: () -> Unit,
) {
    var visible by mutableStateOf(launch.menu)
    var frames by mutableStateOf(false)
    var cues by mutableStateOf(false)
    var tier by mutableStateOf<DeviceTier?>(null)
    var policy by mutableStateOf(launch.policy)
    var seed by mutableLongStateOf(launch.seed)
    var play by mutableStateOf(launch.play)
    var carry by mutableStateOf(CarryPreset.DEFAULT)
    var live by mutableStateOf<WorldProbe?>(null)
    var preview by mutableStateOf<WorldProbe?>(null)
    var report by mutableStateOf("")

    suspend fun run(
        host: RootHost,
        session: TitleSession,
        model: WorldProbe,
    ) {
        try {
            report =
                withContext(host.graph.dispatchers.default) {
                    val status = model.play(session, policy, seed, launch.stop, ::killAt)
                    model.log(session)
                    "Robot · $status"
                }
        } finally {
            session.setAutoSend(host.preferences.value.autoSend)
            play = false
        }
    }
}

@Composable
private fun Panel(
    host: RootHost,
    session: TitleSession?,
    menu: Tools,
) {
    BackHandler { menu.visible = false }
    Column(
        Modifier
            .fillMaxSize()
            .background(Studio.colors.surface0)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(Studio.dimens.space16),
    ) {
        Text("Studio tools", style = Studio.type.header)
        QuietButton("Close", { menu.visible = false })
        QuietButton("Frame time · ${menu.frames}", { menu.frames = !menu.frames })
        QuietButton("Sounds and touch", { menu.cues = true })
        QuietButton("Device · ${menu.tier?.name ?: "Auto"} (${LocalDeviceTier.current})", {
            menu.tier = menu.tier?.let { DeviceTier.entries.getOrNull(it.ordinal.inc()) }
                ?: if (menu.tier == null) DeviceTier.LOW else null
            host.forceTier(menu.tier?.name)
        })
        QuietButton("Trim memory", { host.onTrim() })
        QuietButton("Export playtest log", menu.export)
        HapticAudition(host)
        if (session == null) {
            Text("Open a title for episode controls.")
        } else {
            QuietButton("Instant pace", { session.intent(Intent.SetPace(Pace.INSTANT)) })
            QuietButton("Policy · ${menu.policy}", { menu.policy = RobotPolicy.entries.next(menu.policy) })
            QuietButton("Seed · ${menu.seed}", { menu.seed++ })
            QuietButton(if (menu.play) "Stop robot" else "Play with robot", { menu.play = !menu.play })
            QuietButton("Print world hash and revealed sequence", { menu.live?.log(session) })
            Text(menu.report)
            Episodes(host, menu)
            val model = menu.preview ?: menu.live
            if (model != null && !menu.play) Text(model.dump(), style = Studio.type.mono)
        }
    }
}

@Composable
private fun Episodes(
    host: RootHost,
    menu: Tools,
) {
    val title by host.title.collectAsState()
    var selected by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(selected, menu.carry, menu.seed) {
        menu.preview =
            selected?.let { n ->
                withContext(host.graph.dispatchers.io) { host.preview(n, menu.carry, menu.seed) }
            }
    }
    Text("Episode preview · separate from your save")
    QuietButton("Carry · ${menu.carry}", { menu.carry = CarryPreset.entries.next(menu.carry) })
    for (episode in title
        ?.manifest
        ?.seasons
        ?.firstOrNull()
        ?.episodes
        .orEmpty()) {
        QuietButton("Jump to episode ${episode.number}", { selected = episode.number })
    }
    val preview = menu.preview
    if (preview != null) {
        QuietButton("Step preview", {
            preview.next(menu.policy, menu.seed)?.let {
                if (preview.accept(it)) menu.preview = WorldProbe(preview.pack, preview.step)
            }
        })
        QuietButton("Return to live session", { selected = null })
    }
}

private fun <T> List<T>.next(current: T): T = get(indexOf(current).inc() % size)

private fun Modifier.developerGesture(open: () -> Unit): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            var pointers = awaitPointerEvent(PointerEventPass.Initial).changes.count { it.pressed }
            while (pointers in FIRST until THREE) {
                pointers = awaitPointerEvent(PointerEventPass.Initial).changes.count { it.pressed }
            }
            if (pointers >= THREE) {
                val lifted =
                    withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        while (awaitPointerEvent(PointerEventPass.Initial).changes.count { it.pressed } >= THREE) {
                            // All fingers must remain down for the platform's long press interval.
                        }
                        true
                    }
                if (lifted == null) open()
            }
        }
    }

@Composable
private fun FrameTime() {
    val metrics = LocalMetrics.current ?: return
    val tag = metrics.tag
    var reading by remember(tag) { mutableStateOf("Waiting for frames") }
    LaunchedEffect(metrics, tag) {
        while (true) {
            delay(REFRESH_MS)
            metrics.frames.summary(tag)?.times?.let {
                reading =
                    "P50 ${it.p50Ns / NANOS_PER_MS} · P95 ${it.p95Ns / NANOS_PER_MS} · max ${it.worstNs / NANOS_PER_MS} ms"
            }
        }
    }
    Text(
        "${tag.screen} ${tag.surface.orEmpty()} · ${metrics.level} ${metrics.governor.reason}\n$reading",
        Modifier.windowInsetsPadding(WindowInsets.safeDrawing).background(Studio.colors.surface2),
        style = Studio.type.mono,
    )
}

private const val FIRST = 1
private const val THREE = 3
private const val REFRESH_MS = 1_000L
private const val NANOS_PER_MS = 1_000_000L
