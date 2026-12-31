package studio.script.model.ir

/**
 * How [Nothing] is given. Where a clock runs, it runs out. Where none runs, a button says it for him: somebody who only waits
 * does not know that he has answered.
 */
public object Silence {
    /**
     * Asked by somebody in a room or on a page of their own, where no line lies over the phone that could carry the button. A
     * case wants a sentence and a scene outside an order, so there silence is no answer at all.
     */
    private val ownPlace = setOf("case", "chain", "envelope", "exhibit", "field", "objection", "plea", "statement")

    public fun hasButton(
        present: Presentation,
        tool: String?,
    ): Boolean = present == Presentation.ACTION || (present == Presentation.TOOL && tool !in ownPlace)
}
