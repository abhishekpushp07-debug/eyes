package studio.surfaces.bench

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.collections.immutable.toPersistentList
import studio.engine.bench.Bench
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.script.model.LexKeys
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Presentation
import studio.script.model.story.SoundTable
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.kit.layout.safeBottom
import studio.ui.kit.layout.safeTop
import studio.ui.phone.glass.LocalGlass
import studio.ui.phone.plugin.AudioSlot
import studio.ui.phone.plugin.VoicePlayback
import studio.ui.phone.plugin.VoiceTarget
import studio.ui.phone.shell.PageBackHandler

/**
 * The way from a voice note in its chat to its bench, long before anybody asks. The bench is the same that a question opens later,
 * with everything as it was left, only without a key that answers.
 */
@Stable
public class BenchDoor(
    private val session: TitleSession,
    pack: EpisodePack,
    private val phone: BenchPhone,
    private val memory: BenchMemory,
    private val coach: @Composable () -> PullCoach,
) {
    private val benches = SoundTable.of(pack).benches.associateBy { it.note.value }
    private var opened: OpenNote? by mutableStateOf(null)
    private var first: AssetRef? by mutableStateOf(null)
    private val playing =
        with(session.state.value) { "${episode.title.value}/${episode.season.value}/${episode.episode}/$playback" }

    /** Around the [wave] of a voice note. A note without a bench keeps its wave and gets nothing else. */
    @Composable
    public fun Handle(
        target: VoiceTarget,
        slot: AudioSlot,
        wave: @Composable () -> Unit,
    ) {
        val state = session.state.collectAsState()
        val asked by remember(state) { derivedStateOf { state.value.interaction?.tool == BENCH } }
        // While the bench waits with a question it is open already, behind the phone.
        if (target.asset.id !in benches || asked) return wave()
        val updates = remember(target, slot) { slot.updates(target) }
        val status by updates.collectAsState(VoicePlayback())
        DisposableEffect(target) {
            if (first == null) first = target.asset
            onDispose { if (first === target.asset) first = null }
        }
        val once = coach()
        val open = {
            once.known()
            open(PlayingNote(target, slot, status))
        }
        noteHandle(PullCoach(once.due && first === target.asset, once.shown), open, wave)
    }

    private fun open(note: PlayingNote) {
        val frame = session.state.value
        memory.shown(Bench.revealed(session, frame))
        val desk = memory.desk(benches.getValue(note.target.asset.id).note) ?: return
        // A note that was never played has no place of its own.
        if (note.status.selected) desk.reel.jump(note.placeMs)
        opened = OpenNote(note, desk, frame.question())
    }

    /** The phone, and the opened note over all of it. */
    @Composable
    public fun Around(content: @Composable () -> Unit) {
        memory.keep(playing)
        val aside = LocalGlass.current?.called == true
        Box(Modifier.fillMaxSize()) {
            Box(if (opened == null || aside) Modifier else Modifier.clearAndSetSemantics { }) { content() }
            opened?.let { key(it) { openNote(it, aside) } }
        }
    }

    @Composable
    private fun openNote(
        now: OpenNote,
        aside: Boolean,
    ) {
        LocalGlass.current?.Covered()
        val frame by session.state.collectAsState()
        val stays = frame.status == SessionStatus.PLAYING && !frame.director.locked && frame.question() in now.known
        LaunchedEffect(stays) { if (!stays) opened = null }
        LaunchedEffect(now) { now.note.watch() }
        val silent by rememberUpdatedState(phone.titleSilent())
        val leave = {
            now.note.back(now.desk.reel.placeMs, now.desk.run == BenchRun.RUNS && !silent)
            opened = null
        }
        PageBackHandler(enabled = !aside, close = leave)
        val name = shownName(Bench.sent(frame, now.desk.bench.note))
        val hours = remember(frame) { memory.shown(Bench.revealed(session, frame)) }.hours
        val shared = remember(now) { phone.after(now.note) }
        LaunchedEffect(now.desk.audio) { (now.desk.audio as? Handover)?.meet() }
        Column(
            Modifier
                .standsAside(aside)
                .then(comesDown())
                .semantics { paneTitle = name }
                .safeTop()
                .safeBottom(),
        ) {
            noteBar(name, leave)
            Box(Modifier.weight(WHOLE)) {
                benchScreen(now.desk, shared, remember(hours) { hours.toPersistentList() }) { words ->
                    if (now.desk.bench.turns) turnBar({ now.desk.hands }, now.desk::set, words.head)
                }
            }
        }
    }

    private class OpenNote(
        val note: PlayingNote,
        val desk: BenchDesk,
        asked: Int?,
    ) {
        /** The question that stood there already does not close the bench. A new one that opens a tool does. */
        val known: Set<Int?> = setOf(null, asked)
    }
}

/** A choice in the chat waits until the player comes back. A tool opens by itself, so nothing may cover it. */
private fun SessionState.question(): Int? = interaction?.takeIf { it.present == Presentation.TOOL }?.index

/** The same phone, with a sound that takes over from [note] if that is playing. */
private fun BenchPhone.after(note: PlayingNote): BenchPhone =
    BenchPhone(
        {
            val own = sounds()
            remember(own) {
                BenchSounds { bench, atMs ->
                    val layers = own.open(bench, atMs)
                    if (note.status.playing) Handover(note, layers) else layers
                }
            }
        },
        rooms,
        pictures,
        titleSilent,
        words,
    )

/** The page stays as it is and has no place on the screen: nobody sees, hears or touches it. */
private fun Modifier.standsAside(aside: Boolean): Modifier =
    layout { page, room ->
        val laid = page.measure(room)
        layout(room.maxWidth, room.maxHeight) { if (!aside) laid.place(NOTHING, NOTHING) }
    }

/** The page follows the pull from above and lies on the phone. No finger reaches through it. */
@Composable
private fun comesDown(): Modifier {
    val way = Studio.motion.sheetUp
    val down = remember { Animatable(ORIGIN) }
    LaunchedEffect(down) { down.animateTo(WHOLE, way.spec) }
    return Modifier
        .fillMaxSize()
        .graphicsLayer {
            if (way.fade) alpha = down.value else translationY = (down.value - WHOLE) * size.height
        }.background(Studio.colors.surface0)
        .pointerInput(Unit) { }
}

@Composable
private fun noteBar(
    name: String,
    leave: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Pressable(leave, description = Studio.lexicon.text(LexKeys.CHAT_BACK)) {
            Icon(Icons.Back, null, tint = Studio.colors.accent)
        }
        Text(name, Modifier.weight(WHOLE), Studio.type.header, maxLines = NEXT, overflow = TextOverflow.Ellipsis)
    }
}

private const val BENCH = "bench"
private const val NOTHING = 0
