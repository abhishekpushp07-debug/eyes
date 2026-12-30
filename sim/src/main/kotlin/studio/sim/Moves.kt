package studio.sim

import studio.kernel.PinId
import studio.kernel.Rng

/** Collect input values from one interaction view. Equal inputs are offered once in stable source order. */
internal class Moves<I : Any>(
    seed: Rng,
) {
    private var random = seed
    private val inputs = linkedMapOf<I, Move<I>>()

    fun valid(): List<Move<I>> = inputs.values.toList()

    fun send(input: I) = add(Move(input, MoveKind.SEND))

    fun wait(move: Move<I>?) {
        if (move != null) add(move)
    }

    fun offer(
        claim: I,
        decline: I?,
    ) {
        add(Move(claim, MoveKind.CLAIM))
        if (decline != null) add(Move(decline, MoveKind.DECLINE))
    }

    fun option(
        key: OptionKey,
        tried: Boolean,
        right: Boolean,
        input: I,
    ) {
        if (!tried) add(Move(input, MoveKind.CHOOSE, key, right))
    }

    fun proof(
        held: List<PinId>,
        shown: Set<PinId>,
        dismiss: I?,
        matches: Map<PinId, EvidenceMatch>,
        present: (PinId) -> I,
    ) {
        for (pin in held) {
            if (pin in shown) continue
            val answer = matches[pin]
            add(Move(present(pin), MoveKind.PRESENT, answer?.key, answer?.right == true))
        }
        if (dismiss != null) add(Move(dismiss, MoveKind.DISMISS))
    }

    /** No [miss] where the engine refuses every answer that is none. */
    fun targets(
        listed: List<Move<I>>,
        miss: I?,
    ) {
        require(listed.none { it.input == miss })
        listed.forEach(::add)
        if (miss != null) add(Move(miss, MoveKind.TARGET, right = false))
    }

    fun <T : Any> fill(
        correct: List<T>,
        bank: List<T>,
        unknown: T?,
        build: (List<T>) -> I,
    ) {
        require(bank.isNotEmpty() && correct.all { it in bank })
        add(Move(build(correct), MoveKind.FILL, right = true))
        if (unknown != null && unknown in bank) {
            val blanks = List(correct.size) { unknown }
            add(Move(build(blanks), MoveKind.FILL, right = blanks == correct))
        }
        val sample =
            List(correct.size) {
                val (index, next) = random.nextInt(bank.size)
                random = next
                bank[index]
            }
        add(Move(build(sample), MoveKind.FILL, right = sample == correct))
    }

    /** After every built-in move, so that an empty list leaves the choice and its random draw as they were. */
    fun append(more: List<Move<I>>) = more.forEach(::add)

    private fun add(move: Move<I>) {
        inputs.putIfAbsent(move.input, move)
    }
}
