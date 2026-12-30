package studio.script.compiler.check

import studio.kernel.FlagExpr
import studio.kernel.Graphemes
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.StoryInstant
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.SameMessages
import studio.script.compiler.resolve.Media
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.Turn
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import java.text.Normalizer

/** Messages marked as one are one: said by one person at one moment, letter for letter, on the phones of the same people. */
internal object SameCheck : SeasonCheck {
    /**
     * [people] are the owners of both phones, or for a group its heading in cast.toml. [app] tells a text message from one
     * in a chat. [road] is the IF around the message, and [split] says that its phone is in the hand on other roads too.
     */
    @Suppress("LongParameterList") // One flat record of all that two copies must share.
    private class Placed(
        val copy: SameMessages.Copy,
        val turn: Turn?,
        val sender: String?,
        val at: StoryInstant?,
        val people: Any?,
        val app: String?,
        val media: List<Media>,
        val road: Set<FlagExpr.Term>,
        val split: Boolean,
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
        val apps =
            input.source.manifest.apps
                .associate { it.id to it.label }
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
            val open = episode.around(message)
            Placed(
                copy,
                turn,
                sender?.value,
                input.tree.resolved.times[message.ref],
                people,
                chat?.host?.let { apps[it] ?: it.value },
                episode.media[message.ref]?.media.orEmpty(),
                open
                    ?.expr
                    ?.terms
                    .orEmpty()
                    .toSet(),
                open != null && (turn == null || turn.note.ref.line < open.ref.line),
            )
        }
    }

    /** The IF that this message stands in. */
    private fun SeasonEpisode.around(message: Item.Message): Item.BranchOpen? =
        ast
            ?.items
            .orEmpty()
            .takeWhile { it !== message }
            .lastOrNull { it is Item.BranchOpen || it is Item.BranchClose } as? Item.BranchOpen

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

            copy.media != first.media -> {
                "This message carries other pictures, sounds or files than $other. Write the same tag before both, such as '[photo]'."
            }

            copy.sender != first.sender -> {
                "This message is from another person than $other, so it cannot be the same."
            }

            copy.people != first.people -> {
                "This is another conversation than that of $other. A message between two people lies on their two " +
                    "phones, one to a group in the same group."
            }

            copy.app != first.app -> {
                "This message came in '${copy.app}', $other in '${first.app}'. One message lies in the same app on both phones."
            }

            missing(copy, first) || missing(first, copy) -> {
                "Only one of this message and $other is there on some roads. Put both under the same '% IF', or neither."
            }

            else -> {
                null
            }
        }
    }

    /** On a road that leaves [one] out, although its phone is in the hand, the other must be missing too. */
    private fun missing(
        one: Placed,
        other: Placed,
    ): Boolean = one.split && !other.road.containsAll(one.road)

    /** Both texts with the first letter that differs in brackets, a letter being what a reader calls one. */
    private fun marked(
        here: String,
        there: String,
    ): List<String> {
        val lengths = generateSequence(NONE, Int::inc)
        val same = lengths.takeWhile { Graphemes.take(here, it) == Graphemes.take(there, it) }.last()
        val before = Graphemes.take(here, same)
        val letters = listOf(here, there).map { Graphemes.take(it, same.inc()).removePrefix(before) }
        val alike = letters.map(::looks).distinct().size == ALONE
        return listOf(here, there).zip(letters) { text, letter ->
            "$before[${if (alike) named(letter) else letter}]${text.removePrefix(before).removePrefix(letter)}"
        }
    }

    /** Nobody sees which space it is, whether a dot is a letter's own, or a sign that only joins. */
    private fun looks(letter: String): String =
        Normalizer
            .normalize(
                letter,
                Normalizer.Form.NFKC,
            ).filterNot { Character.getType(it) == Character.FORMAT.toInt() }

    private fun named(letter: String): String =
        letter.codePoints().toArray().joinToString(" + ") { Character.getName(it).orEmpty().lowercase() }

    private fun problem(
        message: String,
        at: Placed,
    ) = fault(ProblemCode.STORY_SAME_MESSAGE_DIFFERS, message, at.ref)

    private const val NONE = 0
    private const val ALONE = 1
}
