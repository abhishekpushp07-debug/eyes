package studio.script.model

import studio.script.model.lexicon.HintWords
import studio.script.model.lexicon.KindWord
import studio.script.model.lexicon.PlaceWord

public fun main() {
    val words = HintWords()
    val name = "A17"
    fun sentence(text: String) {
        check(text.length in 2..89 && text.endsWith('.') && text.dropLast(1).none { it in ".!?{}\n" })
    }
    check(words.optionalKeys == KindWord.entries.map { it.key } + PlaceWord.entries.map { it.key })
    for (kind in KindWord.entries) {
        val text = words.kind(kind, if (kind == KindWord.Group) 3 else null)
        sentence(text)
        check(("3" in text) == (kind == KindWord.Group) && name !in text)
    }
    for (place in PlaceWord.entries) {
        val text = words.place(place, name)
        sentence(text)
        check(name in text)
    }

    val changes = mutableMapOf(
        KindWord.Group.key to "N={count}.",
        PlaceWord.Paper.key to "P={name}.",
        "hint.remaining" to "{count}",
    )
    val custom = HintWords(changes)
    changes.clear()
    check(custom.kind(KindWord.Group, 3) == "N=3.")
    check(custom.place(PlaceWord.Paper, "{count}-$1") == "P={count}-$1.")
    check(custom.optionalKeys == words.optionalKeys - KindWord.Group.key - PlaceWord.Paper.key)
    check(HintWords(HintWords.presentation).optionalKeys == words.optionalKeys)
    val bad = listOf(
        "{answer}", "{count} {answer}", "{unknown}", "{name}", "{count}{count}", "{}", "{{count}}",
        "{count} {", "{count} }", "{count", "}", " ", "X.",
    )
    for (text in bad) {
        val failure = runCatching { HintWords(mapOf(KindWord.Group.key to text)) }.exceptionOrNull()
        check(failure is IllegalArgumentException)
    }
    for (key in words.optionalKeys) {
        val injected = HintWords.presentation.getValue(key) + " {answer}"
        check(runCatching { HintWords(mapOf(key to injected)) }.exceptionOrNull() is IllegalArgumentException)
    }
    println("P40.09 PASS 12 kinds, 3 places, 2 overrides, 13 malformed templates and 15 answer slots rejected")
}
