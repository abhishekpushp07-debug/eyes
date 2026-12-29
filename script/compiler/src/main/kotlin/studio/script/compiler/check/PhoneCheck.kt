package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.PhoneCast
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds
import studio.script.compiler.sem.StoryNote
import studio.script.compiler.sem.noteProblem
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind

/** At every line it is certain whose phone the player holds, and nothing waits for him on a phone that he does not hold. */
internal object PhoneCheck : SeasonCheck {
    private val people = setOf(ThreadKind.CHAT, ThreadKind.SMS, ThreadKind.UNKNOWN_NUMBER, ThreadKind.GROUP)

    /** What only somebody with the phone in the hand can live through. */
    private val live =
        setOf(EventKinds.NARRATION, EventKinds.LOCATION, EventKinds.CALL_DIALING, EventKinds.PERM_REQUEST)

    override fun check(input: SeasonInput): List<Problem> {
        val phones = input.source.phones ?: return emptyList()
        val grammar = EventGrammar(input.source.manifest)
        val player =
            input.source.written.contacts
                .find { it.kind == ContactKind.ME }
                ?.id
        val alone = phones.cast.threads.filter { it.kind in people && (it.members - setOfNotNull(player)).isEmpty() }
        return input.tree.episodes.flatMap { episode ->
            strangers(phones, episode) + beginning(phones, episode) + absent(grammar, episode) +
                headings(episode, alone)
        }
    }

    /** With a file of phones, everybody named in a note has one there or is a guest on one. */
    private fun strangers(
        phones: PhoneCast,
        episode: SeasonEpisode,
    ): List<Problem> =
        episode.story.notes<StoryNote.Phone>().filter { phones.turn(it.note) == null }.map {
            val known = phones.names.joinToString()
            problem(
                ProblemCode.BIND_PHONE_INVALID,
                "'${it.note.who}' has no phone in book/phones.toml: $known.",
                it.note.ref,
            )
        }

    private fun beginning(
        phones: PhoneCast,
        episode: SeasonEpisode,
    ): List<Problem> {
        val first = episode.ast?.items?.firstOrNull { it.isOnAPhone() } ?: return emptyList()
        if (phones.turnAt(episode.story, first.ref.line) != null) return emptyList()
        val message = "Say above this line whose phone the chapter begins with: '# PHONE: name, from 09:00'."
        return listOf(problem(ProblemCode.STORY_PHONE_UNSURE, message, first.ref))
    }

    private fun absent(
        grammar: EventGrammar,
        episode: SeasonEpisode,
    ): List<Problem> {
        val blocks = episode.story.notes<StoryNote.Away>().map { it.lines }
        val inside =
            episode.ast
                ?.items
                .orEmpty()
                .filter { item -> blocks.any { item.ref.line in it } }
        return inside.filter { needsHim(grammar, it) }.map {
            noteProblem("Nobody sees or answers this while the phone lies away. Move it below '# AWAY END'.", it.ref)
        }
    }

    private fun needsHim(
        grammar: EventGrammar,
        item: Item,
    ): Boolean =
        when (item) {
            is Item.Choice, is Item.LedgerLine, is Item.Notif -> true
            is Item.Event -> grammar.classify(item.text).kind in live
            else -> false
        }

    /** A chat on a phone with nobody but its owner in it: the note above is missing, or the name is new. */
    private fun headings(
        episode: SeasonEpisode,
        alone: List<ThreadDef>,
    ): List<Problem> =
        episode.ast?.items.orEmpty().filterIsInstance<Item.ThreadSwitch>().mapNotNull { item ->
            val chat = alone.find { it.written == item.name } ?: return@mapNotNull null
            val message =
                "Nobody but the owner of the phone '${item.name.substringBefore('/')}' is in '${chat.title}'. " +
                    "Is the PHONE note above it right? Else declare the chat and its members in cast.toml."
            problem(ProblemCode.STORY_PHONE_UNSURE, message, item.ref)
        }

    /** A scene may open the chapter before anybody takes a phone. */
    private fun Item.isOnAPhone() = this is Item.ThreadSwitch || this is Item.Message || this is Item.Notif

    private fun problem(
        code: ProblemCode,
        message: String,
        ref: SourceRef,
    ) = Problem(code, Severity.ERROR, message, ref)
}
