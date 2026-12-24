package studio.ui.phone.notify

import androidx.compose.runtime.Immutable

@Immutable
internal data class Leading<C : Any>(
    val pill: Arrival<C>? = null,
    val lastNudge: Long? = null,
    val pulse: Boolean = false,
) {
    val homeDot: Boolean get() = pill != null

    fun advance(
        waiting: Arrival<C>?,
        focus: C?,
        banner: Arrival<C>?,
        scrollingHistory: Boolean,
        nudgeId: Long? = null,
    ): Leading<C> {
        val next = waiting?.takeUnless { it.context == focus || it.seq == banner?.seq }
        val fresh = nudgeId != null && (lastNudge == null || nudgeId > lastNudge)
        return Leading(
            pill = next,
            lastNudge = if (fresh) nudgeId else lastNudge,
            pulse = next != null && fresh && !scrollingHistory,
        )
    }

    fun tap(): C? = pill?.context
}
