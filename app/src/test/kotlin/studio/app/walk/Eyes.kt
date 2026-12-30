package studio.app.walk

import androidx.compose.ui.geometry.Rect
import studio.engine.director.DirectorMode
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack

/**
 * They read a conversation while it is told. The story of the phone can be right and its glass still tell another one, and
 * no answer would ever show it. So they look at what the finger never touches: each line stands there, in its order, on the
 * side of whoever said it, in an ink that can be read.
 */
internal class Eyes(
    private val glass: Glass,
    title: TitlePack,
) {
    private val me =
        title.cast.contacts
            .firstOrNull { it.kind == ContactKind.ME }
            ?.id

    /** What is said in a call is not written under each other, and on a page the newest stands first. */
    private val calls =
        title.cast.threads
            .filter { it.kind == ThreadKind.CALL || title.isPage(it) }
            .mapTo(mutableSetOf()) { it.id }
    private var newest: Item? = null
    private var looks = NONE
    private var read: Item? = null

    /** Whose side and ink have been seen. Nobody looks twice. */
    private val known = mutableSetOf<Item>()

    /** Reads when nothing new has come for a moment. What still slides in is nobody's fault. */
    fun look(now: SessionState) {
        val rows = now.rows() ?: return
        val last = rows.lastOrNull() ?: return
        looks = if (last == newest) looks.inc() else NONE
        newest = last
        if (looks >= STILL && last != read) read(now, rows)
    }

    /** The story waits. Whatever has come last gets the time to slide in. */
    fun rest(now: SessionState) {
        val rows = now.rows() ?: return
        if (rows.isEmpty() || rows.last() == read) return
        glass.pause(ARRIVED)
        read(now, rows)
    }

    private fun SessionState.rows(): List<Item>? =
        (director.focus as? OpContext.InThread)?.takeIf { it.id !in calls }?.let(view::items)

    private fun read(
        now: SessionState,
        rows: List<Item>,
    ) {
        read = rows.last()
        val lines = rows.filter { it.said != null }
        val shown = glass.shown
        // A sheet, a lock or a phone that is just handed over lies over all of it.
        if (shown.none { Can.SCROLL in it.can }) return
        val drawn = lines.on(shown)
        val between = lines.dropWhile { it !in drawn }.dropLastWhile { it !in drawn }
        between.firstOrNull { it !in drawn }?.let { throw untold(it) }
        // While the story is told nothing lies over the chat. A question may cover all of it.
        val open = now.director.mode == DirectorMode.REVEALING || drawn.isNotEmpty()
        rows.last().takeIf { open && it.said != null && it !in drawn }?.let(::seek)
        val width = shown.maxOf { it.bounds.right }
        val new = drawn.filter { (line, thing) -> thing.isWhole && known.add(line) }
        new.forEach { (line, thing) -> stands(line, thing, width) }
        val pale = new.filter { (line, thing) -> thing.isFaint(line) }.keys
        if (pale.isNotEmpty()) lookAgain(pale, lines)
    }

    /** What is told fades in, a page of it line by line. A line that is pale once it can have arrived stays pale. */
    private fun lookAgain(
        pale: Set<Item>,
        lines: List<Item>,
    ) {
        glass.pause(ARRIVED)
        val drawn = lines.on(glass.shown).filterValues { it.isWhole }
        pale.firstOrNull { drawn[it]?.isFaint(it) == true }?.let {
            throw Lost("Row ${it.seq} is there and cannot be read")
        }
        // What has rolled away or is covered by now was never weighed. The next look takes it up again.
        if (known.removeAll(pale - drawn.keys)) read = null
    }

    /** It may stand further down, when he has just looked for something above. A chat rolls towards its newest line. */
    private fun seek(line: Item) {
        repeat(PAGES) {
            val shown = glass.shown
            if (shown.any { it.tells(line) }) return
            val chat = shown.filter { Can.SCROLL in it.can }.maxByOrNull { it.bounds.height } ?: return
            val ended = !glass.scroll(chat, -chat.bounds.height)
            if (ended && glass.shown.none { it.tells(line) }) throw untold(line)
        }
    }

    private fun untold(line: Item) = Lost("Row ${line.seq} has been told and does not stand in the chat")

    private fun stands(
        line: Item,
        thing: Seen,
        width: Float,
    ) {
        val from = (line as? Item.Bubble)?.from ?: return
        if ((width - thing.bounds.right < thing.bounds.left) != (from == me)) {
            throw Lost("Row ${line.seq} stands on the side of somebody who has not said it")
        }
    }

    /** What rolls out under the edge shows only a strip of itself. */
    private val Seen.isWhole get() = bounds.height >= WHOLE

    private fun Seen.isFaint(line: Item) = glass.ink(if (line is Item.Bubble) bounds.start() else bounds) < READABLE

    /** From the newest line upwards, each at the next place above. The rest has rolled off the glass. */
    private fun List<Item>.on(shown: List<Seen>): Map<Item, Seen> {
        var above = shown
        return buildMap {
            for (line in asReversed()) {
                val place = above.indexOfLast { it.tells(line) }
                if (place < NONE) continue
                put(line, above[place])
                above = above.take(place)
            }
        }
    }

    /** A quotation and an answer say the same words, and both are buttons. */
    private fun Seen.tells(line: Item): Boolean {
        val said = line.said ?: return false
        return role == null && words.any { it == said || it.startsWith("$said, ") }
    }

    /** What is written there word for word: a message, or the first sentence of what is told between them. */
    private val Item.said: String?
        get() =
            when (this) {
                is Item.Bubble -> (body as? Body.Text)?.text
                is Item.Narration -> beats.firstOrNull().takeIf { forwardedCount == null }
                else -> null
            }

    /** Where every line of a message begins. The time and the ticks stand at the other end. */
    private fun Rect.start() = Rect(left + EDGE, top + EDGE, left + maxOf(width / START, LETTERS), bottom - EDGE)

    private companion object {
        const val NONE = 0
        const val STILL = 2
        const val ARRIVED = 704L
        const val READABLE = 3f
        const val EDGE = 8f
        const val WHOLE = 20f
        const val START = 3
        const val LETTERS = 28f
        const val PAGES = 20
    }
}
