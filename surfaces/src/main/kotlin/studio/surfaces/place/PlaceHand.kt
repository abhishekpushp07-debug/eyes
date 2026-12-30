package studio.surfaces.place

import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.drawscope.DrawScope
import studio.render.scene3d.api.PlaceSight
import studio.render.scene3d.api.ScenePoint
import studio.ui.phone.plan.PlanLayout

/** Between the page that shows a place and what it was opened for. The page draws [state] and judges no touch. */
@Stable
internal interface PlaceHand {
    val state: PlaceState

    /** What a picture shows him from close by: both ends of his tape and the end of the old length on it. */
    val near: List<ScenePoint> get() = emptyList()

    fun change(state: PlaceState)

    /** The names under a finger, the one in front first. None when there was nothing. */
    fun touch(names: List<String>)

    /** What he chose and what his tape says, over the model, a round and a still. */
    fun DrawScope.over(sight: PlaceSight)

    /** The same on the drawing of a floor. */
    fun DrawScope.over(layout: PlanLayout)
}
