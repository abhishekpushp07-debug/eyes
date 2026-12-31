package studio.script.compiler

/** Questions with yes and no that stay apart until [all] asks for every yes: twice as many roads with each of them. */
@Suppress("MagicNumber")
internal object ManyRoads {
    private const val MANY = 17

    fun asks(
        by: String,
        at: String = "09:00",
        chat: String = "",
    ): String =
        chat +
            (1..MANY).joinToString("\n") {
                "$at $by: Number $it?\n? Number $it?\n- [ok] Yes, $it => One. {A$it}\n- [ok] No, $it => None."
            }

    fun all(): String = (1..MANY).joinToString("+") { "A$it" }

    fun onAll(lines: String): String = "% IF ${all()} | He said yes every time\n$lines\n% END"
}
