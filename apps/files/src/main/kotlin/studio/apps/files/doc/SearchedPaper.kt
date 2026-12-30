package studio.apps.files.doc

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.ImmutableList
import studio.apps.files.find.Searched
import studio.apps.files.find.findable
import studio.engine.find.Finds
import studio.kernel.AssetId
import studio.script.model.pack.TitlePack
import studio.script.model.story.Excerpt
import studio.script.model.story.Excerpts
import kotlin.coroutines.CoroutineContext

/** One paper of the phone, and what the title knows of the whole when only a part of it lies there. */
internal class SearchedPaper(
    title: TitlePack,
    val file: AssetId,
    val pages: ImmutableList<TypedPage>,
) {
    val excerpt: Excerpt? = Excerpts.TABLE.of(title)?.of(file)

    /** A single sheet is read at a glance. A strip above it would only take its room. */
    val searchable: Boolean get() = pages.size > ONE || excerpt != null

    private companion object {
        const val ONE = 1
    }
}

/** The reader, with a search in it where the paper is worth one. [opening] is where the player came in. */
@Composable
internal fun searchedPaper(
    paper: SearchedPaper,
    background: CoroutineContext,
    actions: DocumentActions,
    opening: DocumentLocation?,
) {
    if (!paper.searchable) return documentScreen(paper.file, paper.pages, actions, opening)
    var start by remember(paper.file) { mutableStateOf(opening) }
    val searched =
        remember(paper.pages, paper.excerpt, background) {
            val lines = paper.pages.flatMap { page -> page.lines.map { it.text } }
            Searched(Finds.paper(lines, excerpt = paper.excerpt), background)
        }
    findable(searched) { found ->
        // Whoever empties the field stays where the search has led, not where the paper was opened.
        if (found != null) SideEffect { start = null }
        documentScreen(paper.file, paper.pages, actions, found ?: start)
    }
}
