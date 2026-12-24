package studio.engine

import studio.engine.session.TitleSession
import studio.engine.vm.WorldHash

/** Temporary private test class only. Exposes neither a world nor any story content. */
public object SessionDigest {
    public fun current(session: TitleSession): String = WorldHash.of(session.world)
    public fun accepted(session: TitleSession): Int = session.journal.inputs.size
}
