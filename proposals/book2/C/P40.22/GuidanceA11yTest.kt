package studio.surfaces

import java.nio.file.Files
import studio.engine.query.StuckFacts
import studio.script.model.Skill
import studio.script.model.lexicon.HintWords
import studio.script.model.lexicon.KindWord
import studio.script.model.lexicon.PlaceWord
import studio.surfaces.guide.*
import studio.surfaces.tool.ToolFallback
import studio.ui.phone.guide.SkillBook
import studio.ui.phone.guide.SkillEvent
import studio.ui.phone.guide.TipsPage

fun main() {
    val heard = mutableListOf<String>()
    val mark = CoachMark("M", CoachBounds(0, 0, 10, 10))
    val idle = CoachContext(50_000)
    var frames = 0
    val reader = GuidanceA11y(true, CoachPolicy { frames++ }, heard::add)
    fun visible(at: Long) = reader.visible(at, idle, frames == 0, mark, "G")
    check(!visible(20_000))
    reader.promptSpoken(20_000)
    reader.promptSpoken(24_000)
    check(!visible(25_999) && heard.isEmpty())
    check(visible(26_000) && visible(26_010) && frames == 1 && heard == listOf("M\nG"))
    val touched = GuidanceA11y(true, CoachPolicy { error("Interrupted") }, heard::add)
    check(!touched.visible(0, idle.copy(touched = true), true, mark, "G"))
    touched.promptSpoken(5)
    check(!touched.visible(6_005, idle, true, mark, "G"))
    check(GuidanceA11y(false, CoachPolicy {}, heard::add).visible(0, idle, true, mark, "G"))
    check(heard.size == 1)

    val shape = ShapeHint(KindWord.WrittenLine, place = HintPlace(7, "A7", PlaceWord.Paper, "P9"))
    val ladder = HintLadder(2, 1, listOf("W0"), shape, true, ToolFallback.Always)
    val accepted = mutableListOf<HintTaken>()
    val apps = mutableListOf<Int>()
    val opened = mutableListOf<Int>()
    fun facts() = StuckFacts(0, 0, 0, 0, accepted.size)
    fun buttons() = ladder.buttons(::facts, { d, n -> "L$d/$n" }, { "Open $it" },
        apps::add, "O", opened::add, accepted::add)
    val initial = buttons()
    check(initial.map { it.label } == listOf("L1/4", "L2/4", "L3/4", "L4/4"))
    check(initial.drop(1).all { it.activate == null })
    val lines = listOf("W0", HintWords().kind(KindWord.WrittenLine), HintWords().place(PlaceWord.Paper, "P9"))
    repeat(3) {
        check(buttons().first().label == "L${it + 1}/4")
        val press = checkNotNull(buttons().first().activate)
        press()
        press()
        check(accepted.size == it + 1 && ladder.view(facts())?.line == lines[it])
    }
    val place = buttons()
    check(place.map { it.label } == listOf("Open A7", "L4/4"))
    val jump = checkNotNull(place.first().activate)
    jump()
    checkNotNull(place.last().activate)()
    jump()
    val choose = checkNotNull(buttons().single().activate)
    choose()
    ladder.close()
    choose()
    check(buttons().isEmpty() && apps == listOf(7) && opened == listOf(2))
    check(accepted.map { it.kind } == listOf(HintType.Written, HintType.Kind, HintType.Place, HintType.Options))

    val cancelled = HintLadder(3, 1, emptyList(), null, false, ToolFallback.Always)
    val stale = cancelled.buttons(::facts, { _, _ -> "D" }, { it }, {}, "O", {}) { error("Stale") }
    cancelled.close()
    checkNotNull(stale.single().activate)()

    val dir = Files.createTempDirectory("guidance-test").toFile()
    try {
        val book = SkillBook(dir, "T")
        book.record(Skill.Search, SkillEvent.DoneUnaided)
        val page = TipsPage()
        check(page.open(book) { TipsPage.Words(it.name, "G") })
        check(page.rows.map { tipDescription(it.words.name, it.words.description) } == listOf("Search\nG"))
    } finally {
        dir.deleteRecursively()
    }
    println("P40.22 synthetic · one polite mark, 5999/6000, 4 ordered hints, stale routes, 1 known tip")
}
