package studio.script.compiler.check

import studio.kernel.Graphemes
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.StoryInstant
import studio.script.compiler.lower.SameMessages
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.Turn
import studio.script.model.ContactKind
import studio.script.model.ThreadKind

/** Messages marked as one are one: said by one person at one moment, letter for letter, on the phones of the same people. */
internal object SameCheck : SeasonCheck {
    /** [people] are the owners of both phones, or for a group its heading in cast.toml. */
    private class Placed(
        val copy: SameMessages.Copy,
        val turn: Turn?,
        val sender: String?,
        val at: StoryInstant?,
        val people: Any?,
    ) {
        val ref get() = copy.message.ref
    }

    override fun check(input: SeasonInput): List<Problem> {
        val all = input.tree.episodes.flatMap { episode -> placed(input, episode) }
        return all.groupBy { it.copy.id }.values.mapNotNull(::fault)
    }

    private fun placed(
        input: SeasonInput,
        episode: SeasonEpisode,
    ): List<Placed> {
        val cast = input.source.written
        val player = cast.contacts.find { it.kind == ContactKind.ME }?.id
        return SameMessages(episode, input.tree.resolved.contexts).copies.map { copy ->
            val message = copy.message
            val turn = input.source.phones?.turnAt(episode.story, message.ref.line)
            val owner = turn?.device?.owner
            val sender = if (message.me && owner != null) owner else cast.resolve(message.who)?.id
            val chat =
                input.source.cast.threads
                    .find { it.id == copy.thread }
            val people =
                if (chat?.kind == ThreadKind.GROUP) {
                    chat.written.substringAfter('/')
                } else {
                    chat?.members.orEmpty().toSet() - player + owner
                }
            Placed(copy, turn, sender?.value, input.tree.resolved.times[message.ref], people)
        }
    }

    private fun fault(marked: List<Placed>): Problem? {
        val first = marked.first()
        if (marked.size == ALONE) {
            return problem("Only this message is marked '# SAME: ${first.copy.id}'. Mark the other one too.", first)
        }
        val phones = mutableSetOf<Any>()
        return marked.firstNotNullOfOrNull { copy ->
            val message =
                if (phones.add(copy.turn?.device?.id ?: copy.copy.thread)) {
                    unlike(first, copy)
                } else {
                    "Another message on this phone has the same mark. A copy lies on another phone."
                }
            message?.let { problem(it, copy) }
        }
    }

    private fun unlike(
        first: Placed,
        copy: Placed,
    ): String? {
        val other = "the one at ${first.ref.file}:${first.ref.line}"
        return when {
            copy.at != first.at -> {
                "This message came on ${copy.at?.date} at ${copy.at?.clock}, $other on ${first.at?.date} at ${first.at?.clock}."
            }

            copy.copy.words != first.copy.words -> {
                val (here, there) = marked(copy.copy.words, first.copy.words)
                "This message differs from $other. Here: '$here'. There: '$there'."
            }

            copy.sender != first.sender -> {
                "This message is from another person than $other, so it cannot be the same."
            }

            copy.people != first.people -> {
                "This is another conversation than that of $other. A message between two people lies on their two " +
                    "phones, one to a group in the same group."
            }

            else -> {
                null
            }
        }
    }

    /** Both texts with the first letter that differs in brackets, a letter being what a reader calls one. */
    private fun marked(
        here: String,
        there: String,
    ): List<String> {
        val lengths = generateSequence(NONE, Int::inc)
        val same = lengths.takeWhile { Graphemes.take(here, it) == Graphemes.take(there, it) }.last()
        return listOf(here, there).map { text ->
            val before = Graphemes.take(text, same)
            val letter = Graphemes.take(text, same.inc()).removePrefix(before)
            "$before[$letter]${text.removePrefix(before).removePrefix(letter)}"
        }
    }

    private fun problem(
        message: String,
        at: Placed,
    ) = fault(ProblemCode.STORY_SAME_MESSAGE_DIFFERS, message, at.ref)

    private const val NONE = 0
    private const val ALONE = 1
}
