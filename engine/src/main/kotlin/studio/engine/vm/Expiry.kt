package studio.engine.vm

/** Main-line boundaries are checked before dispatch, including the destination of a forward jump. */
internal fun Execution.expire(ending: Boolean = false) {
    val pending = world.pending
    if (pending.optional.isEmpty() && pending.offers.isEmpty()) return
    val pc = world.cursor.pc
    for (index in pending.optional) {
        val end = pack.interactions.getOrNull(index)?.closesAt
        if (ending || end.reached(pc)) close(index, CloseReason.EXPIRED)
    }
    var offers = pending.offers
    for ((pin, offer) in pending.offers) {
        if (ending || offer.until.reached(pc)) offers = offers.removing(pin)
    }
    if (offers !== pending.offers) world = world.copy(pending = world.pending.copy(offers = offers))
}

private fun Int?.reached(pc: Int): Boolean = this != null && pc >= this
