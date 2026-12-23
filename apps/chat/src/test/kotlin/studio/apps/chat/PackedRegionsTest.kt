package studio.apps.chat

import studio.apps.chat.media.ImagePoint
import studio.apps.chat.media.Regions
import studio.apps.chat.media.ZoomGeometry
import studio.apps.chat.media.activeRegions
import studio.script.model.ir.ImageRegion
import studio.script.model.ir.PictureMetadata
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Normalized shapes with a nonzero rectangle origin, screen pixels and zoom.
class PackedRegionsTest {
    @Test
    fun widthAndHeightBecomeOppositeCornerAndHiddenTargetsStayInactive() {
        val rect = ImageRegion("square", "rect", listOf(0.6, 0.7, 0.2, 0.2), "Corner")
        val circle = ImageRegion("disk", "circle", listOf(0.5, 0.5, 0.1), null)
        val triangle = ImageRegion("tip", "polygon", listOf(0.1, 0.1, 0.3, 0.1, 0.2, 0.3), null)
        val data = PictureMetadata("Shapes", listOf(rect, circle, triangle))
        assertTrue(data.activeRegions(comparing = false).isEmpty())
        val all = data.activeRegions(comparing = true)
        assertEquals("Corner", all.first().altLabel)
        val size = ImagePoint(800f, 600f)
        val zoom = ZoomGeometry(size, size)
        zoom.onGesture(zoom.center, ImagePoint(4f, 10f), 2.5f)
        val mapped = Regions(zoom, 1f)
        assertEquals("square", mapped.hit(mapped.screen(ImagePoint(0.79f, 0.89f)), all))
        assertEquals("disk", mapped.hit(mapped.screen(ImagePoint(0.5f, 0.5f)), all))
        assertEquals("tip", mapped.hit(mapped.screen(ImagePoint(0.2f, 0.2f)), all))
    }
}
