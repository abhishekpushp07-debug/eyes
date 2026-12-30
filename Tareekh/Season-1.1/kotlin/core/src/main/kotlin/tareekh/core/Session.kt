package tareekh.core

/** Where chapter files come from: assets on Android, a folder in a test. */
fun interface Shelf { fun open(file: String): String }

class Season(private val shelf: Shelf) {
    val index = Json.map(shelf.open("season.json"))
    val rules = Rules.of(index["rules"] as Map<*, *>)
    @Suppress("UNCHECKED_CAST")
    private val files = (index["chapters"] as List<Map<String, Any?>>).associate { (it["n"] as Number).toInt() to it["file"] as String }
    private val open = HashMap<Int, Chapter>()
    val chapters: List<Int> get() = files.keys.sorted()
    fun chapter(n: Int): Chapter = open.getOrPut(n) { Chapter(Json.map(shelf.open(files[n] ?: throw NoSuchElementException("No chapter $n")))) }

    init { if (index["format"] != "tareekh-season/1") throw Json.Bad("Unknown season format ${index["format"]}") }
}

/** What happened to a tap. A tap that comes twice, or from a page that is already gone, changes nothing. */
sealed interface Answer {
    data class Moved(val from: String, val to: String, val move: Move) : Answer
    data object TooLate : Answer
    data object NotOpen : Answer
}

/**
 * One player, one season.
 *
 * - [ticket] names the page on the screen. Send it back with the tap: one page can be answered once.
 * - Looking, enlarging, reading again and leaving the app never go through here, so they never cost anything.
 * - [save] after every [choose]. [restore] gives back either the open question or the one confirmed answer.
 */
class Session private constructor(val season: Season, val chapter: Chapter, private val first: Position, private var kept: Flags, private var done: Set<Int>) {
    private class Step(val at: Position, val key: String, val to: String, val extra: Map<String, Any>)

    private val road = ArrayList<Step>()
    var now: Position = first
        private set
    /** Turn this off for a player who wants no timed choices. */
    var timed = true

    val ticket: Int get() = road.size
    val view: View get() = chapter.view(now)
    val moves: List<Move> get() = chapter.moves(now, timed)
    val ended: Boolean get() = view.end
    val memory: Flags get() = kept
    val finished: Set<Int> get() = done

    /** [extra] is for a sealed guess: mapOf("bet_c6" to "0"). */
    fun choose(ticket: Int, move: Move, extra: Map<String, Any> = emptyMap()): Answer {
        if (ticket != this.ticket) return Answer.TooLate
        val open = moves.firstOrNull { it.kind == move.kind && it.key == move.key && it.goto == move.goto } ?: return Answer.NotOpen
        val from = now
        now = chapter.step(from, open, extra)
        road += Step(from, open.key, now.id, extra)
        return Answer.Moved(from.id, now.id, open)
    }

    /** Things the player does beside the story: a cup taken in a break ("n_cup_philo"), a face pinned on the wall ("pin_letter"), a sealed guess changed ("bet_c1_who"). */
    fun mark(key: String, value: Any) {
        require(season.rules.always.any(key::startsWith)) { "Only bond_, bet_, led_, papa_, pin_ and n_ may be set from outside: $key" }
        val v = if (value is Number) value.toDouble() else value // the same after a save
        road += Step(now, "", now.id, mapOf(key to v))
        now = now.copy(flags = now.flags + (key to v))
        kept = kept + (key to v)
    }

    /** What ~Khata writes down about tonight. Show it on the last page. */
    val ledger: List<Text> get() = chapter.ledger(now.flags).mapNotNull { Text.of(chapter.page[it]["line"]) }

    fun back(): Boolean {
        val marks = ArrayList<Step>()
        while (road.isNotEmpty() && road.last().key.isEmpty()) marks.add(0, road.removeAt(road.size - 1))
        val last = road.removeLastOrNull()
        if (last != null) now = last.at
        for (m in marks) m.extra.forEach { (k, v) -> mark(k, v) } // a cup that was drunk and a pin on the wall stay
        return last != null
    }

    /** The end of a chapter. Safe to call twice. */
    fun finish(): Session? {
        if (!ended) return null
        if (chapter.n !in done || kept != chapter.carry(now.flags, kept, season.rules)) { kept = chapter.carry(now.flags, kept, season.rules); done = done + chapter.n }
        val next = season.chapters.firstOrNull { it > chapter.n } ?: return null
        return start(season, next, kept, done)
    }

    fun save(): String = Json.write(linkedMapOf(
        "format" to "tareekh-save/1", "chapter" to chapter.n, "kept" to kept, "done" to done.sorted(),
        "start" to first.flags, "road" to road.map { listOf(it.at.id, it.key, it.to, it.extra) }))

    data class Restored(val session: Session, /** Steps the new story text no longer knows. The player stands at the last page that still exists. */ val lost: Int)

    companion object {
        fun start(season: Season, n: Int = 1, kept: Flags = emptyMap(), done: Set<Int> = emptySet()): Session {
            val c = season.chapter(n)
            return Session(season, c, c.begin(kept, done, season.rules), kept, done)
        }

        @Suppress("UNCHECKED_CAST")
        fun restore(season: Season, text: String): Restored {
            val x = Json.map(text)
            if (x["format"] != "tareekh-save/1") throw Json.Bad("Unknown save ${x["format"]}")
            val c = season.chapter((x["chapter"] as Number).toInt())
            val s = Session(season, c, Position(c.first, x["start"] as Flags, emptySet()), x["kept"] as Flags, (x["done"] as List<*>).map { (it as Number).toInt() }.toSet())
            val road = x["road"] as List<List<Any?>>
            for ((i, r) in road.withIndex()) {
                if (r[1] == "") { (r[3] as Map<String, Any>).forEach { (k, v) -> s.mark(k, v) }; continue }
                val m = if (r[0] == s.now.id) c.moves(s.now).firstOrNull { it.key == r[1] && (it.goto ?: s.now.id) == r[2] } else null
                if (m == null) return Restored(s, road.size - i)
                s.choose(s.ticket, m, r[3] as Map<String, Any>)
            }
            return Restored(s, 0)
        }
    }
}
