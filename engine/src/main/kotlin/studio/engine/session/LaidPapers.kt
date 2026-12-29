package studio.engine.session

import studio.engine.vm.messageRow
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target

/** The papers that he laid down for a case. Of a file it keeps the whole, not the line, and nothing of a group's page. */
internal fun MutableList<Int>.laidPapers(table: SetOf) {
    val papers = table.items.mapNotNull { paper(it) }
    add(papers.size)
    papers.forEach(::addAll)
}

internal fun Iterator<Int>.laidPapers(limit: Int): SetOf = SetOf(List(size(limit)) { paper(limit) }.toSet())

/** The option first and then the place in it, so that an update may add to an earlier option. */
internal fun Iterator<Int>.number(): Target.Pick {
    val option = next().takeIf { it != ANY }
    return Target.Pick(next(), option)
}

internal fun MutableList<Int>.word(text: String) {
    add(text.length)
    text.mapTo(this) { it.code }
}

internal fun Iterator<Int>.word(limit: Int): String = String(CharArray(size(limit)) { next().toChar() })

internal fun Iterator<Int>.size(limit: Int): Int = next().also { require(it in NONE..limit) }

private fun paper(paper: Target): List<Int>? =
    when (paper) {
        is Target.Pick -> listOf(GROUNDS, paper.option ?: ANY, paper.index)
        is Target.Pin -> named(PIN, paper.id.value)
        is Target.File -> named(FILE, paper.id.value)
        is Target.Line -> named(FILE, paper.file.value)
        is LogRowTarget -> named(FILE, paper.file.value)
        else -> paper.messageRow()?.let { (thread, seq) -> named(MESSAGE, thread.value) + seq }
    }

/** By its name and never by its place in a list: an update may put one more in front of it. */
private fun named(
    kind: Int,
    name: String,
): List<Int> =
    buildList {
        add(kind)
        word(name)
    }

private fun Iterator<Int>.paper(limit: Int): Target =
    when (next()) {
        GROUNDS -> number()
        PIN -> Target.Pin(PinId(word(limit)))
        FILE -> Target.File(AssetId(word(limit)))
        else -> Target.Sequence(listOf(Target.Thread(ThreadId(word(limit))), Target.Pick(next())))
    }

/** An option that a tool did not name. */
internal const val ANY = -1
private const val NONE = 0
private const val FILE = -1
private const val MESSAGE = -3
private const val PIN = -4
private const val GROUNDS = -13
