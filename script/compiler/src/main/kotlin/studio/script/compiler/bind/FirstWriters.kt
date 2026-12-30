package studio.script.compiler.bind

import studio.kernel.ContactId
import studio.kernel.Fold
import studio.kernel.SourceRef
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.isPassedOn
import studio.script.compiler.resolve.shownText
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.story.RoomSpeeches

/** Everybody who may turn out to be the first writer of [words], the oldest first. */
internal class PassedOn(
    val words: String,
    val writers: List<Writer>,
    /** On some road, nobody the player has read wrote it himself. */
    val unknown: Boolean,
) {
    class Writer(
        val who: ContactId,
        val thread: ThreadId?,
    )
}

/**
 * Whose words a forwarded message repeats. In the room it is the oldest message with the same words, or the same picture, that
 * is no forward itself, among those the player has seen by then. Before he plays, only a message on every road is certain.
 */
internal class FirstWriters(
    private val scope: TargetScope,
) {
    private val tree = scope.anchors.tree
    private val here = scope.anchors.episode

    private class Original(
        val writer: PassedOn.Writer,
        val things: Set<String>,
        val at: StoryInstant? = null,
        /** Its place among the lines of this episode, if whoever passes there has read it. */
        val place: Int? = null,
    )

    private val originals by lazy {
        tree.episodes
            .filter { it.number <= here.number }
            .flatMap {
                messages(
                    it,
                ) + replies(it)
            }.sortedWith(compareBy { it.at })
    }

    /** Null when the sender speaks for himself. */
    fun of(copy: Item.Message): PassedOn? {
        if (!copy.isPassedOn()) return null
        val things = things(copy, pictures(here))
        val same = originals.filter { it.things.any(things::contains) }
        val place = scope.anchors.items.indexOf(copy)
        val certain = same.indexOfFirst { it.place != null && here.branches.grantReachable(it.place, place) }
        val writers = if (certain in same.indices) same.take(certain.inc()) else same
        return PassedOn(things.joinToString(), writers.map { it.writer }, certain !in same.indices)
    }

    private fun messages(episode: SeasonEpisode): List<Original> {
        val pictures = pictures(episode)
        val items = episode.ast?.items.orEmpty()
        return items.withIndex().mapNotNull { (index, item) ->
            val from = (item as? Item.Message)?.takeUnless { it.isPassedOn() }?.let { tree.resolved.speakers[it.ref] }
            from?.let {
                val thread = (tree.resolved.contexts[item.ref] as? Context.InThread)?.id
                val place = index.takeIf { episode.number == here.number && !isPast(thread) }
                Original(PassedOn.Writer(from, thread), things(item, pictures), tree.resolved.times[item.ref], place)
            }
        }
    }

    /** What an option lets somebody write. The label is the player's own message. */
    private fun replies(episode: SeasonEpisode): List<Original> {
        val player = tree.cast.contacts.firstOrNull { it.kind == ContactKind.ME }
        return episode.ast?.items.orEmpty().filterIsInstance<Item.Choice>().flatMap { it.options }.flatMap { option ->
            val room = RoomSpeeches(tree.cast)
            val said =
                option.outcome
                    .split('·')
                    .flatMap { room.hear(it) }
                    .map { it.who to it.words }
            (said + listOfNotNull(player?.let { it.id to option.label })).map { (who, words) ->
                Original(PassedOn.Writer(who, null), setOf(Fold.normalize(words)))
            }
        }
    }

    /** A picture is known by itself, whatever stands under it. */
    private fun things(
        message: Item.Message,
        pictures: Map<SourceRef, Set<String>>,
    ): Set<String> = pictures[message.ref] ?: setOf(Fold.normalize(message.shownText()))

    private fun pictures(episode: SeasonEpisode): Map<SourceRef, Set<String>> {
        val file = if (episode.number == here.number) scope.file else episode.bindings.overrides.file
        val anchors = Anchors(tree, episode)
        return file
            ?.blocks("art")
            .orEmpty()
            .mapNotNull { ArtBinding.read(anchors, it).getOrNull() }
            .associate { it.item.ref to it.assets.toSet() }
    }

    /** An old chat lies there closed until its file is found. */
    private fun isPast(thread: ThreadId?): Boolean =
        tree.cast.threads.any {
            it.id == thread &&
                it.kind == ThreadKind.ARCHIVE
        }
}
