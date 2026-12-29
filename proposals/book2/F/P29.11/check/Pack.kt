package studio.script.model.ir

import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.SeasonId
import studio.kernel.TitleId

internal enum class Presentation { ACTION, CHOICE }
internal data class Option(val result: Int)
internal data class InteractionDef(val options: List<Option>, val present: Presentation = Presentation.CHOICE)
public data class EpisodePack(
    val deadline: Int? = 40,
    val option: Int? = null,
    val fault: Boolean = false,
    val header: PackHeader = PackHeader(TitleId("test"), SeasonId("s"), 1, "content", "structure"),
    val ops: List<Op> = listOf(Op.Ask(0)),
    val direction: Map<String, Map<String, Any>> = mapOf(
        "choice.0" to buildMap {
            if (deadline != null) put("deadline", JsonPrimitive(deadline))
            if (option != null) put("onTimeout", JsonPrimitive(option))
        },
    ),
) {
    internal val interactions = listOf(InteractionDef(listOf(Option(0), Option(1))))
}
