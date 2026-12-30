package studio.app

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.getAllSemanticsNodes

/**
 * Goes on until nothing in [root] moves any more. A finger meets a sheet where it comes to rest, so nobody measures it
 * while it still rises. A screen that never comes to rest is a fault of its own.
 */
internal fun ActivityFrames.untilStill(root: View) {
    var last = root.places()
    var still = MOVING
    repeat(LONGEST) {
        step()
        val now = root.places()
        still = if (now == last) still.inc() else MOVING
        if (still == ENOUGH) return
        last = now
    }
    val moving = root.places().zip(last).filter { (now, before) -> now != before }
    error("The screen never stands still: $moving")
}

/** Every node of every window with the place it has and the part of it that is seen, also of what is still outside. */
private fun View.places(): List<Any> =
    buildList {
        if (!isShown) return@buildList
        if (this@places is RootForTest) {
            measureAndLayoutForTest()
            semanticsOwner.getAllSemanticsNodes(false).mapTo(this) {
                Triple(it.id, it.positionInRoot, it.boundsInRoot)
            }
        }
        if (this@places is ViewGroup) for (index in FIRST until childCount) addAll(getChildAt(index).places())
    }

private const val FIRST = 0
private const val MOVING = 0

/** A sheet stands still for a frame or two before it begins to rise. */
private const val ENOUGH = 3

/** Two seconds. No movement of the phone takes half as long. */
private const val LONGEST = 125
