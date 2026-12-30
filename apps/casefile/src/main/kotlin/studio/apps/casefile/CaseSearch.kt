package studio.apps.casefile

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.CaseFile
import studio.engine.query.CaseFile.MomentKind
import studio.kernel.Fold
import studio.kernel.StoryDate

/** One line of the whole file. A line that the story still owes him has no [kind]. */
@Immutable
internal data class Found(
    val key: String,
    val words: String,
    val kind: MomentKind?,
    val leads: Lead = Lead(),
) {
    /** The page or else the day behind the line, and the number of an exhibit. */
    @Immutable
    data class Lead(
        val leaf: Leaf? = null,
        val day: StoryDate? = null,
        val number: Int? = null,
    )
}

/** Everything he holds, newest first. All his words have to be in a line, in any order, and a number finds its exhibit. */
internal class CaseSearch(
    file: CaseFile,
) {
    private class Line(
        val found: Found,
        vararg texts: String?,
    ) {
        val text = Fold.normalize(texts.filterNotNull().joinToString(" "))
    }

    private val lines =
        buildList {
            file.exhibits.asReversed().forEach {
                val found =
                    Found(
                        "exhibit:${it.pin.value}",
                        it.title,
                        MomentKind.FOUND,
                        Found.Lead(it.leaf, number = it.number),
                    )
                add(Line(found, it.title, it.words, it.from))
            }
            file.proved.asReversed().forEach { (answer, _) ->
                val leaf = Leaf.Held(answer.episode, answer.interaction)
                val found = Found("fact:$leaf", answer.said, MomentKind.PROVED, Found.Lead(leaf))
                add(Line(found, answer.asked, answer.said))
            }
            file.days.asReversed().forEach { day ->
                day.moments.forEachIndexed { index, it ->
                    if (it.kind == MomentKind.FOUND || it.kind == MomentKind.PROVED) return@forEachIndexed
                    val key = "${day.date}:$index"
                    add(Line(Found(key, it.words, it.kind, Found.Lead(day = day.date)), it.words))
                }
            }
            file.open.forEach { add(Line(Found("open:${it.id}", it.words, null), it.words)) }
        }

    fun find(words: String): PersistentList<Found> {
        val wanted = Fold.normalize(words).split(' ').filter(String::isNotEmpty)
        val number = wanted.singleOrNull()?.toIntOrNull()
        return lines
            .filter { line ->
                (number != null && line.found.leads.number == number) || wanted.all { it in line.text }
            }.map { it.found }
            .toPersistentList()
    }
}
