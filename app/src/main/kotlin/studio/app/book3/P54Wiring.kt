package studio.app.book3

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleStartEffect
import studio.app.LocalTitleFeedback
import studio.app.PhonePlayback
import studio.app.RootHost
import studio.app.openVerifiedMedia
import studio.engine.session.PackSource
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.media.audio.TitleSound
import studio.media.video.api.VideoEngine
import studio.media.video.exo.studioVideo
import studio.media.video.host.rules.FilmFile
import studio.media.video.host.rules.FilmFiles
import studio.media.video.host.rules.StudioVideo
import studio.media.video.host.rules.decoderBudget
import studio.script.model.pack.TitlePack
import studio.surfaces.film.FilmMemory
import studio.surfaces.film.FilmPages
import studio.surfaces.film.FilmPlugin
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.VideoSlot
import java.io.IOException

/** Phase 54: films, camera walls, and the one player that every phase shares. */
internal object P54Wiring : PhaseWiring {
    /** Without a player nothing is installed, and the card asks. A film that fails later is asked by the same card. */
    override fun tools(at: PlayingTitle): List<SurfacePlugin> = listOfNotNull(at.films?.let { FilmPlugin(it, at.card) })

    /**
     * The films of this phone, for the tool and for the conversation. The memory is as old as the phone and goes with
     * it to the settings: its home is the ToolMemory of the shell (decision 133), and then it is handed in from there.
     */
    fun films(at: PlayingTitle): FilmPages? {
        val media = at.tools.media ?: return null
        val video = media.video ?: return null
        val stills = FilmStills(BenchFiles(at.title, media.packs, at.tools.background), at.tools.background)
        return FilmPages(at.owner, video, FilmMemory()) { stills.picture(it) }
    }

    /**
     * PlayPhone calls this each time the phone opens, also when it comes back from the settings, and hands the player
     * on as `at.tools.media?.video`. It makes no player and takes no decoder before the first film is opened, because
     * the phone before this one is closed a moment later. Null without the title's sound, whose one voice films borrow.
     */
    @Composable
    fun rememberVideo(
        host: RootHost,
        source: PhonePlayback,
    ): VideoEngine? {
        val context = LocalContext.current.applicationContext
        val sound = LocalTitleFeedback.current?.audio ?: return null
        val tier = LocalDeviceTier.current
        val light = tier == DeviceTier.LOW
        val video =
            remember(source, sound, light) {
                studioVideo(context, sound, source.title.films(host.graph.packs), START, light)
            }
        val memory = LocalPhoneMemory.current
        val decoders = remember(context, tier, memory) { decoderBudget(tier.name, memory ?: context.memory()) }
        SideEffect { if (video.decoders.value != decoders) video.permit(decoders) }
        LifecycleStartEffect(video) {
            video.foreground(true)
            onStopOrDispose { video.foreground(false) }
        }
        DisposableEffect(video) {
            val trim = MemoryIsShort(video)
            context.registerComponentCallbacks(trim)
            onDispose {
                context.unregisterComponentCallbacks(trim)
                video.close()
            }
        }
        return video
    }

    /** The same player for a page that does not see it, such as a conversation. Null: the poster is the page. */
    fun slot(at: PlayingTitle): VideoSlot? {
        val media = at.tools.media ?: return null
        return media.video?.let { FilmSlot(it, media.images.forTitle(at.title).images) }
    }
}

/** Until the size of the phone is known no film moves. */
private const val START = 0

/** A debug build can ask for a smaller phone than it runs on. Null: the phone is asked. */
internal val LocalPhoneMemory = staticCompositionLocalOf<Long?> { null }

private fun Context.memory(): Long {
    val info = ActivityManager.MemoryInfo()
    getSystemService(ActivityManager::class.java)?.getMemoryInfo(info)
    return info.totalMem
}

/** A film has one file on a phone, the small one, and that is found whatever size is asked for. */
private fun TitlePack.films(packs: PackSource) =
    FilmFiles { film, _ -> assets[film.value]?.let { film(packs, film, ContentHash(it)) } }

private fun TitlePack.film(
    packs: PackSource,
    film: AssetId,
    digest: ContentHash,
): FilmFile? =
    try {
        FilmFile.of { packs.openVerifiedMedia(manifest.id, film, digest).getOrNull() ?: throw IOException("$film") }
    } catch (_: IOException) {
        null
    }

/** A film stands still only when the phone would otherwise close the game. In the background it holds nothing anyway. */
private class MemoryIsShort(
    private val video: StudioVideo,
) : ComponentCallbacks2 {
    @Suppress("DEPRECATION") // New phones no longer say it. On old and small ones it is the last warning.
    override fun onTrimMemory(level: Int) {
        if (level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL) video.pressure()
    }

    @Deprecated("Android still asks for it")
    override fun onLowMemory(): Unit = video.pressure()

    override fun onConfigurationChanged(newConfig: Configuration): Unit = Unit
}
