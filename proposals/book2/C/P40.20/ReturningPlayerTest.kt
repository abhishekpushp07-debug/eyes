package studio.ui.phone

import java.nio.file.Files
import studio.script.model.Skill
import studio.surfaces.guide.CoachContext
import studio.surfaces.guide.Guidance
import studio.ui.phone.guide.ReturningPlayer
import studio.ui.phone.guide.SkillBook
import studio.ui.phone.guide.SkillEvent

fun main() {
    val dir = Files.createTempDirectory("returning").toFile()
    try {
        fun book(title: String) = SkillBook(dir, title)
        val one = CoachContext(6_000, stuck = 1)
        val two = one.copy(stuck = 2)
        val existing = ReturningPlayer(true, setOf(1, 2)) { error("present even when empty") }
        val a = book("A")
        val b = book("B")
        check(existing.known(a).isEmpty())
        a.record(Skill.Compare, SkillEvent.DoneUnaided)
        a.record(Skill.Proof, SkillEvent.Demonstrated)
        val afterReset = existing.open(book("A"), Skill.Compare)
        val secondTitle = existing.open(b, Skill.Compare)
        for (prompt in listOf(afterReset, secondTitle)) {
            check(!prompt.firstUse && !prompt.visible(one))
            check(!prompt.visible(two.copy(guidance = Guidance.Off)) && !prompt.visible(two.copy(hold = true)))
        }
        check(!existing.open(b, Skill.Proof).visible(two.copy(stuck = 3)))
        check(secondTitle.visible(two) && !afterReset.visible(two))
        check(!existing.open(a, Skill.Compare).visible(two))

        existing.forget(a)
        check(!secondTitle.visible(two) && existing.known(b).isEmpty())
        val seen = mutableListOf<Int>()
        val restored = ReturningPlayer(false, setOf(1, 2)) { episode ->
            seen += episode
            when (episode) {
                1 -> setOf(Skill.Search, Skill.Choose)
                2 -> setOf(Skill.Search, Skill.Clock)
                else -> error("unfinished")
            }
        }
        check(seen == listOf(1, 2))
        check(restored.known(a) == setOf(Skill.Search, Skill.Choose, Skill.Clock))
        check(restored.known(b) == restored.known(a))
        check(a.known().isEmpty()) // Never forge a demonstration or successful answer.
        val known = restored.open(a, Skill.Search)
        check(!known.firstUse && !known.visible(one) && known.visible(two))
        val recreated = ReturningPlayer(false, setOf(1, 2)) {
            if (it == 1) setOf(Skill.Search, Skill.Choose) else setOf(Skill.Clock)
        }
        check(recreated.known(a) == restored.known(a) && !recreated.open(a, Skill.Clock).visible(one))
        check(!restored.open(b, Skill.Search).visible(two))
        val newSkill = restored.open(b, Skill.Case)
        check(newSkill.firstUse && newSkill.visible(one))
        val old = restored.open(a, Skill.Clock)
        restored.forget(b)
        check(!old.visible(two) && restored.known(a).isEmpty())
        check(restored.open(a, Skill.Clock).firstUse)
    } finally {
        dir.deleteRecursively()
    }
    println("P40.20 story reset, two titles, two completed episodes, three inferred skills, stale claims and forget")
}
