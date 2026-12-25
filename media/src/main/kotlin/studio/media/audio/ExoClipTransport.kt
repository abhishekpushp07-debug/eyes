package studio.media.audio

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import studio.media.image.PackKey

/** Construct inside ClipPlayer's lazy factory. All player calls run on its application looper. */
@UnstableApi
internal class ExoClipTransport(
    context: Context,
    assets: ClipAssets,
    ownFocus: Boolean = true,
) : ClipTransport {
    private val audio =
        AudioAttributes
            .Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()
    private val sources = ProgressiveMediaSource.Factory { PackDataSource(assets) }
    private val player =
        ExoPlayer
            .Builder(context.applicationContext)
            .setAudioAttributes(audio, ownFocus)
            .setHandleAudioBecomingNoisy(true)
            .build()
    private var events: Player.Listener? = null
    override val durationMs: Long? get() = player.duration.takeUnless { it == C.TIME_UNSET }
    override val positionMs: Long get() = player.currentPosition

    override fun load(
        clip: PackKey,
        onPhase: (ClipPhase) -> Unit,
    ) {
        detach()
        val item =
            MediaItem
                .Builder()
                .setUri(clip.uri)
                .setMediaId(clip.uri)
                .build()
        player.setMediaSource(sources.createMediaSource(item))
        val listener =
            object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    onPhase(ClipPhase.ERROR)
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) onPhase(ClipPhase.ENDED)
                    if (playbackState == Player.STATE_BUFFERING) onPhase(ClipPhase.LOADING)
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isPlaying) onPhase(ClipPhase.PLAYING)
                }

                override fun onPlayWhenReadyChanged(
                    playWhenReady: Boolean,
                    reason: Int,
                ) {
                    if (!playWhenReady) onPhase(ClipPhase.PAUSED)
                }

                override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
                    if (playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS) {
                        // Only the owning load may pause the shared player after a focus change.
                        onPhase(ClipPhase.PAUSED)
                    }
                }
            }
        events = listener
        player.addListener(listener)
        player.prepare()
        player.play()
    }

    override fun volume(gain: Float) {
        player.volume = gain
    }

    override fun resume() = player.play()

    override fun pause() = player.pause()

    override fun seek(positionMs: Long) = player.seekTo(positionMs)

    override fun speed(value: ClipSpeed) {
        player.playbackParameters = PlaybackParameters(value.rate, UNCHANGED_PITCH)
    }

    override fun stop() {
        detach()
        player.stop()
        player.clearMediaItems()
    }

    override fun close() {
        detach()
        player.release()
    }

    private fun detach() {
        events?.let(player::removeListener)
        events = null
    }

    private companion object {
        const val UNCHANGED_PITCH = 1f
    }
}
