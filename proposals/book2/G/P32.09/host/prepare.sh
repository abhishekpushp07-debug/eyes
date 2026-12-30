#!/usr/bin/env bash
set -euo pipefail
src="$1/engine/src/main/kotlin/studio/engine/director/Playback.kt"
[[ $(git hash-object "$src") == 69e23e636931498f654196bf099eae16dc17bd63 ]]
receipts="${src%/*}/Receipts.kt"
[[ $(git hash-object "$receipts") == 3f96c5d08493852eeb2d017e4e5b016d7a164011 ]]
{
    sed '/RECEIPT_METHODS/,$d' host/Playback.kt.in
    sed -n '/^    val nextDelayMs:/,/^    fun typing(/{ /fun typing(/!p; }' "$receipts" | sed 's/^/    /'
    sed -n '/^    private companion object/,$p' "$receipts" | sed '/^}/,$d;s/^/    /'
    sed -n '/RECEIPT_METHODS/,/HOST_METHODS/{ /METHODS/!p; }' host/Playback.kt.in
    sed -n '/^    fun interrupt()/,/^    private fun drain()/{ /private fun drain()/!p; }' "$src" |
        sed '/^        job.cancel()$/d; /^        elapse(.*started.*$/a\
        job.cancel()
        s/fun interrupt()/fun interrupt(pausedAt: Long? = null)/;s/clock.monotonicMs() - started/(pausedAt ?: clock.monotonicMs()) - started/'
    sed -n '/^    fun pump(/,/if (timer != null || current.mode == DirectorMode.PAUSED) return/p' "$src"
    sed 's/^/        /' host/ViewPump.kt.inc
    sed -n '/^        if (duration == Long.MAX_VALUE) return/,$p' "$src" |
        sed 's/started = clock.monotonicMs()/started = viewing.timerStart()/;s/sleeper.sleep(duration)/selectedSleeper.sleep(duration)/;s/elapse(duration)/elapse(viewing.wakeElapsed(started, duration))/'
    sed -n '/^internal class ReceiptCountdown/,$p' "$receipts" | sed 's/context: Ctx/context: Int/'
} > "$2/Playback.kt"
