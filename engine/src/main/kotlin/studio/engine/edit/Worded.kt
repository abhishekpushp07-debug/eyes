package studio.engine.edit

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import studio.engine.director.ItemsPrefix
import studio.engine.director.RevealedWorld
import studio.engine.field.keptPicture
import studio.engine.session.HistoryItem
import studio.engine.session.SessionState
import studio.engine.social.isDue
import studio.engine.vm.bubblesOf
import studio.engine.vm.firstMessageSequence
import studio.engine.world.Ctx
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.kernel.SeasonId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.StoryLine

/** The rows of [ctx] as they read now: the last words where they stand, and no row for a line that only brought them. */
public fun RevealedWorld.worded(ctx: Ctx): ItemsPrefix = changes(ctx)?.rows ?: items(ctx)

/** The messages of [ctx] with new words, by sequence, and the minute of the last change where the story gives one. */
public fun RevealedWorld.editedAt(ctx: Ctx): PersistentMap<Int, StoryInstant?> =
    changes(ctx)?.editedAt.orEmpty().toPersistentMap()

/**
 * The lines that gave message [seq] its words, its own first. To keep what it says now is to save a pin on the last of
 * them, and the message counts as kept when any of them is saved.
 */
public fun RevealedWorld.sources(
    ctx: Ctx,
    seq: Int,
): PersistentList<Int> =
    changes(ctx)
        ?.wordings
        ?.sources(seq)
        .orEmpty()
        .ifEmpty { listOf(seq) }
        .toPersistentList()

/**
 * The message to open for line [seq]: itself, or the message it changed, where its words stand now. Null for any other line,
 * also for an edit whose message is not known here.
 */
public fun RevealedWorld.messageBehind(
    ctx: Ctx,
    seq: Int,
): Int? {
    val rows = items(ctx)
    val row = rows.getOrNull(rows.binarySearchBy(seq) { it.seq }) ?: return null
    return if (row is Item.Bubble) seq else changes(ctx)?.ever?.behind(seq)
}

/**
 * What the player holds with [pin]: a message with its first words, or, for the line of an edit, the message with the words
 * and the minute of that edit, or a picture he took himself. It never changes afterwards.
 */
internal fun SessionState.kept(pin: PlayerPin): Item? {
    if (pin.episode != episode.episode) return null
    val context = OpContext.InThread(pin.thread)
    val rows = view.items(context)
    val row = rows.getOrNull(rows.binarySearchBy(pin.seq) { it.seq }) ?: return null
    keptPicture(pin)?.let { return Item.Bubble(row.seq, it.at, view.raw.player, it.body) }
    val event = (row as? Item.Pill)?.event?.takeIf { it.kind == Edit.EDITED } ?: return row
    val writer = view.changes(context)?.ever?.writer(row.seq, event) ?: return row
    return Item.Bubble(row.seq, row.at, writer, Body.Text(event.fields[Edit.WORDS] ?: return row))
}

/**
 * The row that says [target] to somebody who kept nothing: the message, or the line that gave it these words. Null when they
 * were changed since, or came down. The robot asks here, for it keeps no line. Without a change in the thread it is the row
 * that a submission finds.
 */
public fun World.standingSequence(
    pack: EpisodePack,
    target: Target.Message,
): Int? {
    val rows = threads[target.thread]?.items.orEmpty()
    if (rows.none(Item::changesAnother)) return firstMessageSequence(target)
    val named = pack.edits.flatMap { listOf(it.at, it.of) }.filter { it.episode == episode.episode }
    val lines = rows.map { row -> Line(named.find { pack.ops[it.pc].wrote(row) }, row) }
    val wordings = Wordings(lines, pack.edits, cast, episode.earliest)
    val now = rows.mapNotNull { wordings.row(it.seq, it) as? Item.Bubble }
    return now.bubblesOf(target).firstOrNull()?.let { wordings.sources(it.seq).last() }
}

/** Every operation has an object of its own, and its row holds the same one. Two lines can read alike. */
private fun Op.wrote(row: Item): Boolean =
    when (this) {
        is Op.Say -> row is Item.Bubble && row.body === body
        is Op.Sys -> row is Item.Pill && row.event === event
        else -> false
    }

/** The words of now, by thread and sequence. Null words were taken down. Search indexes them in place of the first ones. */
internal val RevealedWorld.lastWords: Map<Ctx, Map<Int, String?>>
    get() =
        changed.entries.associate { (thread, changes) ->
            OpContext.InThread(thread) to changes.wordings.run { changed.associateWith { now(it)?.text } }
        }

/** Changes that found no message in this episode. Theirs may stand in an earlier one. */
internal val RevealedWorld.strayEdits: Int get() = changed.values.sumOf { it.strays }

/** Only the threads with a line that could change a message. All others cost one walk over their rows. */
internal fun RevealedWorld.changedThreads(): Map<ThreadId, Changes> =
    buildMap {
        for (thread in raw.threads.keys) {
            val rows = items(OpContext.InThread(thread))
            if (rows.any(Item::changesAnother)) put(thread, changes(thread, rows))
        }
    }

/**
 * Whether [item] changes a line of a feed only later: its phone came back at an earlier minute, and the page has the words of
 * that minute. A chat shows all that it ever got.
 */
internal fun RevealedWorld.isAhead(
    thread: ThreadId,
    item: Item,
): Boolean =
    item.changesAnother && !isDue(item) && raw.cast.threads.any { it.id == thread && it.kind == ThreadKind.APP }

private fun RevealedWorld.changes(ctx: Ctx): Changes? = (ctx as? OpContext.InThread)?.let { changed[it.id] }

private fun RevealedWorld.changes(
    thread: ThreadId,
    rows: ItemsPrefix,
): Changes {
    val key = raw.episode
    val edits = pack.edits
    val lines = rows.map { row -> Line(pcOf(row.seq)?.let { StoryLine(key.season, key.episode, it) }, row) }
    val earliest = key.earliest
    val ever = Wordings(lines, edits, raw.cast, earliest)
    val (ahead, due) = lines.partition { isAhead(thread, it.item) }
    val wordings = if (ahead.isEmpty()) ever else Wordings(due, edits, raw.cast, earliest)
    val away = edits.filter { it.of.episode != it.at.episode }.mapTo(mutableSetOf<StoryLine?>()) { it.at }
    val elsewhere = (ahead + due.filter { it.op in away }).mapTo(mutableSetOf()) { it.seq }
    val now =
        rows.mapNotNull { row ->
            val item = wordings.row(row.seq, row).takeUnless { row.seq in elsewhere }
            if (item == null || item === row) item else same(item)
        }
    val strays = due.count { it.item.changesAnother && it.seq !in wordings.spent }
    return Changes(ItemsPrefix(now.toPersistentList(), revealed, told = rows), wordings, ever, strays)
}

/**
 * A line that changes a message of an earlier episode is no row in [rows] either: that message has the change.
 * [ever] knows also what a feed does not say yet at this minute, for what the player kept of it.
 */
internal class Changes(
    val rows: ItemsPrefix,
    val wordings: Wordings,
    val ever: Wordings,
    val strays: Int,
) {
    val editedAt =
        wordings.changed
            .associateWith { wordings.now(it) }
            .filterValues { it?.text != null }
            .mapValues { it.value?.changedAt }
}

/** The rows of a season as they read now. [same] keeps one object for one text. */
internal fun List<HistoryItem>.worded(
    edits: List<Edit>,
    cast: Cast,
    season: SeasonId,
    same: (HistoryItem) -> HistoryItem,
): List<HistoryItem> {
    val lines =
        filterNot { it.repeated }.map { row ->
            Line(row.op?.let { StoryLine(season, row.episode, it) }, row.item, row.seq)
        }
    val wordings = Wordings(lines, edits, cast)
    return mapNotNull { row ->
        if (row.repeated) return@mapNotNull row
        val now = wordings.row(row.seq, row.item) ?: return@mapNotNull null
        if (now === row.item) row else same(row.copy(item = now))
    }
}

/** Every episode begins with the same old rows. Only the first ones count. */
private val HistoryItem.repeated: Boolean get() = item.seq < FIRST && episode > FIRST_EPISODE

internal val Item.changesAnother: Boolean
    get() = this is Item.Pill && (event.kind == Edit.EDITED || event.kind == Edit.DELETED)

internal val EpisodePack?.edits: List<Edit> get() = this?.let(EditTable.TABLE::of)?.edit.orEmpty()

private fun Wordings.row(
    seq: Int,
    item: Item,
): Item? =
    when {
        seq in spent -> null
        item is Item.Bubble -> item.saying(now(seq))
        else -> item
    }

private fun Item.Bubble.saying(words: Wording?): Item =
    when {
        words == null || words.before.isEmpty() -> this
        words.text == null -> Item.Deleted(this)
        else -> copy(body = Body.Text(words.text))
    }

/** What stood there before the story is older than anything said in an earlier episode. */
private val EpisodeKey.earliest: Int get() = if (episode > FIRST_EPISODE) FIRST else Int.MIN_VALUE

private const val FIRST = 0
private const val FIRST_EPISODE = 1
