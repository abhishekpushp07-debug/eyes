package studio.app.book3

import android.app.ActivityManager
import android.media.MediaCodecInfo.CodecCapabilities
import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaFormat
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.MediaCodecInfoBuilder
import org.robolectric.shadows.ShadowMediaCodec
import org.robolectric.shadows.ShadowMediaCodecList

/**
 * A phone with this much memory and a decoder that hands out what it is given, as in the tests of `:media:video`. The
 * player remembers for as long as it lives which decoders there are, so every test that opens a film calls this first.
 */
internal fun phoneWithDecoder(bytes: Long) {
    val manager = RuntimeEnvironment.getApplication().getSystemService(ActivityManager::class.java)
    shadowOf(manager).setMemoryInfo(ActivityManager.MemoryInfo().apply { totalMem = bytes })
    val level =
        CodecProfileLevel().apply {
            profile = CodecProfileLevel.AVCProfileHigh
            level = CodecProfileLevel.AVCLevel52
        }
    val can =
        MediaCodecInfoBuilder.CodecCapabilitiesBuilder
            .newBuilder()
            .setMediaFormat(MediaFormat().apply { setString(MediaFormat.KEY_MIME, "video/avc") })
            .setIsEncoder(false)
            .setProfileLevels(arrayOf(level))
            .setColorFormats(intArrayOf(CodecCapabilities.COLOR_FormatYUV420Flexible))
            .build()
    val decoder =
        MediaCodecInfoBuilder
            .newBuilder()
            .setName(NAME)
            .setIsEncoder(false)
            .setCapabilities(can)
    ShadowMediaCodecList.addCodec(decoder.build())
    ShadowMediaCodec.addDecoder(NAME, ShadowMediaCodec.CodecConfig(BYTES, BYTES) { from, to -> to.put(from) })
}

private const val NAME = "studio.test.avc"
private const val BYTES = 200_000
