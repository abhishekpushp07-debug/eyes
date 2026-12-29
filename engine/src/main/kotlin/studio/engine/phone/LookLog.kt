package studio.engine.phone

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.session.SessionState
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.Details
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Phrase
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.LockDef
import studio.script.model.story.LockTable
import studio.script.model.story.LookCost

/**
 * One first look at a thing on somebody else's phone, and what that phone's clock said when it was opened.
 * A wrong try at a lock is a look too, see [wrongTry]. No page may print what was typed.
 */
public data class LookEntry(
    val phone: PhoneId,
    val target: Target,
    val at: StoryInstant,
)

/** A look as a save keeps it. It has no minute: that follows from the order and the packs. */
internal data class Look(
    val season: String,
    val episode: Int,
    val phone: PhoneId,
    /** The row that brought the phone, so that each examination has its own purse. */
    val since: Int,
    val target: Target,
) {
    fun belongsTo(key: EpisodeKey): Boolean = season == key.season.value && episode == key.episode
}

/** The whole log of the season. S02's save field `ViewState.Player.looks` comes in here, and only here. */
internal val SessionState.looks: List<Look> get() = emptyList()

internal fun List<Look>.during(
    episode: EpisodeKey,
    hand: Phones.Hand,
): List<Target> = filter { it.belongsTo(episode) && it.phone == hand.phone && it.since == hand.since }.map(Look::target)

/** Each entry begins where the one before it ended. The first begins when the phone came. */
internal fun looks(
    phone: PhoneId,
    from: StoryInstant,
    seen: List<Target>,
    minutes: LookMinutes,
): PersistentList<LookEntry> {
    var at = from
    return seen
        .mapNotNull(Target::thing)
        .distinct()
        .map { thing -> LookEntry(phone, thing, at).also { at += minutes.of(thing).toLong() } }
        .toPersistentList()
}

/**
 * The thing that a player opens to reach this. Null: the way there is free, like an app or a list.
 * A line, a row or a detail belongs to its page, so nobody pays twice for one paper.
 */
internal fun Target.thing(): Target? =
    when (this) {
        is Target.Thread, is Target.File -> this
        is Target.Message -> Target.Thread(thread)
        is Target.Line -> Target.File(file)
        is Target.Hotspot -> Target.File(asset)
        is LogRowTarget -> Target.File(file)
        is DetailTarget -> Target.File(asset)
        is Phrase -> if (of is Target.Text) this else of.thing()
        else -> (this as? Details)?.of?.thing()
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
