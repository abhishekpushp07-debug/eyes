package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.resolve.PhoneCast
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.Turn
import studio.script.compiler.sem.StoryNote
import studio.script.compiler.sem.noteProblem
import studio.script.model.ContactKind

/** At every line it is certain whose phone the player holds, and nothing waits for him on a phone that he does not hold. */
internal object PhoneCheck : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        val phones = input.source.phones ?: return AwayCheck.onOnePhone(input)
        val lowered = input.episodes.associateBy { it.pack.header.episode }
        val chats = PhoneChats(input, phones)
        val minutes = PhoneMinutes(input)
        return PhoneFile.check(input) + PhoneLooks.check(input, phones) +
            input.tree.episodes.flatMap { episode ->
                val scene = PhoneScene(phones, episode)
                val pack = lowered.getValue(episode.number)
                strangers(input, scene) + beginning(scene) + nothing(scene) + AwayCheck.check(input, scene) +
                    minutes.check(scene, pack) +
                    chats.check(scene) + PhoneOwner.check(input, scene, pack) + PhoneReach.check(scene, pack)
            }
    }

    /** With a file of phones, everybody named in a note has one there or is a guest on one. */
    private fun strangers(
        input: SeasonInput,
        scene: PhoneScene,
    ): List<Problem> =
        scene.notes.mapNotNull { note ->
            val turn = scene.phones.turn(note)
            val player =
                input.source.written.contacts
                    .find { it.kind == ContactKind.ME }
                    ?.id
            val known = scene.phones.names
            val message =
                when {
                    turn == null -> {
                        "'${note.who}' has no phone in book/phones.toml: ${known.joinToString()}. " +
                            "Give them a '[[phone]]' with id and owner there, or take one of these."
                    }

                    turn.device.owner == player && known.size > ALONE -> {
                        "ME is whoever holds the phone. Give '${note.who}' a contact beside ME in cast.toml."
                    }

                    turn.device.owner != player && turn.holder == player -> {
                        "ME is whoever holds the phone. Say which person of the cast that is."
                    }

                    else -> {
                        return@mapNotNull null
                    }
                }
            fault(ProblemCode.BIND_PHONE_INVALID, message, note.ref)
        }

    private fun beginning(scene: PhoneScene): List<Problem> {
        val first = scene.items.firstOrNull { it.isOnAPhone() && !scene.isHeld(it.ref) } ?: return emptyList()
        val message =
            if (scene.notes.none { it.ref.line < first.ref.line }) {
                "Say above this line whose phone the chapter begins with: '# PHONE: name, from 09:00'."
            } else {
                "The '# PHONE:' note above stands in an '% IF' and ends with it, so nobody holds a phone here. " +
                    "Say above this line whose it is: '# PHONE: name, from 09:00'."
            }
        return listOf(fault(ProblemCode.STORY_PHONE_UNSURE, message, first.ref))
    }

    /** A scene may open the chapter before anybody takes a phone. */
    private fun Item.isOnAPhone() = this is Item.ThreadSwitch || this is Item.Message || this is Item.Notif

    /** The player would lay a phone down again that he has just taken up. */
    private fun nothing(scene: PhoneScene): List<Problem> {
        val used = scene.items.filter(::happens).mapNotNullTo(mutableSetOf()) { scene.turn(it.ref)?.note }
        return scene.notes.filter { it !in used && scene.phones.turn(it) != null }.map {
            noteProblem("Nothing happens on this phone before the next one. Take the note out.", it.ref)
        }
    }

    private fun happens(item: Item): Boolean =
        when (item) {
            is Item.Note, is Item.ThreadSwitch, is Item.BranchOpen, is Item.BranchClose -> false
            else -> true
        }

    private const val ALONE = 1
}

/** One episode with the phone in the hand at every line. */
internal class PhoneScene(
    val phones: PhoneCast,
    val episode: SeasonEpisode,
) {
    val items: List<Item> = episode.ast?.items.orEmpty()
    val notes: List<StoryNote.Phone> = episode.story.notes<StoryNote.Phone>().map { it.note }
    private val away = episode.story.notes<StoryNote.Away>().map { it.lines }

    fun turn(ref: SourceRef): Turn? = phones.turnAt(episode.story, ref.line)

    fun isAway(ref: SourceRef): Boolean = away.any { ref.line in it }

    /** Whether a note names the phone of this line, be it right or wrong. */
    fun isHeld(ref: SourceRef): Boolean = episode.story.phoneAt(ref.line) != null

    /** Every instruction with the turn it belongs to. */
    fun <T> rows(
        lowered: LoweredEpisode,
        read: (Turn, SourceRef, studio.script.model.ir.Op) -> List<T>,
    ): List<T> =
        lowered.pack.ops.zip(lowered.sources.refs).flatMap { (op, ref) ->
            turn(ref)?.let { read(it, ref, op) }.orEmpty()
        }
}

internal fun fault(
    code: ProblemCode,
    message: String,
    ref: SourceRef,
): Problem = Problem(code, Severity.ERROR, message, ref)
