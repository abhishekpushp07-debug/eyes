@file:Suppress("MagicNumber") // A room in metres, pixels of a 3:4 picture and seconds.

package studio.render.scene3d

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import studio.kernel.AssetId
import studio.render.scene3d.api.PlaceHold
import studio.render.scene3d.api.PlaceLevel
import studio.render.scene3d.api.PlaceScene
import studio.render.scene3d.api.PlaceSight
import studio.render.scene3d.api.PlaceStand
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.api.ScenePoint
import studio.render.scene3d.camera.PlaceCamera

/** Six by four metres and two levels. Stand a is at the lower wall and looks at the upper one, b looks back. */
internal val room =
    PlaceScene(
        AssetId("room"),
        ScenePoint(6.0, 5.0, 4.0),
        listOf(PlaceLevel("low", 0.0, 2.5), PlaceLevel("high", 2.5, 2.5)),
        listOf(
            PlaceStand("a", ScenePoint(3.0, 1.5, -0.5), 0.0),
            PlaceStand("b", ScenePoint(3.0, 1.5, -3.5), 180.0),
            PlaceStand("c", ScenePoint(1.0, 4.0, -2.0), 90.0),
        ),
        listOf(
            PlaceHold("near", ScenePoint(3.0, 1.5, -2.0), 0.2),
            PlaceHold("far", ScenePoint(3.0, 1.5, -3.0), 0.2),
            PlaceHold("side", ScenePoint(5.5, 1.5, -0.5), 0.3),
        ),
    )

internal const val WIDTH = 300.0
internal const val HEIGHT = 400.0
internal const val EDGE = 1e-6
internal val middle = ScenePoint(3.0, 2.5, -2.0)

internal fun camera() = PlaceCamera(room).apply { picture(WIDTH, HEIGHT) }

internal fun at(stand: String) = camera().apply { goAndArrive(PlaceView.Inside(stand)) }

internal fun PlaceCamera.goAndArrive(view: PlaceView) {
    go(view)
    assertTrue(advance(0.44))
    assertFalse(advance(0.01))
}

internal fun PlaceCamera.frames(seconds: Double): Int = generateSequence { advance(seconds) }.takeWhile { it }.count()

internal fun PlaceSight.holds(points: List<ScenePoint>): Boolean =
    points.all { point -> project(point)?.let { it.x in -EDGE..1 + EDGE && it.y in -EDGE..1 + EDGE } == true }

internal fun corners(): List<ScenePoint> =
    listOf(0.0, 6.0).flatMap { x ->
        listOf(0.0, 5.0).flatMap { y -> listOf(0.0, -4.0).map { ScenePoint(x, y, it) } }
    }
