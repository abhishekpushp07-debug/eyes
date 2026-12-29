package studio.script.model.ir

internal enum class Presentation { ACTION, CHOICE }
internal data class Option(val result: Int)
internal data class InteractionDef(val options: List<Option>, val present: Presentation = Presentation.CHOICE)
public data class EpisodePack(val deadline: Int? = 40, val option: Int? = null, val fault: Boolean = false) {
    internal val interactions = listOf(InteractionDef(listOf(Option(0), Option(1))))
}
