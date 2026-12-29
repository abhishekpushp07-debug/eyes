@file:UseSerializers(AssetIdSerializer::class)

package studio.script.model.story

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AssetId
import studio.script.model.AssetIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.FrozenMapSerializer

/**
 * A paper the phone holds only in part. [pages] is the length of the whole; [counts] says for some words how often they stand in the whole.
 * Zero is a count. A word that is not in [counts] is unknown beyond the shown pages, never absent.
 */
@Serializable
public data class Excerpt(
    @Shows(Shows.PAPER)
    val file: AssetId,
    val pages: Int,
    @Serializable(with = FrozenMapSerializer::class)
    val counts: Map<String, Int> = emptyMap(),
) {
    init {
        require(pages >= SHORTEST) { "pages: how long the whole paper is, 1 or more" }
        require(counts.keys.none { Spelling.tokens(it).isEmpty() }) { "counts: a number needs a word" }
        require(counts.values.all { it >= NOTHING }) { "counts: a word cannot stand there less than 0 times" }
    }

    private val known by lazy { counts.mapKeys { Spelling.tokens(it.key) } }

    /** However the writer and the player spell it: both are read as the search reads a paper. */
    public fun count(words: String): Int? = known[Spelling.tokens(words)]

    public companion object {
        private const val SHORTEST = 1
        private const val NOTHING = 0
    }
}

/** The table `finds` of a title, one `[[paper]]` in `book/finds.toml` for each. What is true of a paper is true in every episode. */
@Serializable
public data class Excerpts(
    @Serializable(with = FrozenListSerializer::class)
    val paper: List<Excerpt> = emptyList(),
) {
    public fun of(file: AssetId): Excerpt? = paper.firstOrNull { it.file == file }

    public companion object {
        public val TABLE: StoryTable<Excerpts> = StoryTable("finds", serializer())
    }
}
