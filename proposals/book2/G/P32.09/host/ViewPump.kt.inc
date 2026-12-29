val duration = viewing.pump(
    this,
    canDrain = {
        !awaitingGate() && waitMs == ZERO_MS && !midLock &&
            current.mode != DirectorMode.ENDED && current.mode != DirectorMode.WAITING_FOCUS
    },
    visible = { visibleKey() },
    instant = { current.pace == Pace.INSTANT },
    afterStep = { if (skipping && !fixed) waitMs = ZERO_MS },
    otherDelay = { minOf(nextWait(), receipts.nextDelayMs ?: Long.MAX_VALUE, presence.nextDelayMs) },
)
skipping = false
