package studio.script.compiler.bind

import org.junit.Test
import studio.script.compiler.CheckedSeason
import studio.script.compiler.checkSeason
import studio.script.compiler.report.OpenThreads
import studio.script.model.pack.PackCodec
import studio.script.model.story.Mark
import studio.script.model.story.Threads
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

internal class ThreadsReaderTest {
    @Test
    fun eachEveningHasThePromisesItMakesAndKeeps() {
        val title = WrittenTitle()
        assertEquals(emptyList(), title.faults())
        val season = title.season()
        assertEquals(
            listOf("list", "why", "copy", "silence"),
            season.promises(ONE).filter { it.words != null }.map { it.id },
        )
        assertEquals(listOf("list", "copy", "why silence"), listOf(TWO, THREE, FOUR).map { season.kept(it) })
        val silence = season.promises(ONE).last()
        assertEquals("QUIET", (silence.opens.single() as Mark.Holds).flags.toString())
        assertEquals(emptyList(), listOf(TWO, THREE, FOUR).flatMap { season.promises(it) }.mapNotNull { it.words })
    }

    /** No pack names a condition that could not hold yet. */
    @Test
    fun aFlagStandsInTheFirstEveningOnWhichItCanHold() {
        val evenings =
            mapOf(
                "QUIET" to ONE,
                "QUIET+SAID_T" to TWO,
                "SHOP+SAID_T" to THREE,
                "SAID_T-SHOP" to TWO,
                "-SHOP" to ONE,
            )
        val found =
            evenings.mapValues { (flags, _) ->
                val season = thread("""'e4 message(floor, 08:50, "Nobody told you")'""" to "\"flag $flags\"").season()
                listOf(ONE, TWO, THREE, FOUR).single { "silence" in season.kept(it) }
            }
        assertEquals(evenings, found)
    }

    /** His own words make it, and so may what comes back to them. */
    @Test
    fun aPromiseMayBeAReply() {
        val words = "words = \"I will tell nobody that you asked.\""
        assertEquals(emptyList(), thread(words to "words = \"Good.\"").faults())
    }

    /** Whoever opens the first pack finds what is promised there, and not that anybody ever keeps it. */
    @Test
    fun noPackHoldsAWordOfALaterEvening() {
        val late = "I will come back on Monday."
        val title =
            WrittenTitle()
                .change(THIRD_STORY, "08:55 Olm: Tomorrow, then." to "08:55 Olm: $late")
                .change(THREADS, LIST to thread("late", """'e3 message(olm, 08:55, "I will come")'""", late) + LIST)
        assertEquals(emptyList(), title.faults())
        val packs = title.season().episodes.map { it.pack }
        for (pack in packs.take(TWO)) {
            assertFalse(late in "${pack.direction}", "episode ${pack.header.episode}")
            val table = assertNotNull(Threads.TABLE.of(pack))
            assertEquals(
                emptyList(),
                table.all.flatMap { it.closes }.filter {
                    (it as Mark.Reached).episode !=
                        pack.header.episode
                },
            )
        }
        assertContains("${packs[TWO].direction}", late)
    }

    @Test
    fun aThreadWithoutWordsIsTheWritersAlone() {
        val title = WrittenTitle().change(THREADS, "words = \"I will tell you why it matters.\"\n" to "")
        assertEquals(emptyList(), title.faults())
        assertFalse(title.season().episodes.any { "\"why\"" in "${it.pack.direction}" })
        assertContains(title.report(), "- **why** · only for you · made e1 line 11")
    }

    /** The same words are said in both seasons, and each keeps to its own. */
    @Test
    fun aPromiseStaysInItsSeason() {
        val words = "I will tell you why it matters."
        val book =
            listOf(
                "s1",
                "s2",
            ).joinToString("") { thread("of-$it", "'$it e1 message(olm, 08:46, \"I will tell\")'", words) }
        val title = twoSeasons("'e4 message(olm, 08:41" to "'s1 e4 message(olm, 08:41").write(THREADS, book)
        assertEquals(emptyList(), title.faults())
        assertEquals(listOf("of-s1"), title.season().promises(ONE).map { it.id })
        val both =
            title.source.manifest.seasons
                .map { checkSeason(title.source, it) }
        val lines = assertNotNull(OpenThreads.page(title.source, both)).lines().filter { it.isNotEmpty() }
        val line = "made e1 line 11 · kept nowhere · open on every road"
        assertEquals(
            listOf("## Second Floor", "- **of-s1** · $line", "## Ground Floor", "- **of-s2** · $line"),
            lines.drop(ONE),
        )
    }

    @Test
    fun withoutTheFileThePacksAreAsBefore() {
        val without = WrittenTitle().remove(THREADS)
        val empty = WrittenTitle().write(THREADS, "")
        for ((bare, same) in without.season().episodes.zip(empty.season().episodes)) {
            assertContentEquals(PackCodec.V1.encode(bare.pack), PackCodec.V1.encode(same.pack))
            assertEquals(null, Threads.TABLE.of(bare.pack))
        }
        assertEquals(null, OpenThreads.page(without.source, listOf(without.season())))
    }

    @Test
    fun everyBadThreadHasItsOneProblemAtItsLine() {
        assertEquals(
            bad.mapValues { it.value.first },
            bad.mapValues {
                it.value.second
                    .faults()
                    .joinToString("\n")
            },
        )
    }

    @Test
    fun theReportWordForWord() {
        assertEquals(REPORT, WrittenTitle().report())
    }

    /** What the writer has to know, and what is no fault of the script. */
    @Test
    fun theReportNamesTheRoad() {
        assertEquals(looks.mapValues { it.value.first }, looks.mapValues { it.value.second.line() })
    }

    private fun Look.line(): String =
        title
            .report()
            .lines()
            .single { "**$id**" in it }
            .substringAfter("** · ")

    private class Look(
        val id: String,
        val title: WrittenTitle,
    )

    private val looks: Map<String, Pair<String, Look>> by lazy {
        val why = "'e1 message(olm, 08:46, \"I will tell you why\")'"
        val words = "words = \"I will tell you why it matters.\"\n"
        mapOf(
            "kept twice on one road" to
                Pair(
                    "made e1 line 19 · kept e2 line 5 or e3 line 8 · open nowhere · " +
                        "kept twice, e2 line 5 and e3 line 8. $NAMED",
                    Look(
                        "list",
                        thread(KEPT_LIST to """$KEPT_LIST, 'e3 message(floor, 08:32, "He still owes")'"""),
                    ),
                ),
            "kept before it was made" to
                Pair(
                    "only for you · made with SHOP · kept e4 line 9 · open nowhere · " +
                        "kept e4 line 9 before it was made. " +
                        "For example: e3 line 22 > Nothing about the key",
                    Look(
                        "why",
                        thread(
                            why to "\"flag SHOP\"",
                            words to "",
                        ),
                    ),
                ),
            "kept by a flag before it was made" to
                Pair(
                    "only for you · made e1 line 25 · kept with QUIET · open on the road -QUIET. " +
                        "For example: e1 line 12 > Say: \"Did you ask the others too?\" · kept before it was made. " +
                        "For example: e1 line 12 > Say: \"I will tell nobody that you asked.\"",
                    Look(
                        "why",
                        thread(
                            "'e4 message(olm, 08:40, \"You wanted to know\")'" to "\"flag QUIET\"",
                            why to "'e1 message(olm, 08:55, \"So who\")'",
                            words to "",
                        ),
                    ),
                ),
            "never kept" to
                Pair(
                    "made with QUIET · kept nowhere · open on every road",
                    Look(
                        "silence",
                        thread("\nkept = ['e4 message(floor, 08:50, \"Nobody told you\")']" to ""),
                    ),
                ),
            "never made" to
                Pair(
                    "made with SAID_T+SAID_W · kept e4 line 26 · never made on any road",
                    Look(
                        "silence",
                        thread("flag QUIET" to "flag SAID_T+SAID_W"),
                    ),
                ),
        )
    }

    private fun WrittenTitle.report(): String = assertNotNull(OpenThreads.page(source, listOf(season())))

    private fun CheckedSeason.promises(episode: Int) =
        Threads.TABLE
            .of(episodes.single { it.pack.header.episode == episode }.pack)
            ?.all
            .orEmpty()

    private fun CheckedSeason.kept(episode: Int) =
        promises(episode)
            .filter {
                it.closes.isNotEmpty()
            }.joinToString(" ") { it.id }

    private val bad: Map<String, Pair<String, WrittenTitle>> by lazy {
        mapOf(
            "words nobody says" to
                Pair("threads.toml:11 $NOBODY", thread("tell you why it matters." to "tell you why this matters.")),
            "words of a later evening" to
                Pair(
                    "threads.toml:23 $NOBODY",
                    thread(
                        "words = \"I will tell nobody that you asked.\"" to
                            "words = \"Nobody told you that I had asked.\"",
                    ),
                ),
            "half a word" to
                Pair("threads.toml:17 $NOBODY", thread("bring the copy, if I can find it.\"" to "bring the cop\"")),
            "a line that is nowhere" to
                Pair(
                    "threads.toml:4 Anchor not found. Nearest candidates line 5\nHere is the list, as I said.",
                    thread("Here is the list" to "Here is your list"),
                ),
            "a flag that is nowhere" to
                Pair(
                    "threads.toml:21 This title has no 'QUITE'. Did you mean 'QUIET'?",
                    thread("flag QUIET" to "flag QUITE"),
                ),
            "no condition" to
                Pair(
                    "threads.toml:21 Expected a condition, as in 'flag KEPT-LEFT'",
                    thread("flag QUIET" to "flag quiet!"),
                ),
            "no episode" to
                Pair(
                    "threads.toml:10 Put the episode in front, as in 'e2 message(olm, 08:40, \"You wanted to know\")'",
                    thread("'e4 message(olm" to "'message(olm"),
                ),
        )
    }

    private fun thread(vararg changes: Pair<String, String>) = WrittenTitle().change(THREADS, *changes)

    private fun thread(
        id: String,
        made: String,
        words: String,
    ) = "[[thread]]\nid = \"$id\"\nmade = $made\nwords = \"$words\"\n"

    private companion object {
        const val ONE = 1
        const val TWO = 2
        const val THREE = 3
        const val FOUR = 4
        const val NAMED = "For example: e1 line 26 > Wick, with the second key"
        const val NOBODY =
            "Nobody says this in episode 1, where the promise is made. Quote the script word for word."
        const val LIST = "[[thread]]\nid = \"list\""
        const val KEPT_LIST = """'e2 message(tarn, 08:31, "Here is the list")'"""
        val REPORT =
            """
            # What the story owes · The Blue Folder

            - **list** · made e1 line 19 · kept e2 line 5 · open nowhere
            - **why** · made e1 line 11 · kept e4 line 9 · open nowhere
            - **copy** · made e1 line 8 · kept e3 line 11 · open on the road WICK. $NAMED
            - **silence** · made with QUIET · kept e4 line 26 · open nowhere

            """.trimIndent()
    }
}
