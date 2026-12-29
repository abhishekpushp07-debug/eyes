package studio.media.video.exo

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import studio.media.audio.TitleSound
import studio.media.video.host.rules.FilmFiles
import studio.media.video.host.rules.FilmVoice
import studio.media.video.host.rules.StudioVideo
import studio.media.video.host.rules.VideoHost

/** The films of one title. No player is made before the first film is opened. A [light] phone takes the small size. */
@OptIn(UnstableApi::class)
public fun studioVideo(
    context: Context,
    sound: TitleSound,
    files: FilmFiles,
    permits: Int,
    light: Boolean,
): StudioVideo {
    val decks = ExoDecks(context.applicationContext, files, light)
    val host = VideoHost(decks, TitleVoice(sound), SystemClock::elapsedRealtime) { Log.w("Studio", "Film $it") }
    return StudioVideo(permits, host)
}

/** A film speaks in the one slot for speech, or not at all. */
private class TitleVoice(
    private val sound: TitleSound,
) : FilmVoice {
    private var lease: AutoCloseable? = null

    override fun take(
        pause: () -> Unit,
        volume: (Float) -> Unit,
    ): Boolean {
        lease = sound.lease(pause, volume)
        return lease != null
    }

    override fun give() {
        lease?.close()
        lease = null
    }
}
