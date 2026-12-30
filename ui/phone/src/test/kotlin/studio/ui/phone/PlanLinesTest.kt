package studio.ui.phone

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.MarkKind
import studio.script.model.scene.OpeningKind
import studio.script.model.scene.PlanFrame
import studio.script.model.scene.PlanLook
import studio.script.model.scene.PlanMark
import studio.script.model.scene.PlanOpening
import studio.script.model.scene.PlanPoint
import studio.script.model.scene.PlanWall
import studio.ui.kit.tokens.ColorTokens
import studio.ui.phone.plan.PlanLayout
import studio.ui.phone.plan.PlanPaths
import studio.ui.phone.plan.PlanPen
import studio.ui.phone.plan.PlanSigns
import studio.ui.phone.plan.plan

/** Which way things point. The store room has north at the top and no camera, so its pictures do not tell. */
@Suppress("MagicNumber") // A room of four by four metres, one pixel for a centimetre.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PlanLinesTest {
    private val layout = PlanLayout(PlanFrame(400, 400), Size(600f, 400f / 0.88f))
    private val floor = layout.floor

    private fun paths(
        walls: List<PlanWall> = emptyList(),
        marks: List<PlanMark> = emptyList(),
    ) = PlanPaths(FloorPlan("plan", PlanFrame(400, 400), walls, marks = marks), layout, pane = 2f)

    private fun assertBox(
        expected: Rect,
        seen: Rect,
    ) = listOf(Rect::left, Rect::top, Rect::right, Rect::bottom).forEach {
        assertEquals("$seen", it(expected), it(seen), 1f)
    }

    @Test
    fun aDoorOpensIntoItsRoomAndAWindowStaysInItsWall() {
        fun fine(kind: OpeningKind): Rect {
            val opening = PlanOpening("opening", kind, "Opening", 300, 80)
            // The room lies to the left of its wall, here above it.
            val wall = PlanWall("wall", PlanPoint(0, 0), PlanPoint(400, 0), listOf(opening))
            return paths(walls = listOf(wall)).fine.getBounds()
        }
        val (left, right) = floor.left + 300 to floor.left + 380
        assertBox(Rect(left, floor.bottom - 80, right, floor.bottom), fine(OpeningKind.DOOR))
        assertBox(Rect(left, floor.bottom - 2, right, floor.bottom + 2), fine(OpeningKind.WINDOW))
        assertEquals(Rect.Zero, fine(OpeningKind.GAP))
    }

    /** A tool may write the openings of a wall in any order. */
    @Test
    fun aWallIsOpenAtEachOfItsOpenings() {
        val openings =
            listOf(300 to 80, 100 to 50).map { (start, width) ->
                PlanOpening("$start", OpeningKind.GAP, "Gap", start, width)
            }
        val wall = PlanWall("wall", PlanPoint(0, 200), PlanPoint(400, 200), openings)
        val picture = ImageBitmap(600, 455)
        val pen =
            Paint().apply {
                style = PaintingStyle.Stroke
                strokeWidth = 4f
            }
        Canvas(picture).drawPath(paths(walls = listOf(wall)).walls, pen)
        val seen = picture.toPixelMap()
        val solid =
            listOf(50, 125, 200, 340, 390).filter { along ->
                layout.toPicture(PlanPoint(along, 200)).let { seen[it.x.toInt(), it.y.toInt()] }.alpha > 0.5f
            }
        assertEquals(listOf(50, 200, 390), solid)
    }

    @Test
    fun aCameraSeesToWhereItLooksAndNotThroughAWall() {
        fun sees(
            facing: Int,
            walls: List<PlanWall> = emptyList(),
        ): Rect {
            val look = PlanLook(facing, 60, reach = 100)
            val eye = PlanMark("eye", MarkKind.CAMERA, "Camera", listOf(PlanPoint(200, 200)), look)
            return paths(walls, listOf(eye)).sights.getBounds()
        }
        val eye = layout.toPicture(PlanPoint(200, 200))
        assertBox(Rect(eye.x - 50, eye.y - 100, eye.x + 50, eye.y), sees(0))
        assertBox(Rect(eye.x, eye.y - 50, eye.x + 100, eye.y + 50), sees(90))
        assertBox(Rect(eye.x - 50, eye.y, eye.x + 50, eye.y + 100), sees(180))
        val wall = PlanWall("wall", PlanPoint(240, 0), PlanPoint(240, 400))
        assertEquals(eye.x + 40, sees(90, listOf(wall)).right, 2f)
    }

    @Test
    fun theArrowPointsNorthWhereverNorthIs() {
        for ((north, way) in mapOf(
            0 to Offset(0f, -1f),
            90 to Offset(1f, 0f),
            180 to Offset(0f, 1f),
            270 to Offset(-1f, 0f),
        )) {
            val plan = FloorPlan("plan", PlanFrame(400, 400, north), emptyList())
            val density = Density(1f)
            val names = TextStyle(fontSize = 12.sp)
            val fonts = createFontFamilyResolver(RuntimeEnvironment.getApplication())
            val measure = TextMeasurer(fonts, LocaleList("en"), density, LayoutDirection.Ltr)
            val pen = PlanPen(density, measure, ColorTokens.Dark, names)
            val size = Size(600f, 600f)
            val signs = PlanSigns(plan, emptyList(), pen.sizes, size)
            val picture = ImageBitmap(600, 600)
            CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(picture), size) {
                plan(plan, signs, PlanPaths(plan, signs.layout, pen.pane), pen)
            }
            val seen = picture.toPixelMap()
            val foot = Offset(signs.north.right - pen.arm * 2, signs.north.center.y)
            val inked =
                listOf(way, -way).map {
                    val at = foot + it * (pen.arm * 1.2f)
                    seen[at.x.toInt(), at.y.toInt()].alpha > 0.5f
                }
            assertEquals("north at $north", listOf(true, false), inked)
        }
    }
}
