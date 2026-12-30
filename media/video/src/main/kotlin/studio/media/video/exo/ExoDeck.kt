package studio.media.video.exo

import android.media.MediaFormat
import android.os.Handler
import android.os.Looper
import android.view.Surface
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.video.VideoFrameMetadataListener
import studio.media.video.host.rules.Deck
import studio.media.video.host.rules.DeckEvents
import studio.media.video.host.rules.NO_FRAME
import studio.media.video.host.rules.seekMillis
import studio.media.video.host.rules.writtenFrame
import studio.media.video.time.FilmPiece
import java.io.FileNotFoundException
import kotlin.math.abs

private const val FIRST = 0
private const val START = 0L
private const val FULL = 1f
private const val PITCH = 1f

/** The player cuts its place down to a millisecond, and a frame counts from its first whole one. */
private const val WHOLE = 1L

/** One ExoPlayer as a [Deck]. It decides nothing: orders go down, answers come up. */
@UnstableApi
internal class ExoDeck(
    private val player: ExoPlayer,
    private var events: DeckEvents?,
    private val source: (FilmPiece) -> MediaSource,
    private val rest: (ExoPlayer) -> Unit,
) : Deck,
    Player.Listener {
    private val main = Handler(Looper.getMainLooper())
    private var row = emptyList<FilmPiece>()
    private var frames = Frames()
    private var heard = false

    init {
        player.addListener(this)
    }

    override val index: Int get() = player.currentMediaItemIndex
    override val millis: Long get() = player.currentPosition + WHOLE
    override val ended: Boolean get() = player.playbackState == Player.STATE_ENDED
    override val shown: Int get() = frames.last
    override val sound: Boolean get() = heard && player.currentTracks.containsType(C.TRACK_TYPE_AUDIO)

    override fun load(
        row: List<FilmPiece>,
        frame: Int,
    ) {
        this.row = row
        player.pause()
        player.setScrubbingModeEnabled(false)
        player.setMediaSources(row.map(source), FIRST, seekMillis(frame, row.first().clock.fps, stands = START))
        // Orders reach the player's thread in turn, so no picture of the film before is taken for one of this.
        frames = Frames().also { it.rates = rates() }
        player.setVideoFrameMetadataListener(frames)
        turn()
        player.prepare()
    }

    override fun queue(piece: FilmPiece) {
        val late = ended
        row = row + piece
        frames.rates = rates()
        player.addMediaSource(source(piece))
        turn()
        if (late) player.seekTo(row.lastIndex, START)
    }

    /** Only the last piece may go round. With one behind it a loop ends its pass and gives way. */
    private fun turn() {
        val round = index == row.lastIndex && row.last().loop
        player.repeatMode = if (round) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    private fun rates() = row.map { it.clock.fps }.distinct()

    override fun surface(surface: Surface): Unit = player.setVideoSurface(surface)

    override fun play() {
        player.setScrubbingModeEnabled(false)
        player.play()
    }

    override fun pause(): Unit = player.pause()

    override fun seekTo(frame: Int) {
        if (!player.playWhenReady) player.setScrubbingModeEnabled(true)
        val stands = player.currentPosition
        val place = seekMillis(frame, row[index].clock.fps, stands)
        // Nothing lies before the beginning, so a player that stands there leaves it first.
        if (place == stands) player.seekTo(stands + WHOLE)
        player.seekTo(place)
    }

    override fun speed(times: Float) {
        player.playbackParameters = PlaybackParameters(times, PITCH)
    }

    override fun volume(gain: Float) {
        player.volume = gain
    }

    override fun audible(audible: Boolean) {
        heard = audible
        player.trackSelectionParameters =
            player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, !audible)
                .build()
    }

    /** Stopping gives the decoder back without making the screen wait for it. */
    override fun release() {
        events = null
        player.removeListener(this)
        player.clearVideoFrameMetadataListener(frames)
        player.stop()
        player.clearMediaItems()
        player.volume = FULL
        rest(player)
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_ENDED) events?.changed()
    }

    override fun onTracksChanged(tracks: Tracks) {
        events?.changed()
    }

    override fun onMediaItemTransition(
        mediaItem: MediaItem?,
        reason: Int,
    ) {
        turn()
        events?.changed()
    }

    override fun onPlayerError(error: PlaybackException) {
        val gone = generateSequence<Throwable>(error) { it.cause }.any { it is FileNotFoundException }
        if (gone) events?.gone() else events?.lost(error.errorCodeName)
    }

    /** Lives on the player's thread and tells the main one which frame goes to the surface. */
    private inner class Frames :
        VideoFrameMetadataListener,
        Runnable {
        @Volatile
        var rates: List<Int> = emptyList()

        @Volatile
        var last: Int = NO_FRAME
            private set

        override fun onVideoFrameAboutToBeRendered(
            presentationTimeUs: Long,
            releaseTimeNs: Long,
            format: Format,
            mediaFormat: MediaFormat?,
        ) {
            last = writtenFrame(presentationTimeUs, rate(format.frameRate))
            main.post(this)
        }

        /** Films in a row can differ. What the file says is not exact, but good enough to tell them apart. */
        private fun rate(written: Float): Int = rates.minBy { abs(it - written) }

        override fun run() {
            if (this === frames) events?.shown(last)
        }
    }
}
