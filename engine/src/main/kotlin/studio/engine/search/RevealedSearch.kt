package studio.engine.search

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.RevealedWorld
import studio.engine.edit.asRead
import studio.engine.edit.lastWords
import studio.engine.edit.readable
import studio.engine.query.InteractionView
import studio.engine.vm.Input
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation

private typealias VisibleRows = Map<Ctx, PersistentList<Item>>

/** One episode of one save. Never retain a world or a prefix backed by unrevealed items. */
internal class RevealedSearch private constructor(
    private val rows: VisibleRows,
    private val messages: SearchIndex<Ctx>,
    private val searchable: SearchIndex<Ctx>,
    private val earlier: EarlierMessages?,
    private val words: Map<Ctx, Map<Int, String?>> = emptyMap(),
) {
    /**
     * Both arguments are complete snapshots of what is currently visible. Dropping a context,
     * rewinding or replacing a row invalidates its old postings, even at the same sequence number.
     */
    fun update(
        view: RevealedWorld,
        contexts: Set<Ctx>,
        displayed: List<DisplayedText> = emptyList(),
    ): RevealedSearch = update(contexts.associateWith(view::items), displayed, view.lastWords)

    fun update(
        available: Map<Ctx, List<Item>>,
        displayed: List<DisplayedText>,
        lastWords: Map<Ctx, Map<Int, String?>> = emptyMap(),
    ): RevealedSearch {
        val base = if (words == lastWords && extendsRows(available)) this else empty(earlier)
        val next = mutableMapOf<Ctx, PersistentList<Item>>()
        var index = base.messages
        for ((ctx, prefix) in available) {
            var items = base.rows[ctx] ?: persistentListOf()
            for (position in items.size until prefix.size) {
                val item = prefix[position]
                if (item is Item.Bubble) index = index.message(ctx, item, lastWords[ctx])
                items = items.adding(item)
            }
            next[ctx] = items
        }
        val shown = displayed.filterNot { lastWords[it.context].tookDown(it.source.seq) }
        return RevealedSearch(next, index, index.withDisplay(next, shown), earlier, lastWords)
    }

    fun query(request: Query<Ctx>): List<Hit<Ctx>> = searchable.query(request).toPersistentList()

    fun countBetween(
        from: StoryInstant,
        to: StoryInstant,
    ): Int = searchable.countBetween(from, to)

    /** The time picker counts a voice note once even if its caption and transcript both have postings. */
    fun countMessages(
        from: StoryInstant,
        to: StoryInstant,
    ): Int = messages.countBetween(from, to)

    /** The view gates presentation. The host must supply eligibility without inspecting option targets. */
    fun messageAnswer(
        view: RevealedWorld,
        location: Location<Ctx>,
        acceptsMessages: (InteractionView) -> Boolean,
    ): Input.Submit? {
        val interaction = view.interaction ?: return null
        if (interaction.present != Presentation.TOOL && interaction.present != Presentation.ACTION) return null
        val ctx = location.context as? OpContext.InThread ?: return null
        val original = rows[ctx]?.item(location.seq) as? Item.Bubble ?: return null
        if (view.items(ctx).item(location.seq) !== original || !acceptsMessages(interaction)) return null
        if (view.readable(ctx, original.seq) == null) return null
        return view.asRead(Input.Submit(interaction.index, ctx.id, original.seq))
    }

    private fun extendsRows(available: Map<Ctx, List<Item>>): Boolean =
        rows.all { (context, seen) ->
            val next = available[context] ?: return@all false
            next.size >= seen.size && seen.indices.all { seen[it] === next[it] }
        }

    companion object {
        fun empty(earlier: EarlierMessages? = null): RevealedSearch {
            val live = SearchIndex.empty<Ctx>()
            val index = if (earlier == null) live else live.withHistory(earlier::entries)
            return RevealedSearch(emptyMap(), index, index, earlier)
        }
    }
}

private fun SearchIndex<Ctx>.message(
    context: Ctx,
    row: Item.Bubble,
    words: Map<Int, String?>?,
): SearchIndex<Ctx> {
    val text = if (words != null && row.seq in words) words[row.seq] else row.body.shownText()
    if (text == null) return this
    val field =
        when (row.body) {
            is Body.Text, is Body.Forward -> SearchField.MESSAGE
            is Body.Doc -> SearchField.FILE_NAME
            is Body.Media -> SearchField.CAPTION
        }
    val address = Location(context, row.seq.toLong(), field)
    return plus(SearchEntry(address, row.at, row.from), text)
}

private fun SearchIndex<Ctx>.withDisplay(
    rows: VisibleRows,
    displayed: List<DisplayedText>,
): SearchIndex<Ctx> {
    if (displayed.isEmpty()) return this
    val unique = mutableMapOf<Location<Ctx>, DisplayedText?>()
    for (part in displayed) {
        val seq = part.source.seq.toLong()
        if (rows[part.context]?.item(seq) !== part.source) continue
        val key = Location(part.context, seq, part.field)
        unique[key] = if (key in unique) null else part
    }
    var result = this
    for ((key, part) in unique) {
        if (part == null) continue
        val from = (part.source as? Item.Bubble)?.from
        result = result.plus(SearchEntry(key, part.source.at, from), part.text)
    }
    return result
}

/** Whether the message [seq] says nothing any more. */
internal fun Map<Int, String?>?.tookDown(seq: Int): Boolean = this != null && seq in this && this[seq] == null

private fun List<Item>.item(seq: Long): Item? = getOrNull(binarySearchBy(seq) { it.seq.toLong() })
