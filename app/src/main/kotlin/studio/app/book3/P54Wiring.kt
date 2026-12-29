package studio.app.book3

import androidx.compose.runtime.Composable
import studio.app.PhonePlayback
import studio.app.RootHost
import studio.media.video.api.VideoEngine
import studio.script.model.ir.EpisodePack
import studio.ui.phone.plugin.VideoSlot

/** Phase 54: camera walls, and the one player that every phase shares. */
internal object P54Wiring : PhaseWiring {
    /**
     * PlayPhone calls this once for a playback and hands the player on as `at.tools.media?.video`. Null until P54.13
     * has a real one. Remember it here and close it in onDispose, as rememberRenderer in ViewerMedia does. The phone
     * before this one is closed a moment later, so take no decoder before the first clip opens.
     */
    @Composable
    @Suppress("UnusedParameter")
    fun rememberVideo(
        host: RootHost,
        source: PhonePlayback,
        pack: EpisodePack,
    ): VideoEngine? = null

    /** The same player for a page that does not see it, such as a conversation. Null: the poster is the page. */
    @Suppress("UnusedParameter")
    fun slot(at: PlayingTitle): VideoSlot? = null
}
