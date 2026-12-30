package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.SourceRef
import studio.script.compiler.SmallTitle
import studio.script.compiler.bookFaults
import studio.script.model.ir.Op
import studio.script.model.story.BEFORE_EPISODE
import studio.script.model.story.WatchTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@Suppress("MagicNumber") // Lines of made-up seasons.
internal class ReadableTest {
    /** Asks by the first words of a line or of a question. */
    internal class Season(
        vararg episodes: String,
        watch: String = "",
        bind: String = "",
        phones: String? = null,
    ) {
        private val title = SmallTitle(*episodes).also { if (bind.isNotEmpty()) it.bind(1, bind) }
        private val books = listOfNotNull("watch" to watch, phones?.let { "phones" to it })
        private val checked = title.with(*books.toTypedArray()).also { assertEquals(emptyList(), it.bookFaults()) }
        private val tables =
            checked.episodes
                .mapNotNull { one -> WatchTable.TABLE.of(one.pack)?.let { one.pack.header.episode to it } }
                .toMap()
        val readable = Readable(title.source.cast, title.season, title.episodes, tables, title.source.phones)

        fun line(words: String): SourceRef {
            val all = readable.talk.speeches
            val found = all.firstOrNull { speech -> speech.words.any { it.startsWith(words) } }
            return assertNotNull(found, "$words in ${all.map { it.words }}").ref
        }

        fun ask(
            line: String,
            person: String,
            by: String,
        ): Reach = readable.reaches(line(line), ContactId(person), line(by))

        fun signed(
            question: String,
            person: String,
            by: String,
        ): Reach = readable.signed(question(question), ContactId(person), line(by))

        private fun question(words: String): SourceRef =
            title.episodes.firstNotNullOf { one ->
                val at =
                    one.pack.ops.indexOfFirst { op ->
                        op is Op.Ask &&
                            one.pack.interactions[op.interaction]
                                .prompt
                                .startsWith(words)
                    }
                one.sources.refs.getOrNull(at)
            }

        fun roads(line: String): List<String> =
            readable.roads(line(line)).filter { it.person.value != "ona" }.map { road ->
                val at = if (road.pc == BEFORE_EPISODE) "before" else "e${road.episode}:${road.pc}"
                listOfNotNull(road.person, at, road.option?.let { "[$it]" }, road.given, road.watch).joinToString(" ")
            }
    }

    private fun unless(raw: String) = Reach.Unless(assertNotNull(FlagExpr.parse(raw).getOrNull()))

    private fun watch(words: String) =
        "[[watch]]\nid = 'desk'\nreader = 'rask'\nthrough = 'tove'\nway = 'linked'\nover = ['tove']\n$words\n"

    @Test
    fun aMemberReadsAndAStrangerDoesNot() {
        val season =
            Season(
                """
                @ GROUP · Yard
                09:00 Tove: The pot is green.
                @ Tove
                09:05 Tove: The pot was red.
                @ Rask
                09:10 Rask: What about the pot?
                @ ARCHIVE · Old
                28 Feb 2030 Tove: The pot came by train.
                """,
            )
        assertEquals(Reach.Yes, season.ask("The pot is", "rask", "What about"))
        assertEquals(Reach.No, season.ask("The pot was", "rask", "What about"))
        assertEquals(Reach.Yes, season.ask("The pot was", "tove", "What about"), "she wrote it")
        assertEquals(Reach.No, season.ask("What about", "rask", "The pot is"), "it comes later")
        assertEquals(Reach.No, season.ask("The pot came", "rask", "What about"))
        assertEquals(Reach.Yes, season.ask("The pot came", "tove", "What about"))
        assertEquals(listOf("tove e1:1", "rask e1:1"), season.roads("The pot is"))
        assertEquals(listOf("tove before"), season.roads("The pot came"))
    }

    @Test
    fun whoComesLaterCannotScrollUpAndWhoIsGoneReadsNoMore() {
        val season =
            Season(
                """
                @ GROUP · Yard
                09:00 Tove: Before anybody came.
                * Tove added Runa
                09:01 Tove: While all are here.
                ? And Rask?
                - [ok] Out with him => He is gone. {OUT}
                - [ok] Let him be => He stays.
                % IF OUT | One less
                * Tove removed Rask
                % END
                09:02 Tove: After the door.
                @ Rask
                09:10 Rask: So.
                """,
            )
        assertEquals(Reach.No, season.ask("Before", "runa", "So."))
        assertEquals(Reach.Yes, season.ask("While", "runa", "So."))
        assertEquals(Reach.Yes, season.ask("Before", "rask", "So."))
        assertEquals(unless("OUT"), season.ask("After", "rask", "So."))
        assertEquals(listOf("tove e1:7", "rask e1:7 -OUT", "runa e1:7"), season.roads("After"))
    }

    @Test
    fun wordsAtTheDoorAreForThoseWhoStandThere() {
        val season =
            Season(
                """
                * You are at the door · Rask leans on the wall
                * Tove: "The key is under the pot."
                @ Runa
                09:10 Runa: Where is it?
                * Somebody shouts: "It rains on the gate."
                """,
                "@ Rask\n10:00 Rask: Late.",
            )
        assertEquals(Reach.Yes, season.ask("The key", "rask", "Late."))
        assertEquals(Reach.No, season.ask("The key", "runa", "Late."))
        assertEquals(
            Reach.Yes,
            season.ask("It rains", "runa", "Late."),
            "nobody is named, so anybody can have been there",
        )
    }

    @Test
    fun whoeverHoldsAPhoneReadsWhatComesOnIt() {
        val season =
            Season(
                """
                # PHONE: Rask, from 09:00
                @ Tove
                09:01 Tove: The key is with me.
                # PHONE: Runa, from 09:05
                @ Tove
                09:06 Tove: Who had your phone?
                @ Rask
                09:10 Rask: What did she say?
                """,
                phones = "[[phone]]\nid = 'runa'\nowner = 'runa'\nguests = ['rask']",
            )
        assertEquals(Reach.Yes, season.ask("The key", "rask", "What did"), "it was in his hand")
        assertEquals(Reach.No, season.ask("Who had", "rask", "What did"), "he has given it back")
        assertEquals(Reach.Yes, season.ask("Who had", "runa", "What did"))
    }

    @Test
    fun aWindowCountsOnlyWhileItIsOpen() {
        val script =
            """
            @ Tove
            09:00 Tove: First word.
            ? Cut it?
            - [ok] Cut => Good. {CUT}
            - [ok] Leave => Fine.
            09:05 Tove: Second word.
            @ Rask
            09:10 Rask: Third word.
            """
        val open = Season(script, watch = watch(""))
        assertEquals(Reach.Yes, open.ask("Second", "rask", "Third"))
        assertEquals(Reach.No, open.ask("Second", "runa", "Third"))
        val cut = Season(script, watch = watch("given = '-CUT'"))
        assertEquals(Reach.Yes, cut.ask("First", "rask", "Third"), "a later cut does not take it back")
        assertEquals(unless("CUT"), cut.ask("Second", "rask", "Third"))
        assertEquals(listOf("tove e1:3", "rask e1:3 -CUT desk"), cut.roads("Second"))
        val late = Season(script, watch = watch("from = 'e1 message(tove, \"Second\")'"))
        assertEquals(listOf(Reach.No, Reach.Yes), listOf("First", "Second").map { late.ask(it, "rask", "Third") })
        val done = Season(script, watch = watch("until = 'e1 message(tove, \"Second\")'"))
        assertEquals(listOf(Reach.Yes, Reach.No), listOf("First", "Second").map { done.ask(it, "rask", "Third") })
    }

    @Test
    fun whoeverScrollsUpReadsWhatWasThere() {
        val script =
            arrayOf(
                "@ Tove\n09:00 Tove: First word.",
                """
                @ Tove
                ? Lend it?
                - [ok] Yes => Good. {LENT}
                - [ok] No => Fine.
                10:00 Tove: Second word.
                @ Rask
                10:10 Rask: Third word.
                """,
            )
        val blind = Season(*script, watch = watch("given = 'LENT'"))
        assertEquals(Reach.No, blind.ask("First", "rask", "Third"))
        val season = Season(*script, watch = watch("given = 'LENT'\npast = true"))
        assertEquals(unless("-LENT"), season.ask("First", "rask", "Third"))
        assertEquals(Reach.No, season.ask("First", "rask", "First"))
        assertEquals(listOf("tove e1:1", "rask e2:1 [0] LENT desk"), season.roads("First"))
    }

    @Test
    fun aWindowInTheOtherBranchHelpsNobody() {
        val script =
            """
            @ Tove
            ? Lend it?
            - [ok] Yes => Good. {LENT}
            - [ok] No => Fine. {KEPT}
            % IF LENT | It stands on his desk
            09:01 Tove: Now he has it.
            % END
            09:05 Tove: Second word.
            % IF KEPT | He asks
            @ Rask
            09:10 Rask: Give it to me.
            % END
            % IF LENT | He knows
            @ Rask
            09:10 Rask: Second word, she says.
            % END
            """
        val season = Season(script, watch = watch("from = 'e1 message(tove, \"Now\")'"))
        assertEquals(Reach.No, season.ask("Second word.", "rask", "Give it"))
        assertEquals(Reach.Yes, season.ask("Second word.", "rask", "Second word, she"))
        assertEquals(listOf("tove e1:4", "rask e1:4 LENT desk"), season.roads("Second word."))
    }

    @Test
    fun anAnswerIsHeardOnlyByThoseWhoGotIt() {
        val season =
            Season(
                """
                @ GROUP · Yard
                09:00 Tove: Who has it?
                ? Say it?
                - [ok] Say it: "I have the key." => Rask: "Good to know." {TOLD}
                - [ok] Say nothing => Nobody asks.
                @ Runa
                09:10 Runa: Hm.
                """,
            )
        assertEquals(unless("-TOLD"), season.ask("I have", "rask", "Hm."))
        assertEquals(Reach.No, season.ask("I have", "runa", "Hm."))
        assertEquals(Reach.No, season.ask("I have", "runa", "Good to"))
        assertEquals(listOf("tove e1:2 [0] TOLD", "rask e1:2 [0] TOLD"), season.roads("I have"))
    }

    @Test
    fun anAnswerCanComeLateOrNeverAndAWrongOneIsHeardToo() {
        val script =
            """
            @ Rask
            09:00 Rask: Who has it?
            ? Tell him?
            - [ok] Say it: "Under the pot." => He nods. {TOLD}
            - [x] Say it: "On the roof." => He laughs.
            09:05 Rask: One more word.
            @ Runa
            09:10 Runa: Did he ask?
            """

        fun season(resolve: String) = Season(script, bind = "[[choice]]\nat = 'Tell him?'\nresolve = \"$resolve\"")
        val must = season("retry")
        assertEquals(Reach.Yes, must.ask("Under", "rask", "One more"), "the question waits for the right answer")
        assertEquals(Reach.Unless(null), must.ask("On the roof", "rask", "One more"), "no flag tells of the detour")
        val may = season("optional")
        assertEquals(unless("-TOLD"), may.ask("Under", "rask", "One more"))
        assertEquals(unless("-TOLD"), may.ask("Under", "rask", "Did he"))
        assertEquals(Reach.No, may.ask("Under", "runa", "Did he"))
    }
}
