package studio.script.compiler.hint

import studio.script.model.Skill
import studio.script.model.guidance.Interaction.Form
import studio.script.model.guidance.Interaction.Kind
import studio.script.model.lexicon.HintWords
import studio.script.model.lexicon.KindWord
import studio.script.model.lexicon.PlaceWord

public fun main() {
    val words = HintWords()
    val ref = PlaceRef(1, 2)
    val group = ShapeHint(HintKind.Group, 3, ref)
    check(HintKind.entries.map { it.word } == KindWord.entries)
    for (kind in HintKind.entries) {
        val hint = if (kind == HintKind.Group) group else ShapeHint(kind)
        check(hint.kindText(words) == words.kind(kind.word, hint.count))
    }
    for (place in PlaceWord.entries) {
        val text = group.placeText(words) { check(it == ref); place to "A17" }
        check(text == words.place(place, "A17"))
    }
    check(group.placeText(words) { null } == null)
    check(group.placeText(words) { PlaceWord.Pin to " " } == null)

    val options = listOf(AnswerShape(Form.LogRow, place = Place(ref, setOf(1, 2))), AnswerShape(Form.Pin))
    val plan = shapeHints(Kind.Search, options, 0)
    check(plan.primary == Skill.Search && plan.primary == shapeHints(Kind.Search, options.reversed(), 1).primary)
    val line = checkNotNull(plan.hint)
    check(line.kindText(words) == words.kind(KindWord.WrittenLine))
    check(line.placeText(words) { error("Narrow place lookup") } == null)
    check(shapeHints(Kind.Search, options, null).hint?.kindText(words) == null)
    println("P40.09 PASS all 12 P40.08 kinds, 3 place lookups, missing and narrow places, LOG_ROW and decision")
}
