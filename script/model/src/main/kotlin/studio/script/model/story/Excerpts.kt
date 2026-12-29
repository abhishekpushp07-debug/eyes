@file:UseSerializers(AssetIdSerializer::class)

package studio.script.model.story

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.encoding.Encoder
import studio.kernel.AssetId
import studio.kernel.Hash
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

    private val known by lazy { counts.mapKeys { sealed(it.key) } }

    /** However the writer and the player spell it: both are read as the search reads a paper. */
    public fun count(words: String): Int? = known[sealed(words)]

    /** Nobody can read a word out of it, or that one will be asked for. Who guesses the word can still try it. */
    internal fun sealed(): Excerpt = copy(counts = known)

    private fun sealed(words: String): String =
        if (seal.matches(words)) {
            words
        } else {
            val text = (listOf(file.value) + Spelling.tokens(words)).joinToString(" ")
            "#" + Hash.sha256(text.encodeToByteArray()).hex.take(SEAL)
        }

    public companion object {
        private const val SHORTEST = 1
        private const val NOTHING = 0
        private const val SEAL = 16
        private val seal = Regex("#[0-9a-f]{$SEAL}")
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
        public val TABLE: StoryTable<Excerpts> = StoryTable("finds", Sealing)
    }
}

/** A pack is written through this, so no word of the writer leaves in one. */
private object Sealing : KSerializer<Excerpts> by Excerpts.serializer() {
    override fun serialize(
        encoder: Encoder,
        value: Excerpts,
    ) = Excerpts.serializer().serialize(encoder, Excerpts(value.paper.map(Excerpt::sealed)))
}
