package studio.ui.phone.guide

import java.io.IOException
import java.util.Collections
import studio.script.model.Skill

/** Serialized storage-thread presenter. Publish a snapshot to the renderer, never the book. */
class TipsPage(private val currentBook: (() -> SkillBook?)? = null) {
    data class Words(val name: String, val description: String)
    class Row internal constructor(val skill: Skill, val words: Words)

    // The neutral sample renderer receives no world, coordinates, answer or live control.
    enum class Sample {
        TapButton, SwipeCard, TypeInField, TurnDial, DragDivider, SwipeLine, DragChip,
        SelectWords, SelectSeveral, HoldCard, TapSwitch, TapTimer, TapMap, MoveLens,
        ConnectRows, DragToBoard, TapPlayer
    }

    sealed interface Replay {
        data class Demonstrate(val sample: Sample) : Replay
        data class Caption(val line: String) : Replay
    }

    private var published: List<Row> = emptyList()
    val rows: List<Row>
        get() {
            val book = source ?: return emptyList()
            val ticket = owner
            val attached = current(book)
            // A host read may have published a replacement, even for the same book.
            if (owner !== ticket) return emptyList()
            if (!attached || !matchesRows(book)) retire()
            return published
        }
    private var source: SkillBook? = null
    private var owner = Any()
    private var transferred = false

    private fun current(book: SkillBook) = !transferred && (currentBook == null || currentBook() === book)

    private fun matchesRows(book: SkillBook?): Boolean {
        val known = book?.readSkills() ?: return false
        return known.size == published.size && published.all { it.skill in known }
    }

    private fun SkillBook.readSkills(): Set<Skill>? = try {
        known()
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null // Malformed properties must not keep the last player's tips visible.
    }

    fun retire() {
        owner = Any()
        source = null
        published = emptyList()
    }

    /** Reissue verified words with fresh row identities. A previous tap cannot cross the transfer. */
    fun restore(): TipsPage? {
        val book = source ?: return null
        val ticket = owner
        val snapshot = rows
        if (owner !== ticket) return null
        transferred = true
        retire()
        return TipsPage(currentBook).also { page ->
            page.source = book
            page.published = Collections.unmodifiableList(snapshot.map { Row(it.skill, it.words) })
        }
    }

    /** Resolve names and gesture descriptions only for known skills, off the render thread. */
    fun open(book: SkillBook, lexicon: (Skill) -> Words): Boolean {
        val previous = owner
        if (!current(book) || owner !== previous) return false
        retire()
        val ticket = owner
        val known = book.readSkills() ?: return false
        val next = mutableListOf<Row>()
        for (skill in known) {
            val words = lexicon(skill)
            if (owner !== ticket || !current(book) || owner !== ticket) return false
            if (words.name.isBlank() || words.description.isBlank()) return false
            if (book.readSkills() != known) return false
            next.add(Row(skill, words))
        }
        source = book
        published = Collections.unmodifiableList(next)
        return true
    }

    data class ReplayPolicy(val book: SkillBook?, val motionAllowed: Boolean)

    /** Read one coherent host snapshot after validating the tap. Never reenter the host after this read. */
    fun replay(row: Row, policy: () -> ReplayPolicy): Replay? {
        if (row !in published || row !in rows) return null
        val active = policy()
        if (row !in published) return null
        // Another title can forget shared skills while the live settings are being read.
        if (active.book !== source || !matchesRows(active.book)) {
            retire()
            return null
        }
        return command(row, active.motionAllowed)
    }

    /** Use fixed flags only when preferences cannot change during the host read. */
    fun replay(row: Row, reduceMotion: Boolean, demosEnabled: Boolean): Replay? {
        if (row !in published || row !in rows) return null
        return command(row, !reduceMotion && demosEnabled)
    }

    private fun command(row: Row, animate: Boolean): Replay {
        if (!animate) return Replay.Caption(row.words.description)
        return Replay.Demonstrate(when (row.skill) {
            Skill.Choose -> Sample.TapButton
            Skill.Proof -> Sample.SwipeCard
            Skill.Search -> Sample.TypeInField
            Skill.Clock -> Sample.TurnDial
            Skill.Compare -> Sample.DragDivider
            Skill.Cross -> Sample.SwipeLine
            Skill.DayPage -> Sample.DragChip
            Skill.MarkWords -> Sample.SelectWords
            Skill.Gather -> Sample.SelectSeveral
            Skill.Details -> Sample.HoldCard
            Skill.Perform -> Sample.TapSwitch
            Skill.Deadline -> Sample.TapTimer
            Skill.PlaceChoice -> Sample.TapMap
            Skill.Loupe -> Sample.MoveLens
            Skill.Lists -> Sample.ConnectRows
            Skill.Case -> Sample.DragToBoard
            Skill.Stream -> Sample.TapPlayer
        })
    }
}
