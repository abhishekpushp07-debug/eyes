package studio.surfaces.hearing

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList

/** What lies in one place of a chain: the heading of the paper, and the words in it that he means. */
@Immutable
internal data class ChainLink(
    val title: String,
    val words: String,
    /** The paper it comes from, and its line. Without one it is the whole paper. */
    val paper: String = "",
    val line: Int? = null,
)

/** The places under one claim. It knows what lies in them and which two are one voice, and never whether anything in it is right. */
@Stable
internal class Chain(
    private val count: Int,
) {
    var links: PersistentList<ChainLink?> by mutableStateOf(empty())
        private set

    /** From one proof to another of the same voice: every join between them is open. */
    var parted: IntRange? by mutableStateOf(null)
        private set

    /** The first empty place, or -1. */
    val next: Int get() = links.indexOf(null)

    /** Where the whole of this paper lies, or -1. */
    fun whole(paper: String): Int = links.indexOfFirst { it != null && it.paper == paper && it.line == null }

    /** A line of this paper lies here, and the rest is still in his hand. */
    fun torn(paper: String): Boolean = links.any { it?.paper == paper && it.line != null }

    fun lay(link: ChainLink) = put(next, link)

    fun lay(
        place: Int,
        link: ChainLink,
    ) = put(place, link)

    fun part(
        first: Int,
        second: Int,
    ) {
        parted = first..second
    }

    fun takeOut(place: Int) {
        put(place, null)
        parted = null
    }

    fun clear() {
        links = empty()
        parted = null
    }

    private fun put(
        place: Int,
        link: ChainLink?,
    ) {
        links = links.mapIndexed { at, old -> if (at == place) link else old }.toPersistentList()
    }

    private fun empty() = List<ChainLink?>(count) { null }.toPersistentList()
}
