package studio.surfaces.film

import studio.script.model.story.WallSpec
import studio.surfaces.wall.WallState

/** What he has done at a wall, in values that Android can write down: the clocks he has set, and how he looks at it. */
internal fun WallState.save(): List<Any?> {
    val clocks = wall.feeds.filter { clock.shift(it) != opened.shift(it) }.associate { it.id to clock.shift(it) }
    return listOf(wall.id, clocks, front.id, place, marked?.from)
}

internal fun List<Any?>.isAbout(wall: WallSpec): Boolean = first() == wall.id

internal fun WallState.setClocks(saved: List<Any?>) {
    val clocks = saved[CLOCKS] as Map<*, *>
    for (feed in wall.feeds) (clocks[feed.id] as Long?)?.let { set(feed, it) }
}

/** It stands as he left it. A hole that he had marked is found by its beginning. */
internal fun WallState.standAs(saved: List<Any?>) {
    val (front, place, hole) = saved.drop(LOOK)
    wall.feeds.firstOrNull { it.id == front }?.let(::bring)
    go(place as Long)
    lanes.holes.firstOrNull { it.from == hole }?.let(::mark)
}

private const val CLOCKS = 1
private const val LOOK = 2
