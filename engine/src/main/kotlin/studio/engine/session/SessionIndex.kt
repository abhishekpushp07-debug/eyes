package studio.engine.session

import studio.engine.vm.Step

/** A fold over the steps of one playback. Only the actor writes, always before it publishes the frame. */
internal interface SessionIndex {
    /** A restored session brings its replayed fold in [boot]. A fresh one starts from [step]. */
    fun begin(
        playback: Long,
        step: Step,
        boot: Restored?,
    )

    fun append(step: Step)

    fun clear()
}
