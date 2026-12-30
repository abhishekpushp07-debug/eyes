package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.phone.holds
import studio.engine.session.TitleSession
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext

/** The pill gives a conversation away. Until it is on the screen there is nothing to open, whoever asks. */
internal fun Watching.seen(pill: Int): Watch.Seen? = given(pill)?.let { evening(it, scrolled = false) }

/** The windows of every evening are worked out from that evening alone. Only scrolling up reaches back over the days. */
internal suspend fun Watching.before(
    owner: TitleSession,
    pill: Int,
): PersistentList<Watch.Seen> {
    val eyes = given(pill) ?: return persistentListOf()
    val evenings = owner.evenings(frame).map { it.watching() ?: Watching(it, emptyList()) }
    val later = (evenings.drop(FIRST) + this).map { evening -> evening.windows(eyes).any { it.scrolls } }
    return evenings
        .mapIndexed { index, evening -> evening.evening(eyes, scrolled = later.drop(index).any { it }) }
        .toPersistentList()
}

/** Who reads what. */
private class Eyes(
    val reader: ContactId,
    val thread: ThreadId,
)

private fun Watching.given(pill: Int): Eyes? {
    val row = frame.view.pills("watch.seen").firstOrNull { it.seq == pill }
    val fields = row?.event?.fields ?: return null
    val reader = rules.firstOrNull { it.id == fields["rule"] }?.reader ?: return null
    val chats =
        frame.view.raw.cast.threads
            .filter { frame.view.holds(OpContext.InThread(it.id)) }
    return chats.firstOrNull { it.id.value == fields["thread"] }?.let { Eyes(reader, it.id) }
}

private fun Watching.windows(eyes: Eyes): List<Window> = windows(eyes.thread).filter { it.rule.reader == eyes.reader }

private fun Watching.evening(
    eyes: Eyes,
    scrolled: Boolean,
): Watch.Seen {
    val windows = windows(eyes)
    val rows = frame.view.items(OpContext.InThread(eyes.thread))
    return Watch.Seen(frame.episode.episode, eyes.thread, eyes.reader, rows) { row ->
        windows.any { it.read(row) } || (scrolled && !row.deleted)
    }
}

private const val FIRST = 1
