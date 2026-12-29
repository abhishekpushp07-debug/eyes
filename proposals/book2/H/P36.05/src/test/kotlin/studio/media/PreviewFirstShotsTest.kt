package studio.media

import org.junit.Test
import studio.media.image.PreviewFirst
import studio.script.compiler.assets.MicroPreview

/** Frame inputs for a future host SHOT run. No screenshot or device evidence. */
class PreviewFirstShotsTest {
    @Test fun previewMidFadeAndDecodedUseTheSameDestination() {
        val bytes = MicroPreview.encode(intArrayOf(255), 1, 1)
        val slot = PreviewFirst<Int>(MicroPreview::decode).bind("a", 160, 90, bytes)
        val first = slot.frame(0)
        check(slot.complete(-1, 200))
        val middle = slot.frame(260)
        val last = slot.frame(320)
        check(first.preview?.get(0) == 255 && first.image == null && first.imageAlpha == 0f)
        check(middle.preview === first.preview && middle.image == -1 && middle.imageAlpha == 0.5f)
        check(last.preview == null && last.image == -1 && last.imageAlpha == 1f)
        for (frame in listOf(first, middle, last)) {
            check(frame.width == 160 && frame.height == 90 && !frame.broken && !frame.placeholder)
        }
    }
}
