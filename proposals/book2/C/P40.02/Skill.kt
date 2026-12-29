package studio.script.model

import studio.script.model.guidance.Interaction
import studio.script.model.guidance.Interaction.Form
import studio.script.model.guidance.Interaction.Kind
import studio.script.model.guidance.Interaction.Stage

enum class Skill {
    Choose, Proof, Search, Clock, Compare, Cross, DayPage, MarkWords, Gather, Details,
    Perform, Deadline, PlaceChoice, Loupe, Lists, Case, Stream;

    companion object
}

/** First skill drives the demonstration. Never let option order or the right answer break a tie. */
fun Skill.Companion.of(interaction: Interaction): List<Skill> {
    val used = mutableSetOf<Skill>()
    for (stage in interaction.staging) {
        used += when (stage) {
            Stage.Deadline -> Skill.Deadline
            Stage.PlaceChoice -> Skill.PlaceChoice
            Stage.Loupe -> Skill.Loupe
            Stage.Lists -> Skill.Lists
            Stage.Case -> Skill.Case
            Stage.Stream -> Skill.Stream
        }
    }
    for (form in interaction.forms + interaction.memberForms) {
        when (form) {
            Form.Written, Form.Nothing -> null
            Form.Message, Form.Event, Form.DocumentLine, Form.LogRow -> Skill.Search
            Form.File, Form.Pin, Form.Hotspot -> Skill.Proof
            Form.Time -> Skill.Clock
            Form.Pair -> Skill.Compare
            Form.Phrase -> Skill.MarkWords
            Form.SetOf -> Skill.Gather
            Form.Details -> Skill.Details
            Form.ControlTarget -> Skill.Perform
            Form.Sequence -> Skill.Case
        }?.let(used::add)
    }
    when (interaction.kind) {
        Kind.Reply, Kind.Dialog, Kind.Action -> if (used.all { it == Skill.Deadline }) used.add(Skill.Choose)
        Kind.Proof -> used.add(Skill.Proof)
        Kind.Search -> used.add(Skill.Search)
        Kind.Clock -> used.add(Skill.Clock)
        Kind.Compare -> used.add(Skill.Compare)
        Kind.Cross -> used.add(Skill.Cross)
        Kind.DayPage -> used.add(Skill.DayPage)
    }
    return primaryOrder.filter(used::contains)
}

// Specific gestures precede ordinary instruments. A time limit is always secondary.
private val primaryOrder = listOf(
    Skill.Case, Skill.Lists, Skill.Loupe, Skill.Perform, Skill.Gather, Skill.MarkWords, Skill.Details,
    Skill.PlaceChoice, Skill.Stream, Skill.DayPage, Skill.Cross, Skill.Compare, Skill.Clock, Skill.Search,
    Skill.Proof, Skill.Choose, Skill.Deadline
)
