package studio.apps.files.find

import androidx.compose.runtime.Immutable
import studio.engine.find.Finds
import studio.kernel.Lexicon
import studio.script.model.words.P63Words

/** What the reader looked for in one paper, and at which of the places he stands. */
@Immutable
internal data class FindView(
    val words: String,
    val found: Finds.Found,
    val at: Int,
) {
    val place: Finds.Place? get() = found.places.getOrNull(at)

    /** After the last place comes the first again. */
    fun step(by: Int): FindView = if (found.places.isEmpty()) this else copy(at = (at + by).mod(found.places.size))
}

/** Where he stands, or that it stands nowhere. Never "nowhere" for a paper of which the phone holds only a part and knows no more. */
internal fun Lexicon.standing(view: FindView): String {
    val found = view.found
    val pages = found.pages
    return when {
        view.place != null -> {
            text(P63Words.FIND_AT, "at" to view.at.inc().toString(), "count" to found.places.size.toString())
        }

        !found.nowhere -> {
            text(P63Words.FIND_NOT_HERE)
        }

        pages == null -> {
            text(P63Words.FIND_NOWHERE, "words" to view.words)
        }

        else -> {
            text(P63Words.FIND_NOWHERE_ALL, "words" to view.words, "pages" to pages.toString())
        }
    }
}

/** What is known of the pages that are not here. Null for a whole paper, and when [standing] has said it already. */
internal fun Lexicon.beyond(view: FindView): String? {
    val pages = view.found.pages?.toString() ?: return null
    val count = view.found.count ?: return text(P63Words.FIND_PART, "pages" to pages)
    if (view.found.nowhere) return null
    return text(P63Words.FIND_ALL, "pages" to pages, "count" to count.toString())
}
