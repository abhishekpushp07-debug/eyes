package studio.ui.phone

import java.nio.file.Files
import studio.script.model.Skill
import studio.script.model.guidance.Interaction
import studio.script.model.guidance.Interaction.Form
import studio.script.model.guidance.Interaction.Kind
import studio.ui.phone.guide.ReturningPlayer
import studio.ui.phone.guide.SkillBook
import studio.ui.phone.guide.SkillEvent
import studio.ui.phone.guide.SkillProgress

private fun installedBook(first: SkillBook, second: SkillBook) {
    val episodes = setOf(1, 2)
    fun present() = checkNotNull(ReturningPlayer.afterInstall(first, true, episodes, { true }) {
        error("Present book")
    })
    check(present().known(first).isEmpty())
    check(ReturningPlayer.afterInstall(first, false, episodes, { false }) { error("Uncommitted") } == null)
    var active = true
    check(ReturningPlayer.afterInstall(first, false, episodes, { active }) {
        check(it == 1)
        active = false
        setOf(Skill.Proof)
    } == null)
    check(second.known().isEmpty())

    val imported = checkNotNull(ReturningPlayer.afterInstall(first, false, episodes, { true }) {
        if (it == 1) setOf(Skill.Compare) else setOf(Skill.Compare, Skill.Search)
    })
    imported.storyReset()
    val reopened = present()
    check(reopened.known(second) == setOf(Skill.Compare, Skill.Search))
    check(first.progress(Skill.Compare) == SkillProgress(false, false, 0))
    val prompt = reopened.open(second, Interaction(Kind.Proof, setOf(Form.Pin, Form.Pair)))
    check(prompt.primary == Skill.Compare && !prompt.firstUse && !prompt.claim(1))
    check(prompt.claim(2) && !present().open(first, Skill.Compare).claim(3))
    check(Skill.Proof !in first.known())
    reopened.forget(second)
    check(present().known(first).isEmpty())
}

private fun switchedInstall(first: SkillBook, other: SkillBook) {
    var active = first
    val episodes = setOf(1, 2)
    val switching = object : Set<Int> by episodes {
        override fun iterator(): Iterator<Int> {
            active = other
            return episodes.iterator()
        }
    }
    check(ReturningPlayer.afterInstall(first, false, switching, { active === first }) {
        error("Lookup after episode snapshot changed player")
    } == null)

    active = first
    val result = ReturningPlayer.afterInstall(first, false, episodes, { active === first }) { episode ->
        if (episode == 1) return@afterInstall setOf(Skill.Clock)
        active = other
        checkNotNull(ReturningPlayer.afterInstall(other, false, setOf(1), { active === other }) {
            setOf(Skill.Search)
        })
        object : Set<Skill> by setOf(Skill.Proof) {
            override fun iterator(): Iterator<Skill> = error("Retired lookup result")
        }
    }
    check(result == null && first.known().isEmpty() && other.known() == setOf(Skill.Search))
}

private fun settingsReturn(first: SkillBook, second: SkillBook) {
    val player = ReturningPlayer(true, emptySet()) { error("No import") }
    val skill = Skill.Search
    first.record(skill, SkillEvent.DoneUnaided)
    first.record(skill, SkillEvent.Demonstrated)
    val prompt = player.open(second, skill)
    val original = checkNotNull(prompt.presentation)
    val once = checkNotNull(prompt.openSettings())
    check(prompt.presentation == null && prompt.openSettings() == null && !prompt.claim(3) && !prompt.showAgain())
    check(!prompt.returnFromSettings(Any(), replay = true) && !prompt.active)
    check(prompt.returnFromSettings(once, replay = false) && prompt.presentation !== original && !prompt.available)
    check(!prompt.whileActive {
        val twice = checkNotNull(prompt.openSettings())
        check(!prompt.returnFromSettings(once, replay = true) && first.progress(skill).shown)
        prompt.returnFromSettings(twice, replay = true)
    })
    check(prompt.returning && !prompt.firstUse && prompt.available && !prompt.claim(1))
    check(first.progress(skill).doneUnaided && !first.progress(skill).shown && prompt.claim(2))
    val retired = checkNotNull(prompt.openSettings())
    player.storyReset()
    val next = player.open(first, skill)
    val current = checkNotNull(next.openSettings())
    check(!prompt.returnFromSettings(retired, replay = true) && !next.returnFromSettings(retired, replay = true))
    check(second.progress(skill).shown && next.returnFromSettings(current, replay = false) && !next.available)
    val pending = checkNotNull(next.openSettings())
    player.forget(first)
    check(!next.returnFromSettings(pending, replay = true) && player.known(second).isEmpty())
}

private fun retiredOpening(first: SkillBook, second: SkillBook) {
    val player = ReturningPlayer(true, emptySet()) { error("No import") }
    first.record(Skill.Clock, SkillEvent.Demonstrated)
    val forms = setOf(Form.Pair, Form.Pin)
    lateinit var next: ReturningPlayer.Prompt
    val borrowed = object : Set<Form> by forms {
        override fun iterator(): Iterator<Form> {
            player.storyReset()
            next = player.open(second, Skill.Clock)
            return forms.iterator()
        }
    }
    val stale = player.open(first, Interaction(Kind.Proof, borrowed))
    check(!stale.active && !stale.firstUse && stale.presentation == null && stale.openSettings() == null)
    check(!stale.showAgain() && !stale.claim(3) && !stale.whileActive { error("Retired prompt") })
    check(next.active && !next.available && first.progress(Skill.Clock).shown)
    check(player.open(second, Skill.Compare).firstUse)
    check(next.returnFromSettings(checkNotNull(next.openSettings()), replay = true))
    check(next.available && !next.claim(1) && next.claim(2))
    player.forget(second)
}

fun main() {
    val dir = Files.createTempDirectory("returning").toFile()
    try {
        fun book(title: String) = SkillBook(dir, title)
        val existing = ReturningPlayer(true, setOf(1, 2)) { error("present even when empty") }
        val a = book("A")
        val b = book("B")
        switchedInstall(a, SkillBook(dir.resolve("other"), "A"))
        installedBook(a, b)
        settingsReturn(a, b)
        retiredOpening(a, b)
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
    println("P40.20 two titles, two players, snapshot, lookup and prompt switches, six settings visits, reset/forget")
}
