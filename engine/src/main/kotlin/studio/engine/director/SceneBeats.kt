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

/**
 * In a conversation the lines do not wait for the reader, he is behind them. Only a question waits until he has caught up:
 * with what came before his eyes, and with what lay unread in the place that he opens.
 */
internal fun Playback.owe(
    context: Ctx,
    item: Item,
) {
    unseen[context] = (unseen[context] ?: ZERO_MS) + readingAll(context, item)
}

/** What a scene shows of something that happens in it. */
internal fun Item.Pill.sceneWords(): String? = WORDS.firstNotNullOfOrNull { event.fields[it]?.ifBlank { null } }

/** Until when he reads once he looks at [context]. Whoever taps the next line on has read the ones before it. */
internal fun Playback.readUntil(context: Ctx): Long {
    val reading = pacing.scale(unseen.remove(context) ?: return current.readUntilMs, paceNow())
    val behind = if (skipping) ZERO_MS else current.readUntilMs
    return if (paceNow() == Pace.INSTANT) ZERO_MS else maxOf(behind, clock.monotonicMs()) + reading
}

internal fun Playback.readingLeft(): Long {
    if (!asksWithATool || current.readUntilMs == ZERO_MS) return Long.MAX_VALUE
    return (current.readUntilMs - clock.monotonicMs()).coerceAtLeast(ZERO_MS)
}

internal fun Playback.endReading() {
    if (readingLeft() == ZERO_MS) current = current.copy(readUntilMs = ZERO_MS)
}

private fun Playback.readingAll(
    context: Ctx,
    item: Item,
): Long =
    when {
        item is Item.Bubble && item.from == player -> ZERO_MS

        item is Item.Bubble -> pacing.readingFor(item.body.words())

        // A scene waits for each of its beats itself, a card in a chat only lets them follow each other.
        item is Item.Narration && context != OpContext.InScene -> item.beats.sumOf(pacing::readingFor)

        else -> readingAfter(item)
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
