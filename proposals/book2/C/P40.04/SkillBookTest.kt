package studio.ui.phone

import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import studio.script.compiler.hint.AnswerShape
import studio.script.compiler.hint.HintKind
import studio.script.compiler.hint.ShapeHint
import studio.script.compiler.hint.shapeHints
import studio.script.model.Skill
import studio.script.model.guidance.Interaction.Form
import studio.script.model.guidance.Interaction.Kind
import studio.script.model.guidance.Interaction.Stage
import studio.ui.phone.guide.SkillBook
import studio.ui.phone.guide.SkillEvent
import studio.ui.phone.guide.SkillProgress

fun main() {
    val root = Files.createTempDirectory("skill-book").toFile()
    try {
        val player = File(root, "one").apply { mkdir() }
        val other = File(root, "two").apply { mkdir() }
        val worlds = listOf(player, other).map { File(it, "story.save").apply { writeText("stage=2") } }
        fun open(title: String) = SkillBook(player, title)
        val a = open("A")
        val b = open("B")
        val blank = SkillProgress(false, false, 0)
        val skill = Skill.Compare

        check(a.firstTime(skill) && a.known().isEmpty())
        check(a.begin(skill).second && !b.begin(skill).second)
        check(a.firstTime(skill) && a.known().isEmpty())
        repeat(2) { a.record(skill, SkillEvent.Missed) }
        check(open("A").progress(skill) == SkillProgress(false, false, 2))
        check(a.firstTime(skill) && a.known() == setOf(skill))
        check(b.firstTime(skill) && b.known().isEmpty() && b.progress(skill) == blank)

        val options = listOf(AnswerShape(Form.Pin), AnswerShape(Form.Pair))
        val plan = shapeHints(Kind.Proof, options, 1, setOf(Stage.Deadline))
        check(plan.hint == ShapeHint(HintKind.Pair) && plan.primary == skill)
        b.record(plan.primary, SkillEvent.DoneAssisted)
        check(open("B").known() == setOf(skill) && b.firstTime(skill) && b.progress(skill) == blank)
        check(!b.claim(skill, 1) && b.claim(skill, 2))
        check(b.progress(skill) == SkillProgress(true, false, 0))
        check(!a.firstTime(skill) && !b.firstTime(skill) && !a.claim(skill, 3))
        check(a.progress(skill) == SkillProgress(false, false, 2))

        a.record(Skill.Search, SkillEvent.DoneAssisted)
        check(!a.begin(Skill.Search).second && !b.begin(Skill.Search).second)
        check(Skill.Search in a.known() && Skill.Search !in b.known())
        b.record(Skill.Clock, SkillEvent.DoneUnaided)
        b.record(Skill.Clock, SkillEvent.DoneAssisted)
        check(!a.firstTime(Skill.Clock) && a.progress(Skill.Clock) == blank)
        check(b.progress(Skill.Clock) == SkillProgress(false, true, 0))
        check(a.known() == setOf(skill, Skill.Search, Skill.Clock))
        check(b.known() == setOf(skill, Skill.Clock))

        val untouched = SkillBook(other, "A")
        check(untouched.known().isEmpty() && untouched.firstTime(skill))
        val hashes = worlds.map { MessageDigest.getInstance("SHA-256").digest(it.readBytes()) }
        check(hashes.first().contentEquals(hashes.last()) && worlds.first().readText() == "stage=2")
        worlds.first().writeText("stage=0")
        check(open("A").known() == setOf(skill, Skill.Search, Skill.Clock) && !open("A").firstTime(skill))
        check(open("B").progress(skill).shown && open("A").progress(skill).misses == 2)
        check(!open("A").claim(Skill.Clock, 1) && open("A").claim(Skill.Clock, 2))

        a.showAgain()
        check(Skill.entries.all { b.firstTime(it) } && !b.begin(skill).second)
        check(!b.progress(skill).shown && b.progress(Skill.Clock).doneUnaided && a.progress(skill).misses == 2)
        check(b.claim(skill, 2) && !a.claim(skill, 3))
        untouched.record(skill, SkillEvent.Demonstrated)
        b.forgetAll()
        for (book in listOf(open("A"), open("B"))) {
            check(book.known().isEmpty() && Skill.entries.all { book.firstTime(it) && book.progress(it) == blank })
        }
        check(a.begin(skill).second && !untouched.firstTime(skill) && worlds.first().readText() == "stage=0")
    } finally {
        root.deleteRecursively()
    }
    println("P40.04 PASS 2 profiles, 2 titles, 2 misses, assisted/unaided, 1 primary, coach, resets, save SHA-256")
}
