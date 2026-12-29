package studio.script.model.words

/** One line of the interface in the three forms that every new word needs. */
internal class Line(
    val hinglish: String,
    val hindi: String,
    val english: String,
)

/** The lines stay in a list. A map would silently drop a key written twice. */
internal class PhaseWords(
    val prefix: String,
    vararg val lines: Pair<String, Line>,
)
