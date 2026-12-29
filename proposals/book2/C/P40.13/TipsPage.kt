package studio.ui.phone.guide

import java.util.Collections
import studio.script.model.Skill

/** Serialized settings presenter. Retire before a profile change, forget or detach. */
internal class TipsPage {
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
        private set
    private var owner: Any? = null

    fun retire() {
        owner = null
        rows = emptyList()
    }

    /** Resolve names and gesture descriptions only for known skills, off the render thread. */
    fun open(book: SkillBook, lexicon: (Skill) -> Words): Boolean {
        retire()
        val ticket = Any()
        owner = ticket
        val next = mutableListOf<Row>()
        for (skill in book.known()) {
            val words = lexicon(skill)
            if (owner !== ticket || words.name.isBlank() || words.description.isBlank()) return false
            next.add(Row(skill, words))
        }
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
