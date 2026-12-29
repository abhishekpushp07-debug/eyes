package studio.engine.query

import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.world.Item
import studio.engine.world.World
import studio.engine.world.current
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.story.ChannelWords

/**
 * The player has chosen a way in writing, and the story stands at the message with those words: Send was pressed already.
 * Lines that are still arriving do not take them out of the composer. He knows them, so nothing is read ahead.
 * Words that stand in this conversation from before are an ordinary message, and Send is the player's again.
 */
internal fun SessionState.onTheWay(): Watch.OnTheWay? {
    val pack = view.pack ?: return null
    val world = view.raw
    if (status != SessionStatus.PLAYING) return null
    val thread = (world.context as? OpContext.InThread)?.id ?: return null
    val line = world.cursor.current(pack) as? Op.Say ?: return null
    val words = (line.body as? Body.Text)?.text?.takeIf { line.from == world.player } ?: return null
    if (!pack.choseWay(world, thread, words) || saidBefore(thread, words)) return null
    return Watch.OnTheWay(thread, words)
}

private fun EpisodePack.choseWay(
    world: World,
    thread: ThreadId,
    words: String,
): Boolean =
    ChannelWords.TABLE
        .of(this)
        ?.words
        .orEmpty()
        .any { (question, bound) ->
            val chosen = world.pending.attempt(question).settled
            bound == words && chosen != null &&
                Target.Thread(thread) in interactions[question].options[chosen].targets
        }

private fun SessionState.saidBefore(
    thread: ThreadId,
    words: String,
): Boolean =
    view.items(OpContext.InThread(thread)).any {
        it is Item.Bubble && it.from == view.raw.player && (it.body as? Body.Text)?.text == words
    }
