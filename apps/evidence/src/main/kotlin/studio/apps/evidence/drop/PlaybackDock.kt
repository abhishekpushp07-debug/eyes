package studio.apps.evidence.drop

import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.apps.evidence.board.key
import studio.apps.evidence.picker.EvidenceRecents
import studio.apps.evidence.picker.handle
import studio.engine.query.NotebookReader
import studio.engine.query.Pins
import studio.engine.query.selectors
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ProofRules
import studio.script.model.TitleManifest
import studio.script.model.ir.OpContext
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.EvidenceAnchors
import studio.ui.phone.plugin.LocalDirectedCues
import studio.ui.phone.plugin.LocalReadingPage

/** The dock observes held keys, not the pack's grant list. Opening the board never replays old arrivals. */
@Stable
public class PlaybackDock(
    private val owner: TitleSession,
    manifest: TitleManifest,
    internal val title: (PinId) -> String,
) {
    internal val side = if (manifest.phone.evidenceDockLeft) DockSide.Left else DockSide.Right
    internal val app = manifest.apps.singleOrNull { it.kind == "evidence" }?.id
    internal val selectors = owner.selectors
    private val notebook = NotebookReader(owner, manifest)
    private val hints = OfferHints(owner, manifest.proof.hint != ProofRules.Hint.None)
    public val anchors: EvidenceAnchors = EvidenceAnchors { thread, seq -> hints.hint(thread, seq) }

    internal fun hintsVisible(pins: Pins?) = hints.update(pins?.offered.orEmpty())

    private suspend fun savedKeys(frame: SessionState): List<String> {
        val saved = frame.viewState
        if (saved.pagePins.isEmpty() && saved.linePins.isEmpty() && saved.infoPins.isEmpty()) return emptyList()
        return buildList {
            if (saved.pagePins.isNotEmpty()) {
                for (page in notebook.bookmarks(frame).asReversed()) add(page.key)
            }
            if (saved.linePins.isNotEmpty()) for (line in owner.savedLines(frame)) add(line.key)
            if (saved.infoPins.isNotEmpty()) for ((target, _) in owner.savedInfo(frame)) add(target.key)
        }
    }

    private val extra = owner.state.map(::savedKeys).distinctUntilChanged()

    internal val changes =
        selectors.pins.combine(extra) { pins, other ->
            val personal = pins.saved.toMutableSet()
            for (id in pins.held) {
                if (personal.isEmpty()) break
                val source = selectors.pinOrigin(id) ?: continue
                personal.removeAll { it.thread == source.thread && it.seq == source.seq }
            }
            DockItems(pins, other.size + pins.held.size + personal.size, other)
        }

    internal fun arrival(id: PinId): SessionState.PinArrival? = owner.state.value.pinArrival(id)

    internal fun source(
        thread: ThreadId,
        seq: Int?,
    ): LayoutCoordinates? {
        val state = owner.state.value.director
        if (state.locked || state.gate != null || state.focus != OpContext.InThread(thread)) return null
        return if (anchors.viewing) null else anchors.source(thread, seq)
    }
}

internal data class DockItems(
    val pins: Pins,
    val count: Int,
    val other: List<String>,
)

/** Bearings live only as long as this visible tab. Lock, scene and modal transitions dispose the observer. */
private class DockLayer(
    private val installation: PlaybackDock,
    private var previous: Pins,
    val dock: EvidenceDock,
    val speech: GrantSpeech,
) {
    var frame: LayoutCoordinates? = null
    var tab: LayoutCoordinates? = null

    fun publish(
        next: DockItems,
        lift: Float,
        motion: MotionTokens,
        recent: EvidenceRecents?,
    ) {
        recent?.observe(next.pins, next.other)
        val grants = (next.pins.held - previous.held).mapNotNull(installation::arrival).sortedBy { it.row.seq }
        val bookmark = (next.pins.saved - previous.saved).singleOrNull()
        previous = next.pins
        speech.revokeMissing(next.pins.held)
        for (entry in grants) {
            val origin = installation.selectors.pinOrigin(entry.row.pin)
            val thread = origin?.thread ?: entry.group
            val flight = thread?.let { travel(installation.source(it, origin?.seq), lift) }
            if (dock.receive(entry.rows, entry.row, next.count, flight, motion)) {
                speech.accept(entry.row, installation.title)
            }
        }
        if (grants.isEmpty() && bookmark != null) {
            val flight = travel(installation.source(bookmark.thread, bookmark.seq), lift)
            dock.personal(PinId(bookmark.handle()), flight, motion)
        }
    }

    private fun travel(
        from: LayoutCoordinates?,
        lift: Float,
    ): Flight? {
        val root = frame?.takeIf { it.isAttached } ?: return null
        val target = tab?.takeIf { it.isAttached } ?: return null
        if (from == null || from.findRootCoordinates() !== root.findRootCoordinates()) return null
        val start = root.localBoundingBoxOf(from)
        val end = root.localBoundingBoxOf(target)
        if (start.isEmpty || end.isEmpty) return null
        return Flight(Point(start.center.x, start.center.y), Point(end.center.x, end.center.y), lift)
    }
}

@Composable
public fun BoxScope.PlaybackEvidenceDock(
    host: AppPluginHost,
    installation: PlaybackDock,
) {
    PlaybackEvidenceDock(host, installation, null)
}

@Composable
public fun BoxScope.PlaybackEvidenceDock(
    host: AppPluginHost,
    installation: PlaybackDock,
    recent: (() -> EvidenceRecents)?,
) {
    val app = installation.app ?: return
    val latest by installation.changes.collectAsState(initial = null)
    val current = latest ?: return
    DisposableEffect(installation) { onDispose { installation.hintsVisible(null) } }
    LaunchedEffect(installation, current.pins.offered) { installation.hintsVisible(current.pins) }
    val directed = rememberUpdatedState(LocalDirectedCues.current)
    val touch = rememberUpdatedState(LocalHapticPlayer.current)
    val fallback = rememberUpdatedState(LocalHapticFeedback.current)
    val context = LocalContext.current
    val layer =
        remember(installation, context) {
            val manager = context.getSystemService(AccessibilityManager::class.java)
            val dock =
                EvidenceDock(START, current.count) { pattern ->
                    // The director also owns a silent or overridden pin.saved cue.
                    if (directed.value) return@EvidenceDock
                    val play = touch.value
                    if (play != null) {
                        play(pattern)
                    } else {
                        fallback.value.performHapticFeedback(HapticFeedbackType.Confirm)
                    }
                }
            val speech = GrantSpeech(manager, host.lex) { row -> installation.arrival(row.pin)?.row === row }
            DockLayer(installation, current.pins, dock, speech)
        }
    val density = LocalDensity.current
    val state = DockBehaviour(installation.side, installation.tucked(current.count), current.count)
    val motion = Studio.motion
    val lift = with(density) { Studio.dimens.space32.toPx() }
    LaunchedEffect(layer, current, recent) { layer.publish(current, lift, motion, recent?.invoke()) }
    val mine = host.lex.text(LexKeys.EVIDENCE_MINE)
    Box(Modifier.matchParentSize().onPlaced { layer.frame = it }) {
        val label: (PinId) -> String = { pin -> if (pin in current.pins.held) installation.title(pin) else mine }
        PinFlightLayer(layer.dock, label, Studio.type.label)
        val tab = Modifier.onPlaced { layer.tab = it }
        layer.speech.announce { DockTab(state, { host.nav.open(app, AppRoute(app)) }, tab, it) }
    }
}

@Composable
private fun PlaybackDock.tucked(count: Int): Boolean =
    anchors.viewing || WindowInsets.ime.getBottom(LocalDensity.current) > NONE ||
        (LocalReadingPage.current && !justCounted(count))

/** Over a page the counter is a narrow tab at its margin. A new count comes out for a moment. */
@Composable
private fun justCounted(count: Int): Boolean {
    var seen by remember { mutableIntStateOf(count) }
    LaunchedEffect(count) {
        if (count > seen) delay(COUNT_MS)
        seen = count
    }
    return count > seen
}

private const val NONE = 0
private const val COUNT_MS = 2_500L
private const val START = 0L
