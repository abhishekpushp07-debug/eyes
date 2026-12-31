package studio.script.compiler.check

import studio.kernel.FlagExpr
import studio.kernel.Graphemes
import studio.kernel.PhoneId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryInstant
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.ArtBinding
import studio.script.compiler.lower.SameMessages
import studio.script.compiler.resolve.Media
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.Turn
import studio.script.compiler.sem.StoryNote
import studio.script.compiler.sem.straight
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import java.text.Normalizer

/** Messages marked as one are one: said by one person at one moment, letter for letter, on the phones of the same people. */
internal object SameCheck : SeasonCheck {
    /**
     * [people] are the owners of both phones, or for a group its heading in cast.toml. [app] tells a text message from one
     * in a chat. [shown] is what its `[[art]]` says. [road] is the IF around the message, and [hands] is whenever its
     * phone is in the hand from then on.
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
        val shown: Map<String, String>,
        val road: Set<FlagExpr.Term>,
        val hands: List<Hand>,
    ) {
        val ref get() = copy.message.ref
        val name get() = "the one at ${ref.file}:${ref.line}"
    }

    /** A note that puts a phone into the hand, and the IF around it. */
    private class Hand(
        val phone: PhoneId?,
        val ref: SourceRef,
        val road: Set<FlagExpr.Term>,
    )

    override fun check(input: SeasonInput): List<Problem> {
        val hands = input.tree.episodes.map { hands(input, it) }
        val all =
            input.tree.episodes.flatMapIndexed { index, episode ->
                placed(input, episode, hands[index], hands.drop(index.inc()).flatten())
            }
        return all.groupBy { it.copy.id }.values.mapNotNull { fault(it) ?: half(it) } +
            input.tree.episodes.flatMap { mixed(input, it) }
    }

    private fun hands(
        input: SeasonInput,
        episode: SeasonEpisode,
    ): List<Hand> =
        episode.story.notes<StoryNote.Phone>().map { it.note }.map { note ->
            Hand(
                input.source.phones
                    ?.turn(note)
                    ?.device
                    ?.id,
                note.ref,
                episode.around(note.ref).road(),
            )
        }

    /** Every mixture of copies is an answer of its own, and there is an end to what anybody can count. */
    private fun mixed(
        input: SeasonInput,
        episode: SeasonEpisode,
    ): List<Problem> {
        val same = SameMessages(episode, input.tree.resolved.contexts)
        return episode.bindings.overrides.targets.mapNotNull { (ref, targets) ->
            val most = targets.firstNotNullOfOrNull(same::most) ?: return@mapNotNull null
            val message =
                "This answer takes in more messages with copies than can be mixed. Whoever points at some of them " +
                    "on one phone and at the rest on another is told that he is wrong. Ask for at most $most of them."
            fault(ProblemCode.STORY_SAME_MESSAGE_DIFFERS, message, ref).copy(severity = Severity.WARNING)
        }
    }

    private fun placed(
        input: SeasonInput,
        episode: SeasonEpisode,
        here: List<Hand>,
        after: List<Hand>,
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
            val open = episode.around(message.ref)
            // Where the phone was in the hand before the IF, whoever does not take that road holds it as well.
            val before = turn?.note?.ref ?: message.ref
            val split = open != null && (turn == null || before.line < open.ref.line)
            val later = (here.filter { it.ref.line > message.ref.line } + after).filter { it.phone == turn?.device?.id }
            Placed(
                copy,
                turn,
                sender?.value,
                input.tree.resolved.times[message.ref],
                people,
                chat?.host?.let { apps[it] ?: it.value },
                episode.media[message.ref]?.media.orEmpty(),
                episode.bindings.overrides.art[message.ref]
                    ?.shown()
                    .orEmpty(),
                open.road(),
                listOf(Hand(turn?.device?.id, before, emptySet())).filter { split } + later,
            )
        }
    }

    /** The IF that this line stands in. */
    private fun SeasonEpisode.around(line: SourceRef): Item.BranchOpen? =
        ast
            ?.items
            .orEmpty()
            .takeWhile { it.ref != line }
            .lastOrNull { it is Item.BranchOpen || it is Item.BranchClose } as? Item.BranchOpen

    private fun Item.BranchOpen?.road(): Set<FlagExpr.Term> =
        this
            ?.expr
            ?.terms
            .orEmpty()
            .toSet()

    /** What the player sees of a picture, a film or a voice note, with its details. */
    private fun ArtBinding.shown(): Map<String, String> =
        mapOf(
            "assets" to assets.joinToString(),
            "alt" to alt,
            "taken" to taken,
            "sent" to sent,
            "device" to device,
        ).mapValues { it.value.orEmpty() }

    private fun fault(marked: List<Placed>): Problem? {
        val first = marked.first()
        if (marked.size == ALONE) {
            val alone = "Only this message is marked '# SAME: ${first.copy.id}'. Mark the other one too"
            return problem("$alone, or take this one out where the player gave it as an answer.", first)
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
        val other = first.name
        return when {
            copy.at != first.at -> {
                "This message came on ${copy.at?.date} at ${copy.at?.clock}, $other on ${first.at?.date} at " +
                    "${first.at?.clock}. Give both the same date and minute."
            }

            copy.copy.words != first.copy.words -> {
                val (here, there) = marked(copy.copy.words, first.copy.words)
                "This message differs from $other. Here: '$here'. There: '$there'. Copy the words of one over the other."
            }

            copy.media != first.media -> {
                "This message carries other pictures, sounds or files than $other. Write the same tag before both, such as '[photo]'."
            }

            first.shown.isNotEmpty() && copy.shown.isNotEmpty() && copy.shown != first.shown -> {
                val key = first.shown.keys.first { copy.shown[it] != first.shown[it] }
                "The '[[art]]' of this message has $key = '${copy.shown[key]}', that of $other has " +
                    "'${first.shown[key]}'. One message shows the same on both phones."
            }

            else -> {
                apart(first, copy)
            }
        }
    }

    /** Alike in every letter, and still not one message: from somebody else, in another chat, or not there for everybody. */
    private fun apart(
        first: Placed,
        copy: Placed,
    ): String? {
        val other = first.name
        return when {
            copy.sender != first.sender -> {
                "This message is from another person than $other, so it cannot be the same. ME is somebody else on " +
                    "each phone: write the name of whoever sent it before both."
            }

            copy.people != first.people -> {
                "This is another conversation than that of $other. A message between two people lies on their two " +
                    "phones, one to a group in the same group."
            }

            copy.app != first.app -> {
                "This message came in '${copy.app}', $other in '${first.app}'. One message lies in the same app on both phones."
            }

            else -> {
                (missing(copy, first) ?: missing(first, copy))?.let {
                    "Only one of this message and $other is there on some roads. Put both under the same '% IF', or " +
                        "neither. Whoever did not take that road has this phone too, from ${it.file}:${it.line} on."
                }
            }
        }
    }

    /** Where he holds the phone on a road that leaves [one] out and brings the other. */
    private fun missing(
        one: Placed,
        other: Placed,
    ): SourceRef? =
        one.hands
            .find { hand ->
                val road = hand.road + other.road
                !road.containsAll(one.road) && road.none { it.copy(negated = !it.negated) in road }
            }?.ref

    /** Without a file one phone shows a grey card where the other shows the picture. */
    private fun half(marked: List<Placed>): Problem? {
        val (bound, bare) = marked.partition { it.shown.isNotEmpty() }
        val there = bound.firstOrNull()?.ref ?: return null
        val message = "Only the message at ${there.file}:${there.line} has an '[[art]]'. Give this copy of it the same."
        return bare.firstOrNull()?.let { problem(message, it).copy(severity = Severity.WARNING) }
    }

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

    /** Nobody sees which space it is, which dash, which quote, whether a dot is a letter's own, or a sign that only joins. */
    private fun looks(letter: String): String {
        val plain = Normalizer.normalize(letter, Normalizer.Form.NFKC).straight()
        val seen = plain.filterNot { Character.getType(it) == Character.FORMAT.toInt() }
        return twins.fold(seen) { text, (signs, sign) -> text.replace(signs, sign) }
    }

    private val twins = listOf(Regex("""[\p{Pd}−]""") to "-", Regex("['‘’‚‛`´]") to "'", Regex("[|।]") to "|")

    private fun named(letter: String): String =
        letter.codePoints().toArray().joinToString(" + ") { Character.getName(it).orEmpty().lowercase() }

    private fun problem(
        message: String,
        at: Placed,
    ) = fault(ProblemCode.STORY_SAME_MESSAGE_DIFFERS, message, at.ref)

    private const val NONE = 0
    private const val ALONE = 1
}
