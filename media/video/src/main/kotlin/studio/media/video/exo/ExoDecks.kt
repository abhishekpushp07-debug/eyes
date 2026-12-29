package studio.media.video.exo

import android.content.Context
import android.net.Uri
import android.os.HandlerThread
import android.os.Process
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.mp4.Mp4Extractor
import androidx.media3.extractor.text.SubtitleParser
import studio.media.video.api.ClipRef
import studio.media.video.host.rules.Deck
import studio.media.video.host.rules.DeckEvents
import studio.media.video.host.rules.Decks
import studio.media.video.host.rules.FilmBytes
import studio.media.video.host.rules.FilmFiles
import studio.media.video.host.rules.useSmall

private const val LOW_MS = 2_000
private const val HIGH_MS = 30_000
private const val BEGIN_MS = 100
private const val BEGIN_AGAIN_MS = 500
private const val BEHIND_MS = 2_000
private const val BUFFER_BYTES = 8 * 1024 * 1024
private const val AGAIN = 0

/**
 * All players share one thread. It takes orders in turn, so one decoder is really gone before the next is made. A player
 * that has stopped is kept without a decoder, because to build one costs more than a frame.
 */
@UnstableApi
internal class ExoDecks(
    private val context: Context,
    private val files: FilmFiles,
    private val light: Boolean,
) : Decks {
    private val rested = ArrayDeque<ExoPlayer>()

    override fun open(
        events: DeckEvents,
        small: Boolean,
    ): Deck {
        val player = rested.removeFirstOrNull()?.apply { clearVideoSurface() } ?: build()
        return ExoDeck(player, events, { source(it.clip, small || light) }, rested::add)
    }

    override fun trim() {
        rested.forEach(ExoPlayer::release)
        rested.clear()
    }

    private fun source(
        clip: ClipRef,
        small: Boolean,
    ): MediaSource {
        val size = clip.useSmall(small)
        return ProgressiveMediaSource
            .Factory({ FilmSource(FilmBytes { files.open(clip.assetId, size) }) }, mp4)
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(AGAIN))
            .createMediaSource(MediaItem.fromUri(Uri.fromParts("film", clip.assetId.value, null)))
    }

    private fun build(): ExoPlayer {
        val load =
            DefaultLoadControl
                .Builder()
                .setBufferDurationsMs(LOW_MS, HIGH_MS, BEGIN_MS, BEGIN_AGAIN_MS)
                .setTargetBufferBytes(BUFFER_BYTES)
                .setPrioritizeTimeOverSizeThresholds(true)
                .setBackBuffer(BEHIND_MS, true)
                .build()
        return ExoPlayer
            .Builder(context, DefaultRenderersFactory(context).setEnableDecoderFallback(true))
            .setPlaybackLooper(thread.looper)
            .setLoadControl(load)
            .setSeekParameters(SeekParameters.EXACT)
            .setAudioAttributes(speech, false)
            .build()
    }

    private companion object {
        val mp4 = ExtractorsFactory { arrayOf<Extractor>(Mp4Extractor(SubtitleParser.Factory.UNSUPPORTED)) }

        /** Focus stays with the title's sound, which lends its one slot to a film. */
        val speech: AudioAttributes =
            AudioAttributes
                .Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()
        val thread by lazy { HandlerThread("films", Process.THREAD_PRIORITY_AUDIO).apply { start() } }
    }
}
