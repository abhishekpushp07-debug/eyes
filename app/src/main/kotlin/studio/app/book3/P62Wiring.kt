package studio.app.book3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import studio.app.LocalTitleFeedback
import studio.app.StudioApp
import studio.apps.chat.media.LocalVoiceFrame
import studio.apps.chat.media.LocalVoiceMuted
import studio.apps.chat.media.VoiceFrame
import studio.engine.bench.Bench
import studio.engine.session.TitleSession
import studio.media.bench.audible
import studio.media.bench.benchPair
import studio.media.bench.benchPlayer
import studio.media.bench.heardAgain
import studio.platform.Settings
import studio.script.model.story.SoundTable
import studio.surfaces.bench.BenchDoor
import studio.surfaces.bench.BenchMemory
import studio.surfaces.bench.BenchPhone
import studio.surfaces.bench.BenchPlugin
import studio.surfaces.bench.BenchSounds
import studio.surfaces.bench.BenchWords
import studio.surfaces.bench.PullCoach
import studio.surfaces.bench.RoomSounds
import studio.ui.phone.plugin.SurfacePlugin
import java.util.WeakHashMap

/** Phase 62: the sound bench. Where the files of the title cannot be read it goes on without sound, in words. */
internal object P62Wiring : PhaseWiring {
    /** The settings take the phone away and bring back a new one. The faders and the places stay with the playback. */
    private val benches = WeakHashMap<TitleSession, Pair<Long, BenchMemory>>()

    override fun tools(at: PlayingTitle): List<SurfacePlugin> =
        listOf(BenchPlugin(at.owner, at.pack, phone(at), at.card, memory(at.owner)))

    /** The handle on every voice note that has a bench, and the page it opens. */
    @Composable
    override fun Around(
        at: PlayingTitle,
        content: @Composable () -> Unit,
    ) {
        if (SoundTable.of(at.pack).benches.isEmpty()) return content()
        val coached = at.title.manifest.phone.gestureCoach
        val pull = @Composable { rememberCoach(coached, { it.knowsPull }) { it.copy(knowsPull = true) } }
        val door = remember(at) { BenchDoor(at.owner, at.pack, phone(at), memory(at.owner), pull) }
        val frame: VoiceFrame = remember(door) { { target, audio, wave -> door.Handle(target, audio, wave) } }
        CompositionLocalProvider(LocalVoiceFrame provides frame) { door.Around(content) }
    }

    private fun phone(at: PlayingTitle): BenchPhone {
        val files = BenchFiles(at.title, at.tools.media?.packs, at.tools.background)
        return BenchPhone({ rememberVoice(files) }, { rememberRooms(files) }, files, { LocalVoiceMuted.current }) {
            rememberWords(at.owner, at.title.manifest.phone.gestureCoach)
        }
    }

    private fun memory(owner: TitleSession): BenchMemory {
        val playback = owner.state.value.playback
        val known = benches[owner]
        if (known?.first == playback) return known.second
        return (known?.second?.again() ?: BenchMemory()).also { benches[owner] = playback to it }
    }
}

/** One player for every recording that comes on this bench. It speaks through the one voice of the title. */
@Composable
private fun rememberVoice(files: BenchFiles): BenchSounds {
    val context = LocalContext.current
    val audio = LocalTitleFeedback.current?.audio
    val player =
        remember(files, context, audio) {
            benchPlayer(context, files::open) { silence, volume -> audio?.lease(silence, volume, alone = true) }
        }
    WhileSeen(player, player::rest)
    LaunchedEffect(player, audio) {
        heardAgain(player.state.map { it.mute }.distinctUntilChanged()) {
            if (audio?.audible ==
                true
            ) {
                player.regained()
            }
        }
    }
    return remember(player) { BenchSounds { bench, atMs -> BenchVoice(player, bench, atMs) } }
}

/** Two recordings on one track, so that they are as loud as each other. */
@Composable
private fun rememberRooms(files: BenchFiles): RoomSounds {
    val context = LocalContext.current
    val audio = LocalTitleFeedback.current?.audio
    val pair =
        remember(files, context, audio) {
            benchPair(context, files::open) { silence, volume -> audio?.lease(silence, volume, alone = true) }
        }
    WhileSeen(pair, pair::rest)
    LaunchedEffect(pair, audio) { heardAgain(pair.mute) { if (audio?.audible == true) pair.regained() } }
    return remember(pair) {
        RoomSounds { here, hereMs, other, otherMs ->
            BenchTurns(
                pair,
                here to hereMs,
                other to otherMs,
            )
        }
    }
}

/** A sound rests while its page is behind another app or a dark screen, and ends with the page. */
@Composable
private fun WhileSeen(
    sound: AutoCloseable,
    rest: () -> Unit,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(sound, lifecycle) {
        val eye = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) rest() }
        lifecycle.addObserver(eye)
        onDispose {
            lifecycle.removeObserver(eye)
            sound.close()
        }
    }
}

@Composable
private fun playerSettings() = (LocalContext.current.applicationContext as? StudioApp)?.graph?.settings

/** Whoever [knows] how something is moved knows it in every title. */
@Composable
private fun rememberCoach(
    coached: Boolean,
    knows: (Settings) -> Boolean,
    learnt: (Settings) -> Settings,
): PullCoach {
    val settings = playerSettings()
    val scope = rememberCoroutineScope()
    val now = settings?.state?.collectAsState()?.value
    val due = coached && now != null && !knows(now)
    return remember(settings, due) { PullCoach(due) { scope.launch { settings?.update(learnt) } } }
}

/** "Aa" is a wish for good: it lies in the settings of the player, not in the save of a title. */
@Composable
private fun rememberWords(
    owner: TitleSession,
    coached: Boolean,
): BenchWords {
    val settings = playerSettings()
    val asked =
        settings
            ?.state
            ?.collectAsState()
            ?.value
            ?.soundWords
    val scope = rememberCoroutineScope()
    val readsNotes = remember(owner) { Bench.readsNotes(owner, owner.state.value) }
    val faders = rememberCoach(coached, { it.knowsFaders }) { it.copy(knowsFaders = true) }
    val head = rememberCoach(coached, { it.knowsHead }) { it.copy(knowsHead = true) }
    return remember(settings, asked, readsNotes, faders, head) {
        BenchWords(asked, readsNotes, faders, head) { on ->
            scope.launch { settings?.update { it.copy(soundWords = on) } }
        }
    }
}
