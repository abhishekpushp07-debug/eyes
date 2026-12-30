package studio.media.video.exo

import android.media.MediaCodecInfo.CodecCapabilities
import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaFormat
import org.robolectric.shadows.MediaCodecInfoBuilder
import org.robolectric.shadows.ShadowMediaCodec
import org.robolectric.shadows.ShadowMediaCodecList
import studio.media.video.host.rules.FilmVoice

private const val AVC = "video/avc"
private const val ROOM = 100_000

/** Hands out what it is given, with the times that are written in the file. */
internal fun installPlainDecoder() {
    val format = MediaFormat().apply { setString(MediaFormat.KEY_MIME, AVC) }
    val level =
        CodecProfileLevel().apply {
            profile = CodecProfileLevel.AVCProfileHigh
            level = CodecProfileLevel.AVCLevel52
        }
    val can =
        MediaCodecInfoBuilder.CodecCapabilitiesBuilder
            .newBuilder()
            .setMediaFormat(format)
            .setIsEncoder(false)
            .setProfileLevels(arrayOf(level))
            .setColorFormats(intArrayOf(CodecCapabilities.COLOR_FormatYUV420Flexible))
            .build()
    val name = "studio.test.avc"
    ShadowMediaCodecList.addCodec(
        MediaCodecInfoBuilder
            .newBuilder()
            .setName(name)
            .setIsEncoder(false)
            .setCapabilities(can)
            .build(),
    )
    ShadowMediaCodec.addDecoder(name, ShadowMediaCodec.CodecConfig(ROOM, ROOM) { from, to -> to.put(from) })
}

/** Nobody else wants to be heard. */
internal object Quiet : FilmVoice {
    override fun take(
        pause: () -> Unit,
        volume: (Float) -> Unit,
    ) = true

    override fun give() = Unit
}
