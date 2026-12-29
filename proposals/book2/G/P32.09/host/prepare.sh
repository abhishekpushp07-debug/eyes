#!/usr/bin/env bash
set -euo pipefail
src="$1/engine/src/main/kotlin/studio/engine/director/Playback.kt"
[[ $(git hash-object "$src") == 69e23e636931498f654196bf099eae16dc17bd63 ]]
{
    sed '/\/\/ HOST_METHODS/,$d' host/Playback.kt.in
    sed -n '/^    fun interrupt()/,/^    private fun drain()/{ /private fun drain()/!p; }' "$src"
    sed -n '/^    fun pump(/,/if (timer != null || current.mode == DirectorMode.PAUSED) return/p' "$src"
    sed 's/^/        /' host/ViewPump.kt.inc
    sed -n '/^        if (duration == Long.MAX_VALUE) return/,$p' "$src"
} > "$2/Playback.kt"
