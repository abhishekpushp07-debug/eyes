@file:Suppress("MagicNumber") // A room in metres.

package studio.render.scene3d

import studio.kernel.AssetId
import studio.render.scene3d.api.PlaceHold
import studio.render.scene3d.api.PlaceLevel
import studio.render.scene3d.api.PlaceScene
import studio.render.scene3d.api.PlaceStand
import studio.render.scene3d.api.ScenePoint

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
