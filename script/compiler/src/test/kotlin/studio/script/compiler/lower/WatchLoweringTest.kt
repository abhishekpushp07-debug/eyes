package studio.script.compiler.lower

import studio.kernel.SeasonId
import studio.script.compiler.SmallTitle
import studio.script.compiler.bookFaults
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.check.WatchBooks
import studio.script.compiler.check.WatchCodes
import studio.script.compiler.read.TitleSource
import studio.script.model.SeasonDef
import studio.script.model.TitleManifest
import studio.script.model.story.BEFORE_EPISODE
import studio.script.model.story.DeviceNames
import studio.script.model.story.WatchTable
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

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

    private fun good(text: String): Map<Int, EpisodeWatch> {
        val checked = title.with("watch" to text)
        assertEquals(emptyList(), checked.bookFaults())
        return checked.episodes
            .mapNotNull { episode ->
                val names = DeviceNames.TABLE.of(episode.pack) ?: DeviceNames()
                WatchTable.TABLE.of(episode.pack)?.let { episode.pack.header.episode to EpisodeWatch(it, names) }
            }.toMap()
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
            row("a", "from = 'e2 message(tove, \"Now\")'\nuntil = 'e4 message(yard, \"Come\")'\ngiven = '-CUT'")
        assertEquals(mapOf(2 to "4.. -CUT", 3 to "before.. -CUT", 4 to "before..9 -CUT"), shape(text))
        val short = "from = 'e2 message(tove, \"He is\")'\nuntil = 'e4 message(rask, \"Now what\")'"
        assertEquals(mapOf(2 to "3..", 3 to "before..", 4 to "before..3"), shape(row("a", short)))
        assertEquals(mapOf(1 to "before..", 2 to "before..4"), shape(row("a", "until = 'e2 message(tove, \"Now\")'")))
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
            row("a", "from = 'e2 message(tove, \"He is\")'\nuntil = 'e2 message(tove, \"Now\")'\nname = 'Tablet'") +
                row("b", "from = 'e2 message(tove, \"Good\")'")
        assertEquals("3..4, 11..", shape(text).getValue(2))
        val words =
            good(text).mapValues {
                it.value.names.device
                    .map { (id, name) -> "$id $name" }
            }
        assertEquals("a DeviceName(name=Tablet, place=)", words.getValue(2).single())
        assertEquals(emptyList(), words.getValue(3) + words.getValue(4) + words.getValue(5))
    }

    @Test
    fun aBorderInABranchTakesItsConditionIntoTheNextEpisode() {
        val lent = row("a", "from = 'e2 message(tove, \"He opened\")'")
        assertEquals("9.. | before.. LENT | before.. LENT | before.. LENT", shape(lent).values.joinToString(" | "))
        val back = "until = 'e4 message(tove, \"I have\")'"
        assertEquals(
            mapOf(4 to "3..6", 5 to "before.. -CUT"),
            shape(row("a", "from = 'e4 message(rask, \"Now what\")'\n$back")),
        )
        val already = shape(row("a", "from = 'e4 message(rask, \"Now what\")'\ngiven = '-CUT'\n$back"))
        assertEquals(mapOf(4 to "3..6 -CUT", 5 to "before.. -CUT"), already)
        val inside = row("a", "from = 'e4 message(tove, \"I have\")'\nuntil = 'e4 message(yard, \"Come\")'")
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

        fun faults(words: String) = more.with("watch" to row("a", words)).bookFaults().map { it.code to it.ref?.line }
        val refused = listOf(WatchCodes.ROW to 1)
        val two = "'e1 message(tove, \"Two\")'"
        assertEquals(refused, faults("from = $two"))
        assertEquals(refused, faults("until = $two"))
        assertEquals(emptyList(), faults("from = $two\ngiven = '-CUT'"), "the writer said it himself")
    }

    @Test
    fun aBorderInABranchIsRefusedWhenAnotherSeasonFollows() {
        fun faults(words: String): List<String> {
            val one = title.with("watch" to row("a", words))
            assertEquals(emptyList(), one.bookFaults(), "nothing follows")
            val old = title.source
            val manifest = old.manifest
            val seasons = manifest.seasons + SeasonDef(SeasonId("s2"), "Two", emptyList())
            val longer = TitleManifest(manifest.id, manifest.name, manifest.version, manifest.engineApi, "en", seasons)
            val source = TitleSource(old.titleDir, longer, old.cast, emptyMap(), emptyList())
            return WatchBooks.check(SeasonInput(source, one.tree, one.episodes, one.books)).map { it.message }
        }
        assertContains(faults("from = 'e2 message(tove, \"He opened\")'").single(), "This window opens inside a branch")
        assertEquals(emptyList(), faults("from = 'e2 message(tove, \"He opened\")'\ngiven = 'LENT'"))
        assertContains(faults("until = 'e4 message(tove, \"I have\")'").single(), "This window shuts inside a branch")
        assertEquals(emptyList(), faults("given = '-CUT'"))
    }

    @Test
    fun aTitleWithoutTheFileGetsNoTable() {
        val checked = title.with()
        assertEquals(emptyList(), checked.episodes.flatMap { it.pack.tables.keys })
    }
}
