package studio.script.compiler.bind

import studio.kernel.Outcome

/** One change to a file: at [at] stood [old] and now stands [new]. It refuses a text in which that place reads otherwise. */
public data class Stroke(
    val at: Int,
    val old: String,
    val new: String,
) {
    /** The text with the change. */
    public fun on(text: String): Outcome<String> = TODO("P51.19 $text")

    /** The text as it was before, byte for byte. What was typed below that place since then stays. */
    public fun undo(text: String): Outcome<String> = TODO("P51.19 $text")
}
