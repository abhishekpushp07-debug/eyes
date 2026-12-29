package studio.script.compiler.check

import studio.kernel.Fold
import studio.kernel.SourceRef
import studio.script.compiler.CheckedSeason
import studio.script.compiler.ast.Item
import studio.script.model.story.LedgerBook

/** What stays on the writer's desk: what a fact is. What the script of any season says is no secret. */
internal object LedgerSecrets {
    fun of(seasons: List<CheckedSeason>): Map<String, SourceRef> {
        val items = seasons.flatMap { it.tree.episodes }.flatMap { it.ast?.items.orEmpty() }
        val said = items.map { Fold.normalize(it.said()) }
        val facts =
            seasons.mapNotNull { it.books.of(LedgerBook.TABLE) }.flatMap { book ->
                book.value.fact.mapIndexed { index, fact -> fact.words to book.at("fact[$index].is") }
            }
        return facts.toMap().filterKeys { words -> said.none { Fold.normalize(words) in it } }
    }
}

/** Every word of an item that can come to the screen. */
internal fun Item.said(): String =
    when (this) {
        is Item.Message -> text
        is Item.Event -> text
        is Item.Notif -> text
        is Item.LedgerLine -> text
        is Item.Pin -> "$title $description"
        is Item.Choice -> (options.flatMap { listOf(it.label, it.outcome) } + prompt).joinToString("\n")
        is Item.Note, is Item.ThreadSwitch, is Item.BranchOpen, is Item.BranchClose -> ""
    }
