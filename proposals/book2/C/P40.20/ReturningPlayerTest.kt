package studio.ui.phone

import java.nio.file.Files
import studio.script.model.Skill
import studio.script.model.guidance.Interaction
import studio.script.model.guidance.Interaction.Form
import studio.script.model.guidance.Interaction.Kind
import studio.ui.phone.guide.ReturningPlayer
import studio.ui.phone.guide.SkillBook
import studio.ui.phone.guide.SkillEvent

fun main() {
    val dir = Files.createTempDirectory("returning").toFile()
    try {
        fun book(title: String) = SkillBook(dir, title)
        val existing = ReturningPlayer(true, setOf(1, 2)) { error("present even when empty") }
        val a = book("A")
        val b = book("B")
        check(existing.known(a).isEmpty())
        a.record(Skill.Compare, SkillEvent.DoneUnaided)
        a.record(Skill.Proof, SkillEvent.Demonstrated)
        val mixed = Interaction(Kind.Proof, setOf(Form.Pin, Form.Pair))
        val before = existing.open(a, mixed)
        val delayed = existing.open(b, Skill.Search)
        check(!before.whileActive {
            existing.storyReset()
            true
        })
        check(!delayed.whileActive { error("retired callback") })
        check(!delayed.claim(2) && !before.showAgain() && a.progress(Skill.Proof).shown)
        check(!existing.open(b, Skill.Search).firstUse)
        val afterReset = existing.open(book("A"), mixed)
        val secondTitle = existing.open(b, Skill.Compare)
        for (prompt in listOf(afterReset, secondTitle)) {
            check(prompt.primary == Skill.Compare && prompt.returning && !prompt.firstUse)
            check(!prompt.claim(1) && prompt.available)
        }
        check(!existing.open(b, Skill.Proof).claim(3))
        check(secondTitle.claim(2) && !secondTitle.claim(2) && !afterReset.claim(2))
        val replay = existing.open(a, mixed)
        check(!replay.available && !replay.claim(2))
        check(replay.showAgain() && replay.available && !replay.firstUse && !replay.claim(1))
        check(a.progress(Skill.Compare).doneUnaided && !b.progress(Skill.Compare).shown)
        check(replay.claim(2) && replay.showAgain() && !replay.claim(3))
        val next = existing.open(b, mixed)
        check(!next.firstUse && next.claim(2))
        replay.close()
        check(!replay.active && !replay.showAgain() && b.progress(Skill.Compare).shown)

        existing.forget(a)
        check(!secondTitle.active && !next.showAgain() && existing.known(b).isEmpty())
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
        val pending = restored.open(b, Skill.Clock)
        restored.storyReset()
        check(!pending.claim(2) && !pending.showAgain())
        check(restored.known(b) == setOf(Skill.Search, Skill.Choose, Skill.Clock))
        val known = restored.open(a, Skill.Search)
        check(!known.firstUse && !known.claim(1) && known.claim(2))
        val recreated = ReturningPlayer(false, setOf(1, 2)) {
            if (it == 1) setOf(Skill.Search, Skill.Choose) else setOf(Skill.Clock)
        }
        check(recreated.known(a) == restored.known(a) && !recreated.open(a, Skill.Clock).claim(1))
        check(!restored.open(b, Skill.Search).claim(2))
        val newSkill = restored.open(b, Skill.Case)
        check(newSkill.firstUse && newSkill.claim(1))
        val old = restored.open(a, Skill.Clock)
        check(!old.whileActive {
            check(old.claim(2))
            restored.forget(b)
            true
        })
        check(!old.claim(2) && !old.showAgain() && restored.known(a).isEmpty())
        val fresh = restored.open(a, Skill.Clock)
        check(fresh.firstUse && fresh.whileActive { fresh.claim(1) })
        check(!fresh.whileActive { fresh.close(); true } && !fresh.active)
    } finally {
        dir.deleteRecursively()
    }
    println("P40.20 two titles, one mixed primary, two story resets, replay, close, three inferred skills, nested forget")
}
