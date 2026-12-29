package studio.engine.field

import studio.engine.session.SessionState
import studio.engine.vm.Execution
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Moment
import studio.script.model.ir.OpContext
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldTable
import studio.script.model.story.Order
import studio.script.model.story.bestPicture
import studio.script.model.story.opensMs

/** A picture he brought back from a watch: where and when he took it, and what can be seen on it. */
internal class KeptPicture(
    brief: FieldBrief.Watch,
    sight: FieldBrief.Sight,
    from: StoryInstant?,
) {
    val at: StoryInstant? = from?.plus(brief.sights.opensMs(brief.fps).getValue(sight.frame) / MINUTE_MS)
    private val taken = listOfNotNull(brief.place, at?.clock?.format())
    val label: String = taken.joinToString(SEPARATOR)
    val words: String = (taken + sight.line).joinToString(SEPARATOR)
    val body: Body = Body.Media(PHOTO, caption = sight.line, assets = listOfNotNull(sight.still))

    private companion object {
        const val MINUTE_MS = 60_000L
        const val PHOTO = "photo"
        const val SEPARATOR = " · "
    }
}

/**
 * The best picture of the watch is his own from now on, and he may lay it before somebody later. It lies at the last line
 * before he went out, as a frame of a clip lies at its post. Null in any other scene, and where he kept nothing.
 */
internal fun Execution.bestPicture(input: Input.Submit): PlayerPin? {
    val picture = Order.of(input.target)?.let { pack.fieldScene(input.interaction)?.bestPicture(it) } ?: return null
    val thread = (world.pending.attempt(input.interaction).context as? OpContext.InThread)?.id ?: return null
    val line = world.threads[thread]?.items?.lastOrNull { it is Item.Bubble } ?: return null
    return PlayerPin(thread, line.seq, world.episode.episode, picture)
}

/** What [pin] holds, if it came out of a watch of this evening. */
internal fun SessionState.keptPicture(pin: PlayerPin): KeptPicture? {
    val picture = pin.part as? Moment ?: return null
    val move = Order.Move(picture.clip.value, picture.frame.toString())
    val scenes = view.pack?.let(FieldTable.TABLE::of)?.scenes.orEmpty()
    return scenes.firstNotNullOfOrNull { (ask, scene) ->
        val brief = scene.brief as? FieldBrief.Watch ?: return@firstNotNullOfOrNull null
        val answer = view.raw.pending.attempt(ask).answers.lastOrNull() ?: return@firstNotNullOfOrNull null
        if (move !in answer.given?.let(Order::of)?.moves.orEmpty()) return@firstNotNullOfOrNull null
        val sights = brief.sights.sortedBy { it.frame }
        (sights.lastOrNull { it.frame <= picture.frame } ?: sights.firstOrNull())?.let {
            KeptPicture(brief, it, answer.clock)
        }
    }
}
