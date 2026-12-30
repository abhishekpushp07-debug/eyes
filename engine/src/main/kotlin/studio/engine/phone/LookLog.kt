package studio.engine.phone

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.session.ViewState
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.Phrase
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.LockDef
import studio.script.model.story.LockTable
import studio.script.model.story.LookCost
import studio.script.model.story.PhotoTable
import studio.script.model.story.thing

internal typealias Look = ViewState.Look

/** The whole log of the season. A look has no minute of its own: that follows from the order and the packs. */
internal val SessionState.looks: PersistentList<Look> get() = viewState.player.looks

/** The phone that the player looks at. A title without a table of phones is one phone. */
internal val SessionState.phone: PhoneId get() = Phones.inHand(this)?.phone ?: PhotoTable.ONLY_PHONE

/** What the save writes down when he looks at [target] here and now. The only phone of a title never changes hands. */
internal fun SessionState.lookAt(target: Target): Look {
    val look = Look(episode.season.value, episode.episode, phone, target)
    return Phones.inHand(this)?.let { look.copy(since = Phones.visit(view, it)) } ?: look
}

internal fun Look.belongsTo(key: EpisodeKey): Boolean = season == key.season.value && episode == key.episode

internal fun List<Look>.during(
    episode: RevealedWorld,
    hand: Phones.Hand,
): List<Target> {
    val visit = Phones.visit(episode, hand)
    return filter { it.belongsTo(episode.raw.episode) && it.phone == hand.phone && it.since == visit }.map(Look::target)
}

/** Each entry begins where the one before it ended. The first begins when the phone came. */
internal fun looks(
    phone: PhoneId,
    from: StoryInstant,
    seen: List<Target>,
    minutes: LookMinutes,
): PersistentList<Examination.Seen> {
    var at = from
    return seen
        .mapNotNull(Target::thing)
        .distinct()
        .map { thing -> Examination.Seen(phone, thing, at).also { at += minutes.of(thing).toLong() } }
        .toPersistentList()
}

/** The lock is part of it. Otherwise the same digits at two locks would be one try. */
internal fun LockDef.wrongTry(code: String): Phrase = Phrase(Target.Text(id), code)

internal fun Target.triedAt(lock: LockDef): String? = (this as? Phrase)?.takeIf { it.of == Target.Text(lock.id) }?.words

/** What a first look takes. Only the packs decide, so an old save costs the same minutes in every later version. */
internal class LookMinutes(
    title: TitlePack,
    episode: EpisodePack,
    private val cost: LookCost,
) {
    private val papers: Set<AssetId> =
        title.files
            ?.files
            .orEmpty()
            .filter { it.source !is FileContent.Image }
            .mapTo(mutableSetOf()) { it.id }
    private val locks =
        LockTable.TABLE
            .of(episode)
            ?.locks
            .orEmpty()

    fun of(thing: Target): Int =
        when (thing) {
            is Target.Thread -> cost.chat
            is Target.File -> if (thing.id in papers) cost.paper else cost.picture
            else -> locks.firstOrNull { thing.triedAt(it) != null }?.minutes ?: FREE
        }

    private companion object {
        const val FREE = 0
    }
}
