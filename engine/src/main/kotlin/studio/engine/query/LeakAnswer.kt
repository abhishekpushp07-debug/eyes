package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.phone.conversationsInHand
import studio.engine.phone.hasHeld
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ir.Body
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.story.LedgerTable

/** Null while nobody asks, and in a world in which no sentence came back: then the question stays a list. */
internal fun SessionState.leak(met: Set<ContactId> = emptySet()): Ledgers.Leak? {
    val prompt = interaction?.takeIf { it.tool == "leak" } ?: return null
    val pack = view.pack ?: return null
    val rows =
        LedgerTable.TABLE
            .of(pack)
            ?.leaks
            .orEmpty()
    val row = rows.find { pack.ops.getOrNull(it.at) == Op.Ask(prompt.index) } ?: return null
    val came = row.came.firstNotNullOfOrNull { came(pack, it) } ?: return null
    val options = pack.interactions[prompt.index].options
    val asksForAFace = options.any { option -> option.targets.any { it is ContactTarget } }
    val faces = if (asksForAFace) faces(met) else persistentListOf()
    return Ledgers.Leak(prompt.index, came, Ledgers.versions(this, row.fact), faces)
}

/** What the list of answers may name: nobody whom he does not know, and no message that he has not sent. */
internal fun Ledgers.Leak.holds(target: Target): Boolean =
    when (target) {
        is ContactTarget -> target.id in faces
        is Target.Message -> target in messages
        else -> false
    }

/** His own messages as a question can name them. */
internal val Ledgers.Leak.messages: List<Target.Message> get() = mine.map { Target.Message(it.on, it.words) }

private fun SessionState.came(
    pack: EpisodePack,
    pc: Int,
): Ledgers.Came? {
    val seq = view.playedAt(pc) ?: return null
    val context =
        pack.ops
            .take(pc)
            .filterIsInstance<Op.Enter>()
            .lastOrNull()
            ?.context ?: OpContext.InScene
    val thread = (context as? OpContext.InThread)?.id
    return when (val row = view.row(context, seq)) {
        is Item.Bubble -> (row.body as? Body.Text)?.let { Ledgers.Came(row.from, thread, seq, it.text) }
        is Item.Narration -> Ledgers.Came(null, thread, seq, row.beats.joinToString(" "))
        else -> null
    }
}

/**
 * Everybody he has a conversation with on this phone, or has met in one or face to face, this evening or [before] it, as
 * the title lists them. The order says nothing. Whoever writes to him on another phone alone stays away from the list.
 */
private fun SessionState.faces(before: Set<ContactId>): PersistentList<ContactId> {
    val here = view.conversationsInHand
    val elsewhere = (view.raw.cast.threads - here.toSet()).flatMap { it.members } - here.flatMap { it.members }.toSet()
    return metIn(here, before - elsewhere.toSet())
}

/** Everybody he has met, on whatever phone he has held. A name that he learned there he can read anywhere. */
internal fun SessionState.metAnywhere(): PersistentList<ContactId> =
    metIn(
        view.raw.cast.threads
            .filter { view.hasHeld(it.id) },
    )

private fun SessionState.metIn(
    chats: List<ThreadDef>,
    before: Set<ContactId> = emptySet(),
): PersistentList<ContactId> {
    val cast = view.raw.cast
    val seen = chats.filter { it.preexisting || view.items(OpContext.InThread(it.id)).isNotEmpty() }
    val rooms = Watching(this, emptyList())
    val here = view.items(OpContext.InScene).mapNotNull { (it as? Item.Bubble)?.from }.toSet()
    return cast.contacts
        .filter { it.kind == ContactKind.PERSON }
        .filter { person -> person.id in before || person.id in here || seen.any { rooms.met(person.id, it.id) } }
        .map { it.id }
        .toPersistentList()
}
