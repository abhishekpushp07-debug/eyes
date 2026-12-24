package studio.apps.chat

import studio.apps.chat.media.ImagePoint
import studio.apps.chat.media.PictureRegion
import studio.apps.chat.media.RegionShape
import studio.apps.chat.media.Regions
import studio.apps.chat.media.ZoomGeometry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Fractions and pixel offsets define the shape and slop fixtures.
@Suppress("MagicNumber")
class RegionsTest {
    private val frame = ImagePoint(400f, 400f)
    private val center = ImagePoint(0.5f, 0.5f)
    private val start = ImagePoint(0.25f, 0.25f)
    private val end = ImagePoint(0.75f, 0.75f)
    private val rect = PictureRegion("rect", RegionShape.Rect(start, end))
    private val circle = PictureRegion("circle", RegionShape.Circle(center, 0.25f))
    private val triangle =
        PictureRegion(
            "triangle",
            RegionShape.Polygon(listOf(start, ImagePoint(0.75f, 0.5f), ImagePoint(0.25f, 0.75f))),
        )

    @Test
    fun insideSlopAndMissUseScreenDpAtBothZooms() {
        for (scale in listOf(1f, 2.5f)) {
            val zoom = ZoomGeometry(frame, frame)
            zoom.onGesture(zoom.center, ImagePoint(-43f, 21f), scale)
            val regions = Regions(zoom, 2f)
            val edge = regions.screen(ImagePoint(0.75f, 0.5f))
            for (region in listOf(rect, circle, triangle)) {
                val one = listOf(region)
                assertEquals(region.id, regions.hit(regions.screen(center), one))
                assertEquals(region.id, regions.hit(edge, one))
                assertEquals(region.id, regions.hit(edge + ImagePoint(24f, 0f), one))
                assertNull(regions.hit(edge + ImagePoint(25f, 0f), one))
            }
        }
    }

    @Test
    fun aDisplayedPolygonKeepsItsCoordinatesWhenTheCallerReusesTheList() {
        val source = mutableListOf(start, ImagePoint(0.75f, 0.5f), ImagePoint(0.25f, 0.75f))
        val polygon = RegionShape.Polygon(source)
        val displayed = triangle.copy(shape = polygon)
        val regions = Regions(ZoomGeometry(frame, frame), 1f)
        source.clear()
        assertEquals(triangle, displayed)
        assertEquals("triangle", regions.hit(regions.screen(center), listOf(displayed)))
        val replacement = polygon.copy(vertices = polygon.vertices.cleared())
        assertNull(regions.hit(regions.screen(center), listOf(displayed.copy(shape = replacement))))
        assertEquals(triangle, displayed)
    }

    @Test
    fun starCenterUsesNonzeroWindingInBothDirections() {
        val regions = Regions(ZoomGeometry(frame, frame), 1f)
        val star =
            listOf(
                ImagePoint(0.5f, 0.1f),
                ImagePoint(0.75f, 0.9f),
                ImagePoint(0.1f, 0.4f),
                ImagePoint(0.9f, 0.4f),
                ImagePoint(0.25f, 0.9f),
            )
        for (vertices in listOf(star, star.reversed())) {
            val target = listOf(PictureRegion("star", RegionShape.Polygon(vertices)))
            // The center is 40 px from the nearest edge, beyond the 12 px slop.
            assertEquals("star", regions.hit(regions.screen(center), target))
            assertNull(regions.hit(ImagePoint(90f, 235f), target))
        }
    }

    @Test
    fun inverseUsesLetterboxingAndLivePanWithinHalfAPixel() {
        val zoom = ZoomGeometry(ImagePoint(640f, 480f), frame)
        zoom.onGesture(zoom.center, ImagePoint(-43f, 21f), 2.5f)
        val regions = Regions(zoom, 1f)
        for (screen in listOf(ImagePoint.Origin, ImagePoint(284f, 193f), frame)) {
            val mapped = regions.screen(checkNotNull(regions.image(screen)))
            assertEquals(screen.x, mapped.x, 0.5f)
            assertEquals(screen.y, mapped.y, 0.5f)
        }
    }

    @Test
    fun smallestAreaWinsAndNoListenerDoesNothing() {
        val regions = Regions(ZoomGeometry(frame, frame), 1f)
        val all = listOf(rect, circle, triangle)
        val point = regions.screen(center)
        regions.tap(point, all, null)
        val taps = mutableListOf<String>()
        regions.tap(point, all, taps::add)
        assertEquals(listOf("triangle"), taps)
        assertEquals("triangle", regions.hit(point, all.reversed()))
        assertEquals("circle", regions.hit(point, listOf(rect, circle)))
        assertNull(regions.hit(point, listOf(rect.copy(shape = RegionShape.Rect(end, start)))))
        assertNull(regions.hit(point, listOf(triangle.copy(shape = RegionShape.Polygon(emptyList())))))
        assertNull(regions.hit(ImagePoint(Float.NaN, 0f), all))
    }
}
