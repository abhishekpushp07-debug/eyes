package studio.engine.sitting

import studio.kernel.StoryInstant
import studio.script.model.ir.Target

/**
 * One answer of the player: what he handed in, the number the next row was to get, and the hour. Time that ran out is an
 * answer too, and its [option] says nothing. The machine's own class takes the place of this one.
 */
internal class Answered(
    val option: Int,
    val item: Target?,
    val seq: Int,
    val clock: StoryInstant?,
)
