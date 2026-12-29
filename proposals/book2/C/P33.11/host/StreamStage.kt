package studio.apps.stream

import studio.engine.director.RealtimeRun.Checkpoint
import studio.engine.director.RealtimeRun.Host
import studio.engine.director.RealtimeRun.Reveal
import studio.render.fx.safety.FlashPolicy
import studio.render.fx.safety.FlashStage
import studio.render.fx.stream.StreamEffects.Cue
import studio.render.fx.stream.StreamEffects.Frame

/** One opening on the serial writer. The director owns an append-only journal across transfers. */
internal class StreamStage(
    private val latest: (Host) -> Checkpoint?,
    private val reveals: () -> List<Reveal>,
    private val effects: (Int) -> List<Cue>
) {
    private class Effect(val cue: Cue, val at: Long)

    private var selected: View? = null
    private var stage: FlashStage? = null
    private var consumed = 0
    private var ordinal = -1
    private var current: Effect? = null

    fun attach(owner: Host, policy: () -> FlashPolicy): View? {
        if (latest(owner) == null) return null
        return View(owner, policy).also { selected = it }
    }

    inner class View internal constructor(private val owner: Host, private val policy: () -> FlashPolicy) {
        private var reading = false

        fun detach() {
            if (selected === this) selected = null
        }

        /** Deliver a single frame for both clips. A late batch must pass through every cue boundary first. */
        fun frame(sample: Checkpoint): Frame? {
            fun active() = selected === this && latest(owner) === sample
            if (reading || !active()) return null
            val setting: FlashPolicy
            val count: Int
            val pending: List<Effect>
            reading = true
            try {
                setting = policy()
                if (!active()) return null
                val journal = reveals()
                if (!active()) return null
                count = journal.size
                if (!active() || count < consumed) return null
                pending = if (count == consumed) emptyList() else buildList {
                    for (i in consumed until count) {
                        val reveal = journal[i]
                        if (!active()) return null
                        val cues = effects(reveal.item)
                        if (!active()) return null
                        for (cue in cues) add(Effect(cue, reveal.activeMs))
                        if (!active()) return null
                    }
                }
            } finally {
                reading = false
            }
            val restricted = setting.noFlashes || setting.reducedMotion
            if (current == null && stage?.shown?.freezeField != restricted) stage = FlashStage(setting)
            val retained = checkNotNull(stage)
            fun advance(at: Long): Frame {
                val effect = current ?: return retained.shown
                return checkNotNull(retained.sample(setting, ordinal, effect.cue, effect.at, at))
            }
            for (effect in pending) {
                if (current?.cue == Cue.Cut) break
                advance(effect.at)
                current = effect
                ordinal++
            }
            consumed = count
            return advance(sample.activeMs)
        }
    }
}
