package studio.app.book3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.launch
import studio.app.LocalTitleFeedback
import studio.app.StudioApp
import studio.apps.chat.media.LocalVoiceMuted
import studio.engine.bench.Bench
import studio.engine.session.TitleSession
import studio.media.bench.benchPlayer
import studio.surfaces.bench.BenchPhone
import studio.surfaces.bench.BenchPlugin
import studio.surfaces.bench.BenchSounds
import studio.surfaces.bench.BenchWords
import studio.ui.phone.plugin.SurfacePlugin

/** Phase 62: the sound bench. Without the files of the title there is no bench, and its questions stay on the card. */
internal object P62Wiring : PhaseWiring {
    override fun tools(at: PlayingTitle): List<SurfacePlugin> {
        val media = at.tools.media ?: return emptyList()
        val files = BenchFiles(at.title, media.packs, at.tools.background)
        val phone = BenchPhone({ rememberVoice(files) }, files, { LocalVoiceMuted.current }) { rememberWords(at.owner) }
        return listOf(BenchPlugin(at.owner, at.pack, phone, at.card) { Bench.revealed(at.owner, it) })
    }
}

/** One player for every recording that comes on this bench. It speaks through the one voice of the title. */
@Composable
private fun rememberVoice(files: BenchFiles): BenchSounds {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val audio = LocalTitleFeedback.current?.audio
    return remember(files, context, lifecycle, audio) {
        val player =
            benchPlayer(
                context,
                lifecycle,
                files::open,
            ) { silence, volume -> audio?.lease(silence, volume) }
        BenchSounds { bench, atMs -> BenchVoice(player, bench, atMs) }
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
