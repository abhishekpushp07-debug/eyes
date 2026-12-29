package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.ThreadId
import studio.script.compiler.lower.SameMessages
import studio.script.compiler.resolve.SeasonEpisode

/** A message marked as the same stands at least twice, each time in another conversation, and always from one person. */
internal object SameCheck : SeasonCheck {
    private class Placed(
        val copy: SameMessages.Copy,
        val sender: String?,
        val file: String,
    )

    override fun check(input: SeasonInput): List<Problem> {
        val all = input.tree.episodes.flatMap { episode -> placed(input, episode) }
        return all.groupBy { it.copy.id }.values.mapNotNull(::fault)
    }

    private fun placed(
        input: SeasonInput,
        episode: SeasonEpisode,
    ): List<Placed> =
        SameMessages(episode, input.tree.resolved.contexts).copies.map { copy ->
            val phone =
                input.source.phones
                    ?.turnAt(episode.story, copy.message.ref.line)
                    ?.device
            val name =
                if (copy.message.me &&
                    phone != null
                ) {
                    phone.owner
                } else {
                    input.source.written
                        .resolve(copy.message.who)
                        ?.id
                }
            Placed(copy, name?.value, copy.message.ref.file)
        }

    private fun fault(marked: List<Placed>): Problem? {
        val first = marked.first()
        val places = mutableSetOf<ThreadId>()
        val twice = marked.firstOrNull { !places.add(it.copy.thread) }
        val other = marked.firstOrNull { it.sender != first.sender }
        val above = "the one at ${first.file}:${first.copy.message.ref.line}"
        val (words, at) =
            when {
                marked.size == ALONE -> {
                    "Only this message is marked '# SAME: ${first.copy.id}'. Mark the other one too." to
                        first
                }

                twice != null -> {
                    "Another message of this conversation has the same mark. A copy lies on another phone." to
                        twice
                }

                other != null -> {
                    "This message is from another person than $above, so it cannot be the same." to other
                }

                else -> {
                    return null
                }
            }
        return Problem(ProblemCode.STORY_SAME_MESSAGE_DIFFERS, Severity.ERROR, words, at.copy.message.ref)
    }

    private const val ALONE = 1
}
