package studio.script.compiler.lower

import studio.kernel.Outcome
import studio.script.compiler.SmallTitle
import studio.script.compiler.check.WatchCodes
import studio.script.compiler.checkSeason
import studio.script.compiler.storySource
import studio.script.model.story.BEFORE_EPISODE
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@Suppress("MagicNumber") // Lines of a made-up season.
internal class WatchLoweringTest {
    private val title =
        SmallTitle(
            "@ Tove\n09:00 Tove: Morning.",
            """
            @ Tove
            10:00 Tove: He is asleep.
            10:01 Tove: Now he is not.
            ? What now?
            - [ok] Give him the laptop => He nods. {LENT}
            - [ok] Keep it => He looks. {KEPT}
            % IF LENT | It is on his desk
            10:05 Tove: He opened it.
            % END
            10:06 Tove: Good night.
            """,
            """
            @ Rask
            11:00 Rask: Hello.
            ? And now?
            - [ok] Ask him => He laughs. {CUT}
            - [ok] Wait => Nothing. {KEPT}
            """,
            """
            @ Rask
            11:59 Rask: Now what.
            % IF CUT | He gives it back
            @ Tove
            12:00 Tove: I have it again.
            % END
            @ GROUP · Yard
            12:01 Tove: Come over.
            """,
            "@ Tove\n13:00 Tove: Bread?",
        )

    private fun row(
        id: String,
        words: String,
    ) = "[[watch]]\nid = '$id'\nreader = 'runa'\nthrough = 'tove'\nway = 'linked'\nover = ['yard', 'tove']\n$words\n"

    private fun lower(
        text: String,
        of: SmallTitle = title,
    ): Outcome<Map<Int, EpisodeWatch>> =
        WatchLowering(of.season, of.episodes).lower(assertNotNull(of.read(text).getOrNull()))

    private fun good(text: String): Map<Int, EpisodeWatch> {
        val result = lower(text)
        return assertNotNull(result.getOrNull(), result.problemsOrEmpty().toString())
    }

    /** Episode to `from..until given`, with the borders as lines of the script. */
    private fun shape(text: String): Map<Int, String> =
        good(text).mapValues { (number, watch) ->
            val refs = title.episodes[number - 1].sources.refs
            watch.table.rules.joinToString { rule ->
                val from = if (rule.from == BEFORE_EPISODE) "before" else refs[rule.from].line.toString()
                "$from..${rule.until?.let { refs[it].line } ?: ""} ${rule.given ?: ""}".trim()
            }
        }

    @Test
    fun aWindowOverThreeEpisodesStandsInEachOfThem() {
        val text =
            row("a", "from = 'e2 · message(tove, \"Now\")'\nuntil = 'e4 · message(yard, \"Come\")'\ngiven = '-CUT'")
        assertEquals(mapOf(2 to "4.. -CUT", 3 to "before.. -CUT", 4 to "before..9 -CUT"), shape(text))
        assertEquals(mapOf(2 to "3..", 3 to "before.."), shape(row("a", "from = 'e2'\nuntil = 'e4'")))
        val named =
            good(text).mapValues {
                it.value.table.rules
                    .single()
                    .threads
                    .map { id -> id.value }
            }
        assertEquals(mapOf(2 to listOf("tove"), 3 to listOf("tove"), 4 to listOf("tove", "yard")), named)
    }

    @Test
    fun twoWindowsInOneConversationStayTwo() {
        val text =
            row("a", "from = 'e2'\nuntil = 'e2 · message(tove, \"Now\")'\nname = 'Tablet'") +
                row("b", "from = 'e2 · message(tove, \"Good\")'")
        assertEquals("3..4, 11..", shape(text).getValue(2))
        val words = good(text).mapValues { it.value.direction.map { (key, data) -> "$key $data" } }
        assertEquals("""watch.a {"name":"Tablet"}""", words.getValue(2).single())
        assertEquals(emptyList(), words.getValue(3) + words.getValue(4) + words.getValue(5))
    }

    @Test
    fun aBorderInABranchTakesItsConditionIntoTheNextEpisode() {
        val lent = row("a", "from = 'e2 · message(tove, \"He opened\")'")
        assertEquals("9.. | before.. LENT | before.. LENT | before.. LENT", shape(lent).values.joinToString(" | "))
        val back = "until = 'e4 · message(tove, \"I have\")'"
        assertEquals(mapOf(4 to "3..6", 5 to "before.. -CUT"), shape(row("a", "from = 'e4'\n$back")))
        val already = shape(row("a", "from = 'e4'\ngiven = '-CUT'\n$back"))
        assertEquals(mapOf(4 to "3..6 -CUT", 5 to "before.. -CUT"), already)
        val inside = row("a", "from = 'e4 · message(tove, \"I have\")'\nuntil = 'e4 · message(yard, \"Come\")'")
        assertEquals(mapOf(4 to "6..9"), shape(inside))
    }

    @Test
    fun aBranchWhoseFlagCanStillComeIsRefused() {
        val more =
            SmallTitle(
                """
                @ Tove
                09:00 Tove: One.
                ? A?
                - [ok] Yes => Good. {CUT}
                - [ok] No => Fine.
                % IF -CUT | Not yet
                09:01 Tove: Two.
                % END
                ? B?
                - [ok] Yes => Good. {CUT}
                - [ok] No => Fine.
                """,
                "@ Tove\n10:00 Tove: Three.",
            )

        fun faults(words: String) = lower(row("a", words), more).problemsOrEmpty().map { it.code to it.ref?.line }
        val refused = listOf(WatchCodes.ROW to 1)
        val two = "'e1 · message(tove, \"Two\")'"
        assertEquals(refused, faults("from = $two"))
        assertEquals(refused, faults("from = 'e1'\nuntil = $two"))
        assertEquals(emptyList(), faults("from = $two\ngiven = '-CUT'"), "the writer said it himself")
        assertEquals(emptyList(), faults("from = $two\nuntil = 'e2'"), "it ends before the next episode begins")
    }

    @Test
    fun aTitleWithoutTheFileGetsNoTable() {
        val mini = storySource("_fixtures/mini")
        val checked = checkSeason(mini, mini.manifest.seasons.single())
        assertEquals(emptyMap(), WatchLowering(checked.tree, checked.episodes).lower(emptyList()).getOrNull())
    }
}
