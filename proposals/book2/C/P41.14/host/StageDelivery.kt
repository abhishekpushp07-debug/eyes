package studio.render.fx.safety

import studio.engine.director.RealtimeRun
import studio.platform.a11y.SystemComfort
import studio.platform.a11y.effective
import studio.platform.settings.ReduceMotion
import studio.platform.settings.SettingsStore
import studio.render.fx.stream.StreamEffects.Cue
import studio.render.fx.stream.StreamEffects.Frame

/** Host-side draft. One opening on one serial director. Both views draw the same returned frame. */
internal class StageDelivery(private val run: RealtimeRun) {
    /** The binding supplies each visible effect in order. One item can reveal several effects. */
    class Event(val ordinal: Int, val cue: Cue, val reveal: RealtimeRun.Reveal)

    private var selected: Host? = null
    private var stage: FlashStage? = null
    private var current: Event? = null

    fun attach(
        owner: RealtimeRun.Host, settings: SettingsStore, phone: SystemComfort,
        reduceFlashes: () -> Boolean? = { null }
    ): Host? {
        if (!run.current(owner)) return null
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
            fun active() = selected === this && run.current(owner, sample)
            if (reading || !active()) return null
            val last = current
            if (event != null && event !== last) {
                if (event.ordinal == last?.ordinal) {
                    if (event.reveal !== last.reveal || event.cue != last.cue) return null
                } else if (event.ordinal < 0 || event.ordinal != (last?.ordinal ?: -1) + 1 ||
                    run.journal().none { it === event.reveal }) return null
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
            val next = event ?: last ?: return retained.shown
            val shown = retained.sample(policy, next.ordinal, next.cue, next.reveal.activeMs, sample.activeMs)
                ?: return null
            current = next
            return shown
        }
    }
}
