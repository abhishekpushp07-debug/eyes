package studio.apps.evidence.clip

import studio.media.video.api.ClipRef
import studio.script.model.ir.Moment
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import kotlin.math.abs

// Shared board, picker and proof data. A null selection denotes the whole clip.
internal class ClipPin private constructor(
    val selection: Target?,
    val opening: ClipResume,
    val marked: IntRange?,
    val stillFrame: Int,
) {
    // Completed hundredths, just as on the step controls. Never seek to the rounded time.
    val hundredths: Long = opening.frame * 100L / opening.clip.fps

    companion object {
        fun create(clip: ClipRef, selection: Target?, stills: IntArray): ClipPin? {
            if (clip.fps <= 0 || clip.frameCount <= 0 || stills.isEmpty()) return null
            val frames = 0 until clip.frameCount
            val frame = when (selection) {
                null -> 0
                is Moment -> {
                    if (selection.clip != clip.assetId || selection.frame !in frames) return null
                    selection.frame
                }
                is Stretch -> {
                    if (selection.clip != clip.assetId || selection.from !in frames ||
                        selection.to !in selection.from until clip.frameCount
                    ) return null
                    selection.from
                }
                else -> return null
            }
            // Earlier still wins a tie. Keep just the frame number, never the caller's array.
            var nearest = -1
            for (still in stills) {
                if (still !in frames) return null
                if (nearest == -1 || abs(still - frame) < abs(nearest - frame) ||
                    (abs(still - frame) == abs(nearest - frame) && still < nearest)
                ) nearest = still
            }
            val range = (selection as? Stretch)?.let { it.from..it.to }
            return ClipPin(selection, ClipResume(clip, frame), range, nearest)
        }
    }
}
