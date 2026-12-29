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

    var rows: List<Row> = emptyList()
        get() {
            val book = source ?: return emptyList()
            val known = if (current(book)) book.readSkills() else null
            if (known == null || known.size != field.size || field.any { it.skill !in known }) retire()
            return field
        }
        private set
    private var source: SkillBook? = null
    private var owner: Any? = null
    private var transferred = false

    private fun current(book: SkillBook) = !transferred && (currentBook == null || currentBook() === book)

    private fun SkillBook.readSkills(): Set<Skill>? = try {
        known()
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null // Malformed properties must not keep the last player's tips visible.
    }

    fun retire() {
        owner = null
        source = null
        rows = emptyList()
    }

    /** Reissue verified words with fresh row identities. A previous tap cannot cross the transfer. */
    fun restore(): TipsPage? {
        val book = source ?: return null
        val snapshot = rows
        if (source !== book) return null
        transferred = true
        retire()
        return TipsPage(currentBook).also { page ->
            page.source = book
            page.rows = Collections.unmodifiableList(snapshot.map { Row(it.skill, it.words) })
        }
    }

    /** Resolve names and gesture descriptions only for known skills, off the render thread. */
    fun open(book: SkillBook, lexicon: (Skill) -> Words): Boolean {
        if (!current(book)) return false
        retire()
        val ticket = Any()
        owner = ticket
        val known = book.readSkills() ?: return false
        val next = mutableListOf<Row>()
        for (skill in known) {
            val words = lexicon(skill)
            if (owner !== ticket || !current(book) || words.name.isBlank() || words.description.isBlank()) return false
            if (book.readSkills() != known) return false
            next.add(Row(skill, words))
        }
        source = book
        rows = Collections.unmodifiableList(next)
        return true
    }

    /** Consume the returned command once, on explicit request, under the current motion policy. */
    fun replay(row: Row, reduceMotion: Boolean, demosEnabled: Boolean): Replay? {
        if (row !in rows) return null
        if (reduceMotion || !demosEnabled) return Replay.Caption(row.words.description)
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
