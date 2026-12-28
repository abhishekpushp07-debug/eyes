package studio.script.model

import studio.script.model.guidance.Interaction
import studio.script.model.guidance.Interaction.Form
import studio.script.model.guidance.Interaction.Kind
import studio.script.model.guidance.Interaction.Stage

fun main() {
    val kinds = listOf(
        Skill.Choose, Skill.Choose, Skill.Choose, Skill.Proof, Skill.Search, Skill.Clock,
        Skill.Compare, Skill.Cross, Skill.DayPage
    )
    val forms = listOf(
        Skill.Choose, Skill.Search, Skill.Search, Skill.Search, Skill.Search, Skill.Proof, Skill.Proof,
        Skill.Proof, Skill.Clock, Skill.Compare, Skill.MarkWords, Skill.Gather, Skill.Choose, Skill.Details,
        Skill.Perform, Skill.Case
    )
    val stages = listOf(
        listOf(Skill.Choose, Skill.Deadline), listOf(Skill.PlaceChoice), listOf(Skill.Loupe),
        listOf(Skill.Lists), listOf(Skill.Case), listOf(Skill.Stream)
    )
    check(Kind.entries.map { Skill.of(Interaction(it)).single() } == kinds)
    check(Form.entries.map { Skill.of(Interaction(Kind.Action, setOf(it))).single() } == forms)
    check(Stage.entries.map { Skill.of(Interaction(Kind.Dialog, staging = setOf(it))) } == stages)
    check((kinds + forms + stages.flatten()).toSet() == Skill.entries.toSet())

    val combined = Interaction(
        Kind.Cross, setOf(Form.Sequence, Form.Pin, Form.Hotspot), setOf(Stage.Deadline, Stage.Case)
    )
    val reversed = combined.copy(forms = combined.forms.reversed().toSet(), staging = combined.staging.reversed().toSet())
    val expected = listOf(Skill.Case, Skill.Cross, Skill.Proof, Skill.Deadline)
    check(Skill.of(combined) == expected)
    check(Skill.of(reversed) == expected)
    check(Skill.of(Interaction(Kind.Proof, setOf(Form.Hotspot), setOf(Stage.Loupe))).first() == Skill.Loupe)
    println("P40.02 PASS 9 kinds, 16 forms, 6 stages, 17 skills, 3 composite checks")
}
