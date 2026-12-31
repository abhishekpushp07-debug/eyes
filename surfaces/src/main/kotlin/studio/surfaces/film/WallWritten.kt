package studio.surfaces.film

import studio.script.model.story.WallSpec
import studio.surfaces.wall.WallState

/** What he has done at a wall, in values that Android can write down: the clocks he has set, and how he looks at it. */
internal fun WallState.save(): List<Any?> {
    val clocks = wall.feeds.filter { clock.shift(it) != opened.shift(it) }.associate { it.id to clock.shift(it) }
    return listOf(wall.id, clocks, front.id, place, marked?.from)
}

internal fun List<*>.isAbout(wall: WallSpec): Boolean = firstOrNull() == wall.id

internal fun WallState.setClocks(saved: List<*>) {
    val clocks = saved.at<Map<*, *>>(CLOCKS).orEmpty()
    for (feed in wall.feeds) (clocks[feed.id] as? Long)?.let { set(feed, it) }
}

/** It stands as he left it. A hole that he had marked is found by its beginning. */
internal fun WallState.standAs(saved: List<*>) {
    wall.feeds.firstOrNull { it.id == saved.at<String>(FRONT) }?.let(::bring)
    saved.at<Long>(PLACE)?.let(::go)
    lanes.holes.firstOrNull { it.from == saved.at<Long>(HOLE) }?.let(::mark)
}

private const val CLOCKS = 1
private const val FRONT = 2
private const val PLACE = 3
private const val HOLE = 4
