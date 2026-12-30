package studio.script.compiler.bind

internal const val FIRST = "seasons/s1/e1.bind.toml"
internal const val THIRD = "seasons/s1/e3.bind.toml"
internal const val FIRST_STORY = "seasons/s1/e1.story"
internal const val THIRD_STORY = "seasons/s1/e3.story"
internal const val SEALS = "book/case.toml"
internal const val THREADS = "book/threads.toml"
internal const val QUIET_FOR_EXAMPLE =
    "For example: e1 line 12 > Say: \"I will tell nobody that you asked.\", then e1 line 26 > Wick, with the second key"
internal const val SECOND_GROUND = "pin(P02) | pin(P03)"

internal fun offered(pin: String) = "[[pin]]\nid = \"$pin\"\ngrant = \"manual\"\nsource = \"scene\"\n"

internal fun firstCase(vararg changes: Pair<String, String>) = WrittenTitle().change(FIRST, *changes)

internal fun thirdCase(vararg changes: Pair<String, String>) = WrittenTitle().change(THIRD, *changes)

/** What the porter said reaches him only when he named somebody and did not keep silent. */
internal fun heardOnOneRoad(grounds: Pair<String, String>) =
    WrittenTitle()
        .change(THIRD_STORY, "+ P09 |" to "% IF WICK-QUIET | Named\n+ P09 |", "@ Files" to "% END\n@ Files")
        .change(THIRD, grounds)

/** Five messages of the first evening, after another paper. */
internal val fiveMessages =
    listOf(
        "floor,08:41" to "The blue",
        "floor,08:42" to "Not me",
        "floor,08:43" to "Nor me",
        "olm,08:45" to "You were",
        "olm,08:46" to "I will",
    ).joinToString("") { (row, words) -> " | message($row,\\\"$words\\\")" }
