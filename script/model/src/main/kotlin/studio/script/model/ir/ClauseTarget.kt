package studio.script.model.ir

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.script.model.FrozenListSerializer

/**
 * A paper made of clauses, by their ids in the order they were written. A `~` before an id is a line written and then
 * struck out: it stays on the paper, so it belongs to what was given.
 * An option holds the terms of every paper it accepts. Its own [picked] is then an example that meets them, because
 * the robot submits it.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@SerialName("clauses")
public data class ClauseTarget(
    @Serializable(with = FrozenListSerializer::class)
    val picked: List<String>,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val terms: ClauseTerms? = null,
) : Target {
    init {
        require(picked.all { it.removePrefix(STRUCK).isNotBlank() } && picked.distinct().size == picked.size)
        require(allows(picked))
    }

    /** Without terms only the same paper matches. */
    public fun allows(paper: List<String>): Boolean = terms?.allows(paper) ?: (paper == picked)

    public companion object {
        /** Before the id of a line that was struck out. */
        public const val STRUCK: String = "~"
    }
}

/** At least one of every group in [needs], none of [bars], and so many lines. Struck lines are not counted in [least] and [most]. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class ClauseTerms(
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenListSerializer::class)
    val needs: List<List<String>> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenListSerializer::class)
    val bars: List<String> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val least: Int? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val most: Int? = null,
) {
    internal fun allows(paper: List<String>): Boolean {
        val standing = paper.count { !it.startsWith(ClauseTarget.STRUCK) }
        if (standing !in (least ?: standing)..(most ?: standing)) return false
        return bars.none(paper::contains) && needs.all { group -> group.any(paper::contains) }
    }
}
