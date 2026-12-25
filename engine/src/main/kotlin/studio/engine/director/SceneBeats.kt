package studio.engine.director

import kotlinx.collections.immutable.persistentListOf
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.script.model.ir.OpContext

/** Keep the VM cursor and full narration hidden until its last beat is actually displayed. */
internal fun Playback.enqueueSceneBeats(
    context: Ctx,
    item: Item,
) {
    if (context != OpContext.InScene || item !is Item.Narration) return
    for (index in FIRST_BEAT until item.beats.lastIndex) {
        queue.add {
            val scene = current.scene
            if (scene != null && scene.partialBeats.size == index) {
                current = current.copy(scene = scene.copy(partialBeats = scene.partialBeats.adding(item.beats[index])))
                skipping = false
                waitMs = pacing.scale(profile.bubbleGapMs, current.pace)
            }
        }
    }
}

/** Background delivery, history and instant replay always publish the original whole row. */
internal fun Playback.enqueueThreadBeats(
    context: Ctx,
    item: Item,
) {
    if (context !is OpContext.InThread || item !is Item.Narration || item.forwardedCount != null) return
    for (index in FIRST_BEAT until item.beats.lastIndex) {
        queue.add {
            val shown = current.threadBeats?.released ?: persistentListOf()
            if (shown.size == index && current.canShowBeats(context)) {
                val next = DirectorState.ThreadBeats(context.id, shown.adding(item.beats[index]))
                current = current.copy(threadBeats = next)
                skipping = false
                waitMs = pacing.scale(profile.bubbleGapMs, current.pace)
            }
        }
    }
}

private fun DirectorState.canShowBeats(context: Ctx): Boolean = focus == context && !locked && pace != Pace.INSTANT

/** Publishing the complete item and retiring the partial prefix are one state change. */
internal fun SceneStarts.completeBeats(): SceneStarts =
    if (partialBeats.isEmpty()) this else copy(partialBeats = persistentListOf())

private const val FIRST_BEAT = 0

private const val MIN_SCENE_MS = 2_500L

internal fun Playback.sceneExitMs(pace: Pace): Long =
    if (pace == Pace.INSTANT) ZERO_MS else pacing.scale(profile.ceilMs, pace).coerceAtLeast(MIN_SCENE_MS)

/** Give the last row its own reading time, even when the place or a pin is all there is. */
internal fun Playback.enqueueSceneExit(
    context: Ctx,
    item: Item,
) {
    if (context == OpContext.InScene && item !is Item.SceneHeader) return
    queue.add {
        if (current.scene != null) {
            current = current.copy(mode = DirectorMode.REVEALING)
            readingScene = true
            waitMs = sceneExitMs(current.pace)
            queue.addFirst { readingScene = false }
        }
    }
}
