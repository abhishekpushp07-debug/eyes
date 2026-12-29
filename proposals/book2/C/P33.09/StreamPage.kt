package studio.apps.stream.page

import studio.script.model.ir.StreamEffect

/** The host resolves the still or the two colours from the current title. */
internal sealed interface Stage {
    data class Still(val assetKey: String) : Stage
    data class Field(val startArgb: Int, val endArgb: Int) : Stage
}

internal sealed interface StreamPage {
    val account: String

    data class Idle(override val account: String, val line: String) : StreamPage
    data class Live(
        override val account: String,
        val title: String,
        val liveMark: String,
        val viewers: Long?,
        val stage: Stage,
        val effect: StreamEffect?,
        val narration: List<String>,
        val edgeReaction: String?,
        val driftUp: Boolean
    ) : StreamPage
}
