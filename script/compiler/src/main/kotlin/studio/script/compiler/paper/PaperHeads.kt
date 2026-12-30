package studio.script.compiler.paper

import studio.kernel.AssetId
import studio.script.compiler.bind.TargetCall
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target
import studio.script.model.story.PaperTable

/**
 * The answers about papers. `same(note, letter, 3)` and `apart(note, letter, 3)` name the earlier and the later paper of the
 * question and how many places the player owes; the sheets say which places those are. `paper(pad, number)` is a dent, a
 * layer or a black bar. [PaperQuestions] tells the writer when a question cannot be answered with it.
 */
internal object PaperHeads {
    fun same(call: TargetCall): Target? = call.verdict(PaperTable.SAME)

    fun apart(call: TargetCall): Target? = call.verdict(PaperTable.APART)

    fun paper(call: TargetCall): Target? {
        if (call.parts.size != PAIR || call.parts.any(String::isBlank)) return null
        return AssetId.of(call.parts.first()).getOrNull()?.let { Target.Hotspot(it, call.parts.last()) }
    }

    private fun TargetCall.verdict(claim: ClaimId): Target? {
        val owed = parts.last().toIntOrNull()
        val papers = parts.dropLast(ONE).map { AssetId.of(it).getOrNull() ?: return null }
        if (owed == null || papers.size != PAIR) return null
        val (earlier, later) = papers.map { scope.file.sheet(it) ?: return null }
        return PaperGround.of(claim, earlier, later).answer(claim, papers.last(), owed)
    }

    private const val PAIR = 2
    private const val ONE = 1
}
