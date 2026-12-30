val duration = viewing.pump(
    this,
    canDrain = {
        !waitingForRecap && !awaitingGate() && waitMs == ZERO_MS && !midLock &&
            current.mode != DirectorMode.ENDED && current.mode != DirectorMode.WAITING_FOCUS
    },
    visible = { visibleKey() },
    instant = { current.pace == Pace.INSTANT },
    afterStep = { if (skipping && !fixed) waitMs = ZERO_MS },
    otherDelay = {
        if (waitingForRecap && !awaitingGate()) Long.MAX_VALUE
        else minOf(nextWait(), receipts.nextDelayMs ?: Long.MAX_VALUE, presence.nextDelayMs)
    },
)
if (waitingForRecap && !awaitingGate()) return
skipping = false
val selectedSleeper = viewing.selectSleeper(sleeper, viewSleeper)
