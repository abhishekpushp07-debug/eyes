package studio.engine.director

import kotlinx.collections.immutable.persistentListOf
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.script.model.ir.OpContext
import studio.script.model.ir.words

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
                val beat = item.beats[index]
                current = current.copy(scene = scene.copy(partialBeats = scene.partialBeats.adding(beat)))
                skipping = false
                waitMs = pacing.scale(pacing.readingFor(beat).coerceAtLeast(profile.bubbleGapMs), rhythm)
            }
        }
    }
}

/** What the reader needs for this row before the next one may join it in the scene. */
internal fun Playback.readingAfter(item: Item): Long {
    val words =
        when (item) {
            is Item.SceneHeader -> title.places[item.place.value]
            is Item.Narration -> item.beats.lastOrNull()
            is Item.Pill -> item.sceneWords()
            else -> null
        }
    return words?.let(pacing::readingFor) ?: ZERO_MS
}

/** In a conversation the lines do not wait for the reader, he is behind them. Only a question waits until he has caught up. */
internal fun Playback.readOn(item: Item): Long {
    val now = clock.monotonicMs()
    val reading =
        when {
            item !is Item.Bubble -> readingAfter(item)
            item.from == player -> ZERO_MS
            else -> pacing.readingFor(item.body.words())
        }
    readBy = maxOf(readBy, now) + pacing.scale(reading, paceNow())
    return readBy - now
}

/** What a scene shows of something that happens in it. */
internal fun Item.Pill.sceneWords(): String? = WORDS.firstNotNullOfOrNull { event.fields[it]?.ifBlank { null } }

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
                waitMs = pacing.scale(profile.bubbleGapMs, rhythm)
            }
        }
    }
}

private fun DirectorState.canShowBeats(context: Ctx): Boolean = focus == context && !locked && pace != Pace.INSTANT

/** Publishing the complete item and retiring the partial prefix are one state change. */
internal fun SceneStarts.completeBeats(): SceneStarts =
    if (partialBeats.isEmpty()) this else copy(partialBeats = persistentListOf())

private const val FIRST_BEAT = 0
private val WORDS = listOf("label", "text", "body", "desc")

private const val MIN_SCENE_MS = 2_500L

internal fun Playback.sceneExitMs(pace: Pace): Long {
    if (pace == Pace.INSTANT) return ZERO_MS
    val reading = pacing.scale(profile.ceilMs, pace).coerceAtLeast(MIN_SCENE_MS)
    // Before a lock the mandatory hold already kept this same row on screen.
    val covered = if (progress.hold == ZERO_MS) ZERO_MS else pacing.scale(profile.endHoldMs, pace)
    return (reading - covered).coerceAtLeast(ZERO_MS)
}

/** Give the last row its own reading time, even when the place or a pin is all there is. */
internal fun Playback.readScene() {
    unreadMs = ZERO_MS
    if (current.scene == null) return
    current = current.copy(mode = DirectorMode.REVEALING)
    fixed = false
    readingScene = true
    waitMs = sceneExitMs(rhythm)
    queue.addFirst { readingScene = false }
}
