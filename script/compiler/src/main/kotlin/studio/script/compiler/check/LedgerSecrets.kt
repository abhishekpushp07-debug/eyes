package studio.script.compiler.check

import studio.kernel.Fold
import studio.kernel.SourceRef
import studio.script.compiler.CheckedSeason
import studio.script.compiler.ast.Item
import studio.script.model.story.LedgerBook

/** What stays on the writer's desk: what a fact is. What the script itself says is no secret. */
internal object LedgerSecrets {
    fun of(season: CheckedSeason): Map<String, SourceRef> {
        val book = season.books.of(LedgerBook.TABLE) ?: return emptyMap()
        val said =
            season.tree.episodes
                .flatMap { it.ast?.items.orEmpty() }
                .map { Fold.normalize(it.said()) }
        val facts = book.value.fact.mapIndexed { index, fact -> fact.words to book.at("fact[$index].is") }
        return facts.toMap().filterKeys { words -> said.none { Fold.normalize(words) in it } }
    }

    private fun Item.said(): String =
        when (this) {
            is Item.Message -> text
            is Item.Event -> text
            is Item.Notif -> text
            is Item.LedgerLine -> text
            is Item.Pin -> "$title $description"
            is Item.Choice -> (options.map { it.label } + prompt).joinToString("\n")
            is Item.Note, is Item.ThreadSwitch, is Item.BranchOpen, is Item.BranchClose -> ""
        }
}
