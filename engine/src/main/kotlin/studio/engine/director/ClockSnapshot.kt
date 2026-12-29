package studio.engine.director

import kotlinx.serialization.Serializable

/**
 * What the player had left when the phone was put away. Milliseconds of [TimePolicy.Standard], rounded up: the policy is a
 * setting and may be another one when the save is opened. A question at 0 has run out and says so as soon as it is back.
 */
@Serializable
public data class ClockSnapshot(
    /** The open question with a time of its own, by its interaction. */
    val question: Int? = null,
    val questionMs: Long = 0,
    /** The stretch in real time, by the instruction where it began. */
    val stretch: Int? = null,
    val stretchMs: Long = 0,
)
