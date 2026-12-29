package studio.engine.session

import studio.engine.vm.Input
import studio.engine.vm.addressed
import studio.script.model.ir.Target

/** Letter by letter, because a later episode quotes what he wrote and the option alone cannot say it. */
internal fun MutableList<Int>.words(
    tag: Int,
    interaction: Int,
    words: List<String>,
) {
    addAll(listOf(tag, interaction, words.size))
    for (word in words) word(word)
}

internal fun MutableList<Int>.word(text: String) {
    add(text.length)
    text.mapTo(this) { it.code }
}

/** No list and no word is longer than [limit], the length of the whole record. */
internal fun Iterator<Int>.size(limit: Int): Int = next().also { require(it in NONE..limit) }

internal fun Iterator<Int>.words(limit: Int): List<String> = List(size(limit)) { word(limit) }

internal fun Iterator<Int>.word(limit: Int): String = String(CharArray(size(limit)) { next().toChar() })

internal fun Iterator<Int>.part(limit: Int): Target = requireNotNull(addressed(word(limit)))

internal fun Iterator<Int>.fill(limit: Int): Input.Fill {
    val page = next()
    return Input.Fill(page, List(size(limit)) { next() })
}

private const val NONE = 0
