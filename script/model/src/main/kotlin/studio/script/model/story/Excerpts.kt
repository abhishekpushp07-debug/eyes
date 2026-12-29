@file:UseSerializers(AssetIdSerializer::class)

package studio.script.model.story

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AssetId
import studio.kernel.Fold
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.AssetIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.FrozenMapSerializer

/**
 * A paper the phone holds only in part. [pages] is the length of the whole; [counts] says for some words how often they stand in the whole.
 * Zero is a count. A word that is not in [counts] is unknown beyond the shown pages, never absent.
 */
@Serializable
public data class Excerpt(
    val file: AssetId,
    val pages: Int,
    @Serializable(with = FrozenMapSerializer::class)
    val counts: Map<String, Int> = emptyMap(),
) {
    public fun count(words: String): Int? = counts[Fold.normalize(words)]
}

/** The table `finds` of a title or an episode. */
@Serializable
public data class Excerpts(
    @Serializable(with = FrozenListSerializer::class)
    val papers: List<Excerpt> = emptyList(),
) {
    public fun of(file: AssetId): Excerpt? = papers.firstOrNull { it.file == file }

    /** What cannot stand on its own. The compiler also holds every count against the shown pages. */
    public fun problems(): List<Problem> {
        val twice = papers.groupBy(Excerpt::file).filterValues { it.size > ONCE }.keys
        return twice.map { refuse("${it.value} is listed twice") } +
            papers.filter { it.pages < ONCE }.map { refuse("${it.file.value} needs its number of pages") } +
            papers
                .flatMap { paper ->
                    paper.counts.mapNotNull { (words, count) -> paper.problem(words, count) }
                }.map(::refuse)
    }

    private fun Excerpt.problem(
        words: String,
        count: Int,
    ): String? =
        when {
            words.isEmpty() -> "${file.value} states a number for no word"
            words != Fold.normalize(words) -> "\"$words\" in ${file.value} is not written as the phone reads it"
            count < NONE -> "\"$words\" in ${file.value} cannot stand there $count times"
            else -> null
        }

    public companion object {
        public val TABLE: StoryTable<Excerpts> = StoryTable("finds", serializer())
        private const val ONCE = 1
        private const val NONE = 0

        private fun refuse(text: String) = Problem(ProblemCode.BIND_FIND_COUNT, Severity.ERROR, text)
    }
}
