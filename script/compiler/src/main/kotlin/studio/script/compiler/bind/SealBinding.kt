package studio.script.compiler.bind

import studio.script.compiler.check.MadeTables
import studio.script.compiler.check.SeasonInput
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.story.CaseTable
import studio.script.model.story.Mark
import studio.script.model.story.SealBook
import studio.script.model.story.StoryLine

/** Each episode gets the seals of its own questions. A seal that does not stand on a question has its fault elsewhere. */
internal fun makeSeals(
    input: SeasonInput,
    into: MadeTables,
) {
    val rows =
        input.books
            .of(SealBook.TABLE)
            ?.value
            ?.seal
            .orEmpty()
    val packs = input.episodes.associate { it.pack.header.episode to it.pack }
    val own = rows.filter { it.at.season == input.tree.season.id }
    for ((episode, some) in own.groupBy { it.at.episode }) {
        val seals = some.mapNotNull { row -> packs.question(row.at)?.let { packs.seal(row, it) } }
        if (seals.isNotEmpty()) into.put(episode, CaseTable.TABLE, CaseTable(seals))
    }
}

private fun Map<Int, EpisodePack>.seal(
    row: SealBook.Row,
    question: Int,
): CaseTable.Seal {
    val opens =
        row.opens.mapNotNull { line ->
            get(line.episode)?.let { SealPills.opening(it, line.pc, row.id) }?.let { Mark.Reached(line.episode, it) }
        }
    return CaseTable.Seal(row.id, question, opens)
}

/** The number of the question that is asked at [line]. */
internal fun Map<Int, EpisodePack>.question(line: StoryLine): Int? =
    (get(line.episode)?.ops?.get(line.pc) as? Op.Ask)?.interaction
