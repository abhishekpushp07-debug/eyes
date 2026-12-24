@file:UseSerializers(InstantSerializer::class)

package studio.script.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.FlagExpr
import studio.kernel.StoryInstant
import studio.script.model.ir.InstantSerializer

/** A label with a story deadline or a single lexicon line with a value. */
@Serializable
public data class LockWidgetDef(
    val key: String,
    val value: String = "",
    val condition: String = "always",
    val deadline: StoryInstant? = null,
) {
    init {
        require(key.isNotBlank() && key.none { it.isWhitespace() })
        require(if (deadline == null) value.isNotBlank() else value.isEmpty())
        require(value.none { it == '\n' || it == '\r' })
        require(condition == "always" || FlagExpr.parse(condition).getOrNull() != null)
    }
}
