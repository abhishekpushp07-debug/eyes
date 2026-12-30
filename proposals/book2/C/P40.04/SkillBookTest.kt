package studio.ui.phone

import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.Properties
import studio.script.model.Skill
import studio.script.model.guidance.Interaction
import studio.script.model.guidance.Interaction.Form
import studio.script.model.guidance.Interaction.Kind
import studio.script.model.guidance.Interaction.Stage
import studio.script.model.of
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

        val question = Interaction(Kind.Proof, setOf(Form.Pin, Form.Pair), setOf(Stage.Deadline))
        val primary = Skill.of(question).first()
        check(primary == skill)
        b.record(primary, SkillEvent.DoneAssisted)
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
        a.rememberFinished(emptySet())
        val familiar = setOf(Skill.Gather, Skill.MarkWords)
        repeat(2) { open("A").rememberFinished(familiar) }
        check(open("B").known() == setOf(skill, Skill.Clock) + familiar)
        check(familiar.all { open("A").progress(it) == blank && !open("B").begin(it).second })
        check(!b.claim(Skill.Gather, 1) && b.claim(Skill.Gather, 2) && !a.claim(Skill.Gather, 3))
        check(untouched.known().isEmpty())
        val hashes = worlds.map { MessageDigest.getInstance("SHA-256").digest(it.readBytes()) }
        check(hashes.first().contentEquals(hashes.last()) && worlds.first().readText() == "stage=2")
        worlds.first().writeText("stage=0")
        check(open("A").known() == setOf(skill, Skill.Search, Skill.Clock) + familiar && !open("A").firstTime(skill))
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

        val miss = a.Outcome(skill, SkillEvent.Missed)
        check(!miss.submit(untouched) && !miss.submit(b) && miss.submit(a))
        check(!miss.confirmed(untouched) && !miss.confirmed(b) && miss.confirmed(open("A")))
        check(!miss.submit(a) && a.progress(skill).misses == 1)
        val success = a.Outcome(skill, SkillEvent.DoneUnaided)
        check(success.submit(a) && !miss.confirmed(a))
        b.showAgain()
        check(success.confirmed(open("A")) && !success.submit(a) && !miss.submit(a))
        check(b.firstTime(skill) && a.progress(skill) == SkillProgress(false, true, 1))
        b.forgetAll()
        check(!success.confirmed(a) && !success.submit(a) && a.known().isEmpty())

        for (event in SkillEvent.entries) {
            val forgotten = a.Outcome(skill, event)
            open("B").forgetAll()
            check(!forgotten.submit(open("A")) && !forgotten.submit(a) && a.known().isEmpty())
            val delayed = a.Outcome(skill, event)
            b.forgetAll()
            val current = a.Outcome(skill, SkillEvent.DoneUnaided)
            val receipt = java.util.UUID.fromString(current.receipt.toString())
            check(current.submit(a) && !open("B").confirmed(receipt) && !untouched.confirmed(receipt))
            b.showAgain()
            val bytes = player.resolve("guidance.properties").readBytes()
            check(!delayed.submit(a) && !open("A").confirmed(delayed.receipt))
            check(open("A").confirmed(receipt) && a.firstTime(skill))
            check(a.progress(skill) == SkillProgress(false, true, 0))
            check(bytes.contentEquals(player.resolve("guidance.properties").readBytes()))
        }

        val legacy = File(player, "guidance.properties")
        legacy.writeText(
            "opened.Proof=1\nlearnt.Compare=1\nagain.Compare=1\ntitle.B.Compare.done=1\n" +
                "again.Future=opaque\nextra.Compare.shown=opaque\n"
        )
        check(!open("B").begin(Skill.Proof).second && open("A").firstTime(skill))
        check(open("A").claim(skill, 2) && !open("B").firstTime(skill))
        b.showAgain()
        check(a.firstTime(skill) && !a.begin(Skill.Proof).second && b.progress(skill).doneUnaided)
        a.record(skill, SkillEvent.DoneUnaided)
        check(!b.firstTime(skill))
        val saved = Properties().apply { legacy.inputStream().use { load(it) } }
        check(saved["again.Future"] == "opaque" && saved["extra.Compare.shown"] == "opaque")
    } finally {
        root.deleteRecursively()
    }
    println("P40.04 PASS 2 profiles, 2 titles, 2 retained skills, 1 primary, 8 stale outcomes, replay, save SHA-256")
}
