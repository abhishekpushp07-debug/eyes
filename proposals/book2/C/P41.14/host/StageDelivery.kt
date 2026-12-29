package studio.render.fx.safety

import studio.engine.director.RealtimeRun
import studio.platform.a11y.SystemComfort
import studio.platform.a11y.effective
import studio.platform.settings.ReduceMotion
import studio.platform.settings.SettingsStore
import studio.render.fx.stream.StreamEffects.Cue
import studio.render.fx.stream.StreamEffects.Frame

/** Bind both reads to one serial director for this opening. Both views draw the same returned frame. */
internal class StageDelivery(
    private val latest: (RealtimeRun.Host) -> RealtimeRun.Checkpoint?,
    private val reveals: () -> List<RealtimeRun.Reveal>
) {
    constructor(run: RealtimeRun) : this(
        { owner -> if (run.current(owner)) run.checkpoint() else null },
        { run.journal().filterIsInstance<RealtimeRun.Reveal>() }
    )

    /** The binding supplies each visible effect in order. One item can reveal several effects. */
    class Event(val ordinal: Int, val cue: Cue, val reveal: RealtimeRun.Reveal)

    // A transfer can rebuild every reveal. Only its position within the same committed opening survives.
    private class Committed(val ordinal: Int, val cue: Cue, val position: Int, val atMs: Long)

    private var selected: Host? = null
    private var stage: FlashStage? = null
    private var current: Committed? = null

    fun attach(
        owner: RealtimeRun.Host, settings: SettingsStore, phone: SystemComfort,
        reduceFlashes: () -> Boolean? = { null }
    ): Host? {
        if (latest(owner) == null) return null
        return Host(owner, settings, phone, reduceFlashes).also { selected = it }
    }

    inner class Host internal constructor(
        private val owner: RealtimeRun.Host, private val settings: SettingsStore,
        private val phone: SystemComfort, private val reduceFlashes: () -> Boolean?
    ) {
        private var reading = false

        fun detach() {
            if (selected === this) selected = null
        }

        /** No event refreshes the opening or the last cue at the latest active time. Drop nulls. */
        fun frame(sample: RealtimeRun.Checkpoint, event: Event? = null): Frame? {
            fun active() = selected === this && latest(owner) === sample
            if (reading || !active()) return null
            val last = current
            val next = if (event == null) last else {
                val position = reveals().indexOfFirst { it === event.reveal }
                if (position < (last?.position ?: 0) || event.ordinal < 0) return null
                if (event.ordinal == last?.ordinal) {
                    if (position != last.position || event.cue != last.cue) return null
                    last
                } else {
                    if (event.ordinal != (last?.ordinal ?: -1) + 1) return null
                    Committed(event.ordinal, event.cue, position, event.reveal.activeMs)
                }
            }
            reading = true
            val policy = try {
                val flashes = reduceFlashes()
                if (!active()) return null
                val preference = settings.get(ReduceMotion)
                FlashPolicy(phone.reported.value.effective(ReduceMotion, preference), flashes)
            } finally {
                reading = false
            }
            // An input read can replace this host or advance the checkpoint synchronously.
            if (!active()) return null
            if (last == null && stage?.shown?.freezeField != (policy.noFlashes || policy.reducedMotion)) {
                stage = FlashStage(policy)
            }
            val retained = checkNotNull(stage)
            if (next == null) return retained.shown
            val shown = retained.sample(policy, next.ordinal, next.cue, next.atMs, sample.activeMs)
                ?: return null
            current = next
            return shown
        }
    }
}
