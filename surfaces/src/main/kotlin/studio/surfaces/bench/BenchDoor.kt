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
import androidx.compose.runtime.mutableStateListOf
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
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.script.model.LexKeys
import studio.script.model.ir.EpisodePack
import studio.script.model.story.SoundTable
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.kit.layout.safeBottom
import studio.ui.kit.layout.safeTop
import studio.ui.phone.glass.GlassPage
import studio.ui.phone.glass.LocalGlass
import studio.ui.phone.plugin.AudioSlot
import studio.ui.phone.plugin.VoicePlayback
import studio.ui.phone.plugin.VoiceTarget
import studio.ui.phone.shell.LocalToolMemory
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

    /** The note in its chat whose bench lies open. Null when the phone was built anew and its chat has not come back yet. */
    private var playing: PlayingNote? by mutableStateOf(null)

    /** Those that he can see and pull. */
    private val seen = mutableStateListOf<VoiceTarget>()
    private val played = {
        with(session.state.value) {
            Played("${episode.title.value}/${episode.season.value}/${episode.episode}", playback, committedInputs)
        }
    }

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
            seen += target
            onDispose { seen -= target }
        }
        LaunchedEffect(target) {
            if (playing == null && memory.open?.value == target.asset.id) playing = PlayingNote(target, slot, status)
        }
        val once = coach()
        val open = {
            once.known()
            open(PlayingNote(target, slot, status))
        }
        noteHandle(PullCoach(once.due && seen.firstOrNull() === target, once.shown), open, wave)
    }

    private fun open(note: PlayingNote) {
        val frame = session.state.value
        memory.shown(Bench.revealed(session, frame))
        val desk = memory.desk(benches.getValue(note.target.asset.id).note) ?: return
        // A note that was never played has no place of its own.
        if (note.status.selected) desk.reel.jump(note.placeMs)
        playing = note
        memory.open = desk.bench.note
    }

    /** What was found goes back into the chat, and the sound with it if it [runs]. */
    private fun leave(
        desk: BenchDesk,
        runs: Boolean = false,
    ) {
        playing?.back(desk.reel.placeMs, runs)
        playing = null
        memory.open = null
    }

    /** The phone, and the opened note over all of it. */
    @Composable
    public fun Around(content: @Composable () -> Unit) {
        remembers()
        val desk = memory.open?.let { key(it) { opened(it) } }
        val glass = LocalGlass.current
        val aside = desk?.let { key(it) { glass?.Covered { leave(it) } } } == true
        Box(Modifier.fillMaxSize()) {
            Box(if (desk == null || aside) Modifier else Modifier.clearAndSetSemantics { }) { content() }
            desk?.let { key(it) { GlassPage(aside) { openNote(it, aside) } } }
        }
    }

    /** Above everything that takes the phone off the screen, and saved with the activity (decision 133). */
    @Composable
    private fun remembers() {
        val tools = LocalToolMemory.current ?: return memory.keep(played)
        tools.Page(session.state.value, BENCH) { memory.keep(played) }
    }

    /**
     * He finds the page open as he left it: after he has turned the phone, and when the phone had ended the app. While it is
     * locked nobody knows what has been shown. What the story has not brought in this evening opens no page, also not later.
     */
    @Composable
    private fun opened(note: AssetId): BenchDesk? {
        val state = session.state.collectAsState()
        val shown by remember(state) { derivedStateOf { Bench.revealed(session, state.value) } }
        val desk =
            remember(note, shown) {
                memory.shown(shown)
                memory.desk(note)
            }
        LaunchedEffect(shown) { if (shown != null && desk == null) memory.open = null }
        return desk
    }

    @Composable
    private fun openNote(
        desk: BenchDesk,
        aside: Boolean,
    ) {
        val frame by session.state.collectAsState()
        val pulled = remember(desk) { playing != null }
        LaunchedEffect(playing) { playing?.watch() }
        val silent by rememberUpdatedState(phone.titleSilent())
        val leave = { leave(desk, runs = desk.run == BenchRun.RUNS && !silent) }
        // Back belongs to who asked for it last. A phone that is built anew under this page asks later, so the page asks again.
        key(playing, frame.director.focus) { PageBackHandler(enabled = !aside, close = leave) }
        val name = shownName(Bench.sent(frame, desk.bench.note))
        val hours = remember(frame) { memory.shown(Bench.revealed(session, frame)) }.hours
        val shared = remember(desk) { playing?.let(phone::after) ?: phone }
        LaunchedEffect(desk.audio) { (desk.audio as? Handover)?.meet() }
        Column(
            Modifier
                .standsAside(aside)
                .then(comesDown(pulled))
                .semantics { paneTitle = name }
                .safeTop()
                .safeBottom(),
        ) {
            noteBar(name, leave)
            Box(Modifier.weight(WHOLE)) {
                benchScreen(desk, shared, remember(hours) { hours.toPersistentList() }) { words ->
                    if (desk.bench.turns) turnBar({ desk.hands }, desk::set, words.head)
                }
            }
        }
    }
}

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

/** The page follows a pull from above. One that he had left open lies there at once. No finger reaches through it. */
@Composable
private fun comesDown(pulled: Boolean): Modifier {
    val way = Studio.motion.sheetUp
    val down = remember { Animatable(if (pulled) ORIGIN else WHOLE) }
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
