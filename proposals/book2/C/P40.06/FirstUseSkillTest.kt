package studio.surfaces

import java.nio.file.Files
import studio.script.compiler.hint.*
import studio.script.model.Skill
import studio.script.model.guidance.Interaction.*
import studio.surfaces.guide.*
import studio.ui.phone.guide.SkillBook

fun main() {
    val answers = listOf(AnswerShape(Form.Pair), AnswerShape(Form.Time))
    val plan = shapeHints(Kind.Compare, answers, 0, setOf(Stage.Deadline))
    check(plan.primary == Skill.Compare && plan.hint == ShapeHint(HintKind.Pair))
    val folder = Files.createTempDirectory("first-use").toFile()
    try {
        val title = FirstUsePolicy(3, 2_000, true, 9_000)
        val a = SkillBook(folder, "one")
        val b = SkillBook(folder, "two")
        val (history, fresh) = a.begin(plan.primary)
        val first = title.forQuestion(fresh)
        check(first.missLimit == 6 && first.deadlineMs == 9_000L)
        val ready = CoachContext(6_000)
        val timed = CoachPolicy { error("mark during deadline") }
        check(!timed.visible(ready.copy(deadline = true), plan.primary !in history.demonstrated))

        // The untouched timed prompt spent its allowance but left the demonstration available.
        val skill = shapeHints(Kind.Compare, answers, 1).primary
        check(skill == plan.primary)
        val (before, again) = b.begin(skill)
        check(title.forQuestion(again) == title)
        var marks = 0
        fun open() = CoachPolicy { marks++ }
        val prompt = open()
        val stale = open()
        fun show(policy: CoachPolicy) =
            policy.visible(ready, skill !in before.demonstrated, skill in before.known) { b.claim(skill, ready.stuck) }
        check(show(prompt) && show(prompt) && !show(stale) && marks == 1)
        check(!a.firstTime(skill))
        a.showAgain()
        check(b.firstTime(skill) && title.forQuestion(b.begin(skill).second) == title)
        check(first.missLimit == 6)
        println("P40.06 PASS timed Compare pair hint, 2 titles, 1 allowance, 1 mark, replay keeps ordinary limit")
    } finally {
        folder.deleteRecursively()
    }
}
