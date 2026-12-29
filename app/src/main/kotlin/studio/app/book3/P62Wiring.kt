package studio.app.book3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.launch
import studio.app.LocalTitleFeedback
import studio.app.StudioApp
import studio.apps.chat.media.LocalVoiceMuted
import studio.engine.bench.Bench
import studio.engine.session.TitleSession
import studio.media.bench.benchPair
import studio.media.bench.benchPlayer
import studio.surfaces.bench.BenchPhone
import studio.surfaces.bench.BenchPlugin
import studio.surfaces.bench.BenchSounds
import studio.surfaces.bench.BenchWords
import studio.surfaces.bench.RoomSounds
import studio.ui.phone.plugin.SurfacePlugin

/** Phase 62: the sound bench. Where the files of the title cannot be read it goes on without sound, in words. */
internal object P62Wiring : PhaseWiring {
    override fun tools(at: PlayingTitle): List<SurfacePlugin> {
        val files = BenchFiles(at.title, at.tools.media?.packs, at.tools.background)
        val phone =
            BenchPhone({ rememberVoice(files) }, { rememberRooms(files) }, files, { LocalVoiceMuted.current }) {
                rememberWords(at.owner)
            }
        return listOf(BenchPlugin(at.owner, at.pack, phone, at.card) { Bench.revealed(at.owner, it) })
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

/** "Aa" is a wish for good: it lies in the settings of the player, not in the save of a title. */
@Composable
private fun rememberWords(owner: TitleSession): BenchWords {
    val settings = (LocalContext.current.applicationContext as? StudioApp)?.graph?.settings
    val asked =
        settings
            ?.state
            ?.collectAsState()
            ?.value
            ?.soundWords
    val scope = rememberCoroutineScope()
    val readsNotes = remember(owner) { Bench.readsNotes(owner, owner.state.value) }
    return remember(settings, asked, readsNotes) {
        BenchWords(asked, readsNotes) { on -> scope.launch { settings?.update { it.copy(soundWords = on) } } }
    }
}
