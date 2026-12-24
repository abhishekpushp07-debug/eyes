package studio.engine.search

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.ItemsPrefix
import studio.engine.director.RevealedWorld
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
) {
    /**
     * Both arguments are complete snapshots of what is currently visible. Dropping a context,
     * rewinding or replacing a row invalidates its old postings, even at the same sequence number.
     */
    fun update(
        view: RevealedWorld,
        contexts: Set<Ctx>,
        displayed: List<DisplayedText> = emptyList(),
    ): RevealedSearch {
        val available = contexts.associateWith(view::items)
        val base = if (extendsRows(available)) this else empty()
        val next = mutableMapOf<Ctx, PersistentList<Item>>()
        var index = base.messages
        for ((ctx, prefix) in available) {
            var items = base.rows[ctx] ?: persistentListOf()
            for (position in items.size until prefix.size) {
                val item = prefix[position]
                if (item is Item.Bubble) index = index.message(ctx, item)
                items = items.adding(item)
            }
            next[ctx] = items
        }
        return RevealedSearch(next, index, index.withDisplay(next, displayed))
    }

    fun query(request: Query<Ctx>): List<Hit<Ctx>> = searchable.query(request).toPersistentList()

    fun countBetween(
        from: StoryInstant,
        to: StoryInstant,
    ): Int = searchable.countBetween(from, to)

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
        return Input.Submit(interaction.index, ctx.id, original.seq)
    }

    private fun extendsRows(available: Map<Ctx, ItemsPrefix>): Boolean =
        rows.all { (context, seen) ->
            val next = available[context] ?: return@all false
            next.size >= seen.size && seen.indices.all { seen[it] === next[it] }
        }

    companion object {
        fun empty(): RevealedSearch {
            val index = SearchIndex.empty<Ctx>()
            return RevealedSearch(emptyMap(), index, index)
        }
    }
}

private fun SearchIndex<Ctx>.message(
    context: Ctx,
    row: Item.Bubble,
): SearchIndex<Ctx> {
    fun index(
        field: SearchField,
        text: String,
    ) = plus(SearchEntry(Location(context, row.seq.toLong(), field), row.at, row.from), text)
    return when (val body = row.body) {
        is Body.Text -> index(SearchField.MESSAGE, body.text)
        is Body.Doc -> index(SearchField.FILE_NAME, body.name)
        is Body.Forward -> index(SearchField.MESSAGE, body.what)
        is Body.Media -> index(SearchField.CAPTION, body.caption)
    }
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

private fun List<Item>.item(seq: Long): Item? = getOrNull(binarySearchBy(seq) { it.seq.toLong() })
