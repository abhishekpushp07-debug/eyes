package studio.script.compiler.sem

import studio.kernel.ContactId
import studio.kernel.Fold
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.resolve.Context
import studio.script.model.ir.SeedHistory

public sealed interface Anchor {
    public val thread: ThreadId

    public data class ByText(
        override val thread: ThreadId,
        val fragment: String,
    ) : Anchor

    public data class LastFromContact(
        override val thread: ThreadId,
    ) : Anchor
}

public object ProofAnchor {
    public fun resolve(
        episode: EpisodeAst,
        contexts: Map<SourceRef, Context>,
        beats: Beats,
    ): Outcome<Map<SourceRef, Anchor>> =
        resolve(episode, contexts, beats, ChoiceContext.resolve(episode, contexts), null)

    internal class Seeds(
        val history: SeedHistory,
        val player: ContactId,
    )

    internal fun resolve(
        episode: EpisodeAst,
        contexts: Map<SourceRef, Context>,
        beats: Beats,
        choices: Map<SourceRef, Context>,
        seeds: Seeds?,
    ): Outcome<Map<SourceRef, Anchor>> {
        val previous =
            if (seeds == null) {
                emptyList()
            } else {
                seeds.history.entries.map { Candidate(it.thread, it.text, it.sender == seeds.player) }
            }
        val history = AnchorHistory(beats, previous)
        for (item in episode.items) {
            when {
                item is Item.BranchOpen -> history.enter()
                item is Item.BranchClose -> history.leave()
                item is Item.Message -> history.record(item, contexts[item.ref])
                item is Item.Choice -> history.choice(item, choices.getValue(item.ref))
            }
        }
        return history.result()
    }
}

private data class Candidate(
    val thread: ThreadId,
    val text: String,
    val player: Boolean,
)

private class AnchorHistory(
    private val beats: Beats,
    previous: List<Candidate>,
) {
    private val main = previous.toMutableList()
    private var current = main
    private val problems = mutableListOf<Problem>()
    private val anchors = mutableMapOf<SourceRef, Anchor>()

    fun enter() {
        current = main.toMutableList()
    }

    fun leave() {
        current = main
    }

    fun record(
        message: Item.Message,
        context: Context?,
    ) {
        if (context is Context.InThread) current.add(Candidate(context.id, message.text, message.me))
    }

    fun choice(
        choice: Item.Choice,
        context: Context,
    ) {
        val thread = (context as? Context.InThread)?.id
        if (choice.options.any { it.kind == OptionKind.PIN }) {
            val anchor = thread?.let { find(it, choice.prompt) }
            if (anchor != null) {
                anchors[choice.ref] = anchor
            } else {
                problems.add(
                    Problem(
                        ProblemCode.SEMANTIC_PROOF_ANCHOR_MISSING,
                        Severity.ERROR,
                        "Point the proof at an earlier message or reply in this thread.",
                        choice.ref,
                    ),
                )
            }
        }
        if (thread == null) return
        for (option in choice.options) {
            for (segment in beats.split(option.outcome, context)) {
                if (segment.speaker != null) current.add(Candidate(thread, segment.text, segment.kind == "say.me"))
            }
        }
    }

    private fun find(
        thread: ThreadId,
        prompt: String,
    ): Anchor? {
        val fragment =
            quoted
                .find(prompt)
                ?.groupValues
                ?.last()
                ?.let(Fold::normalize)
        val messages = current.asReversed().asSequence().filter { it.thread == thread }
        return when {
            fragment != null && fragment.isNotEmpty() && messages.any { fragment in Fold.normalize(it.text) } -> {
                Anchor.ByText(thread, fragment)
            }

            fragment == null && messages.any { !it.player } -> {
                Anchor.LastFromContact(thread)
            }

            else -> {
                null
            }
        }
    }

    fun result(): Outcome<Map<SourceRef, Anchor>> =
        if (problems.isEmpty()) Outcome.Ok(anchors.toMap()) else Outcome.Err(problems)

    private companion object {
        val quoted = Regex("\"([^\"]+)\"")
    }
}
