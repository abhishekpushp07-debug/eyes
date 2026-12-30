package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.model.ir.ClaimId
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Phrase
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts

/**
 * `chain(claim, 2, a, b, c)`: any two of these that are not one voice carry the claim. The table takes them in any order,
 * so every group that may stand becomes one set, and the engine needs to know nothing about chains.
 */
internal class ChainTargets(
    private val voices: ProofVoices,
    private val read: (String) -> Target?,
) {
    /** [args] is what stands between the brackets, [block] the question: its claims are the ones that can be carried. */
    fun read(
        args: List<String>,
        block: BindingBlock,
    ): Outcome<List<Target>> {
        val name = "chain(${args.take(HEAD).joinToString()}, ..)"
        val claim = args.firstOrNull().orEmpty()
        val count = args.getOrNull(COUNT)?.toIntOrNull() ?: NONE
        val proofs = args.drop(HEAD).map { it to read(it)?.takeIf(::isProof) }
        val unknown = proofs.filter { it.second == null }.map { it.first }
        val groups =
            groups(
                proofs.mapNotNull { (raw, item) ->
                    item?.let { proof(raw, it) }
                },
                maxOf(count, NONE),
            ).take(MOST + ONE)
                .toList()
        val mistake =
            when {
                block.children("claim").none { it["id"] == claim } -> {
                    "nothing to carry. Declare $claim with [[choice.claim]] at this question"
                }

                count < HEAD -> {
                    "say how many voices it takes, 2 or more. One paper alone is against($claim, ..)"
                }

                unknown.isNotEmpty() -> {
                    "unknown proof ${unknown.joinToString()}. Write it like pin(P01), line(receipt, 4) or message(nell, \"I closed\")"
                }

                groups.isEmpty() -> {
                    "no $count of these have different voices, so nobody can carry $claim. Add a proof of somebody else"
                }

                groups.size > MOST -> {
                    "more than $MOST ways to carry $claim. Name fewer proofs"
                }

                else -> {
                    null
                }
            }
        if (mistake != null) return Outcome.Err(listOf(invalid(block.ref, "$name: $mistake")))
        return Outcome.Ok(groups.map { group -> Target.Against(ClaimId(claim), SetOf(group.map { it.item }.toSet())) })
    }

    private fun proof(
        raw: String,
        item: Target,
    ) = Proof(item, voices.of(raw) ?: voices.of(item))

    private fun isProof(item: Target): Boolean = item is Phrase || item.parts().isEmpty()

    /** Every group of [count] with [count] voices, in the order the writer named the proofs. */
    private fun groups(
        proofs: List<Proof>,
        count: Int,
    ): Sequence<List<Proof>> {
        if (count == NONE) return sequenceOf(emptyList())
        return proofs.asSequence().withIndex().flatMap { (place, first) ->
            groups(proofs.drop(place + ONE).filterNot { it.voice.mayBe(first.voice) }, count - ONE).map {
                listOf(first) +
                    it
            }
        }
    }

    private class Proof(
        val item: Target,
        val voice: Voice,
    )

    private companion object {
        const val NONE = 0
        const val ONE = 1

        /** The place of the number, and the length of `claim, 2`. */
        const val COUNT = 1
        const val HEAD = 2
        const val MOST = 60
    }
}

/** What the options of one question accept. The same proofs must not mean two things. */
internal fun Map<Int, List<Target>>.apart(ref: SourceRef): Outcome<Map<Int, List<Target>>> {
    val taken = mutableMapOf<Target, Int>()
    for ((option, targets) in this) {
        val twice = targets.firstOrNull { taken.getOrPut(it) { option } != option } ?: continue
        val text = "Two options take the same proofs: ${twice.written()}. Leave them with one of the two"
        return Outcome.Err(listOf(invalid(ref, text, ProblemCode.BIND_TARGET_SHARED)))
    }
    return Outcome.Ok(this)
}

/** A proof as the writer writes it, for the sentences he reads. */
internal fun Target.written(): String =
    when (this) {
        is Target.Pin -> "pin(${id.value})"
        is Target.File -> "file(${id.value})"
        is Target.Line -> "line(${file.value}, $number)"
        is LogRowTarget -> "row(${file.value}, $number)"
        is Target.Message -> "message(${thread.value}, \"${fragment.take(PREVIEW)}\")"
        else -> parts().ifEmpty { null }?.joinToString(" and ") { it.written() } ?: toString()
    }

private const val PREVIEW = 24
