@file:Suppress("MagicNumber")

package studio.engine.social

import studio.engine.CheckedVm
import studio.engine.director.DirectorSnapshot
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.compact
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.kernel.Rng
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.story.Comment
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.Post
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import studio.script.model.story.StoryLine

/** Two evenings on two pages, drawn from [seed], and what somebody would know of them who has read and forgotten nothing. */
internal class Winter(
    seed: Long,
) {
    /** One message, what it hangs on, and every line that gave it words or took them away. */
    @Suppress("LongParameterList")
    class Said(
        val pin: PlayerPin,
        val at: StoryInstant,
        val endsAt: StoryInstant?,
        val on: Said?,
        val id: String,
        words: String,
    ) {
        val wordings = mutableListOf<Pair<PlayerPin, String?>>(pin to words)
        val now: Pair<PlayerPin, String?> get() = wordings.last()
        var downAt: StoryInstant? = null

        /** Minutes since its time was over. Null while it is not, and for what has no end. */
        fun over(now: StoryInstant): Long? = endsAt?.let { now - it }?.takeIf { it >= 0 }
    }

    private var rng = Rng(seed)
    private var minute = day(1, 18).epochMinute
    private val lines = mutableMapOf<PlayerPin, StoryLine>()
    val said = mutableListOf<Said>()
    val packs: List<EpisodePack> = listOf(1, 2).map(::evening)
    val now: StoryInstant get() = StoryInstant(minute)

    /** What the player takes with him, some of it from the first evening. */
    val taken: Set<PlayerPin> =
        said
            .flatMap { it.wordings }
            .filter { it.second != null }
            .map { it.first }
            .filterTo(mutableSetOf()) { draw(4) == 0 }

    /** What he has so far. */
    var kept = emptySet<PlayerPin>()

    /** Whether [one] still stands somewhere in the words of now. A comment goes with what it stands under. */
    private fun stands(one: Said): Boolean {
        val host = one.on ?: one
        if (one.now.second == null || one.now.first in kept) return one.now.second != null
        val down = host.downAt
        val over = host.over(now)
        if (down == null && over == null) return true
        val inTime = if (down != null) one.at <= down else one.on != null || (over ?: 0) < Story.ONE_DAY
        return inTime && host.wordings.any { it.first in kept }
    }

    val standing: List<Said> get() = said.filter(::stands)

    private fun draw(bound: Int): Int {
        val (value, next) = rng.nextInt(bound)
        rng = next
        return value
    }

    private fun <T> List<T>.drawn(): T? = if (isEmpty()) null else this[draw(size)]

    private fun words() = "${WORDS.drawn()} ${WORDS.drawn()}"

    private fun evening(number: Int): EpisodePack {
        val evening = Evening(number)
        repeat(LINES) { evening.next() }
        // A chat he does not open holds the second evening before its end.
        val chat = listOf(Op.Enter(OpContext.InThread(talk)), say("The gate", now, bo)).takeIf { number == 2 }.orEmpty()
        return pack(number, evening.ops + chat + Op.Lock("End", true), evening.table, EditTable(evening.edits))
    }

    private inner class Evening(
        val number: Int,
    ) {
        val ops = mutableListOf<Op>()
        val edits = mutableListOf<Edit>()
        var table = SocialTable()
        private var seq = 0

        /** The next line goes under the heading of [page]. */
        private fun place(page: ThreadId): PlayerPin {
            ops += Op.Enter(OpContext.InThread(page))
            return PlayerPin(page, ++seq, number).also { lines[it] = pc(ops.size, number) }
        }

        fun next() {
            minute += draw(70)
            val host = said.filter { it.on == null }.drawn()
            val alive = said.filter { it.now.second != null }.drawn()
            when (draw(7)) {
                0, 1, 2 -> story(30 + draw(300))
                3 -> post()
                4 -> if (host == null) post() else comment(host)
                5 -> if (alive == null) post() else change(alive, words())
                else -> if (alive == null) post() else change(alive, null)
            }
        }

        private fun message(
            pin: PlayerPin,
            endsAt: StoryInstant? = null,
            on: Said? = null,
        ): Said {
            val one = Said(pin, now, endsAt, on, "r${pin.episode}-${pin.seq}", words())
            said += one
            ops += say(one.now.second.orEmpty(), now, if (on == null) ann else bo)
            return one
        }

        private fun post() {
            val pin = place(PAGES.drawn()!!)
            table = table.copy(post = table.post + Post(message(pin).id, lines.getValue(pin)))
        }

        private fun story(life: Int) {
            val pin = place(PAGES.drawn()!!)
            val one = message(pin, StoryInstant(minute + life))
            table = table.copy(story = table.story + Story(one.id, lines.getValue(pin), life))
        }

        private fun comment(host: Said) {
            val pin = place(host.pin.thread)
            val one = message(pin, on = host)
            table = table.copy(comment = table.comment + Comment(lines.getValue(pin), host.id, one.id))
        }

        private fun change(
            one: Said,
            words: String?,
        ) {
            val pin = place(one.pin.thread)
            one.wordings += pin to words
            if (words == null) one.downAt = now
            edits += Edit(lines.getValue(pin), lines.getValue(one.pin))
            val event = if (words == null) SysEvent(Edit.DELETED) else SysEvent(Edit.EDITED, mapOf(Edit.WORDS to words))
            ops += Op.Sys(event, now)
        }
    }

    /** The save of somebody who has played the first evening to its end. */
    fun save(): SaveFile {
        val pack = packs.first()
        val world = CheckedVm.run(pack, World.start(villageTitle, pack)).world
        val ended = DirectorSnapshot(revealed = world.seq, ended = true)
        val run =
            CurrentEpisode(world.episode, "", "", director = ended, opIndex = world.cursor.pc, totalOps = pack.ops.size)
        return SaveFile(villageTitle.manifest.id, 1, current = run).compact(villageTitle, pack, world)
    }

    companion object {
        val WORDS = listOf("gate", "lamp", "rope", "sleeve", "harbour")
        const val LINES = 12
        private val PAGES: List<ThreadId> = listOf(pond, lake)
    }
}
