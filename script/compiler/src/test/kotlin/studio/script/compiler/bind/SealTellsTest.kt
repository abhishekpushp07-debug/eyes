package studio.script.compiler.bind

import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.check.sealProblems
import studio.script.compiler.lower.StoryData
import studio.script.compiler.lower.Written
import studio.script.compiler.read.TomlSource
import studio.script.model.PhoneProfile
import studio.script.model.StatusIndicator
import studio.script.model.story.Device
import studio.script.model.story.Hold
import studio.script.model.story.LedgerBook
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryTable
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What a stranger to the seals tried in order to learn too early what an answer was, and what he must not be refused. */
internal class SealTellsTest {
    /** Somebody leaves the group after one of his answers: nobody has said a word, and he knows. */
    @Test
    fun whatHappensAfterAnAnswerTellsHimAsMuchAsWords() {
        val alike = "The drawer closes on it."
        val happens = listOf("* Wick left", "The drawer sticks.", "$alike * Wick left")
        val found = happens.map { drawer("Tarn => $alike" to "Tarn => $it").leaks() }
        assertEquals(happens.map { listOf("case.toml:3 \"Tarn\" and \"Wick\" $DIFFER") }, found)
    }

    /** His own second sentence is still his own. */
    @Test
    fun whatHeSaysAfterwardsIsHisOwn() {
        val more = drawer("Tarn => The drawer" to "Tarn => ME: \"I saw his light.\" The drawer")
        assertEquals(emptyList(), more.leaks())
    }

    /** The outcome is chosen when the hearing closes. What he puts away an hour later cannot be in it. */
    @Test
    fun aHearingThatWasOverBeforeHeWasAskedIsFair() {
        val from = "message(tarn, 08:31, \"Here is the list\")"
        assertEquals(emptyList(), WrittenTitle().room("e2", from, ASKS, degrees = ONLY_TARN).leaks())
    }

    /** A paper of the hearing is shown to him as it stands: struck, or with one more exhibit of the other side. */
    @Test
    fun theRecordOfAHearingMayNotSayIt() {
        for (move in listOf(
            "strikes = [\"Tarn\"]",
            "answers = [{ option = \"Tarn\", by = \"olm\", item = \"pin(P05)\" }]",
        )) {
            val moves = "{ at = \"Put a name in the drawer.\", kind = \"question\", $move }"
            val title = WrittenTitle().room("e2", ASKS, "message(unknown, 08:50, \"You are\")", moves)
            assertTrue(title.leaks().any { "room" in it }, "$move: ${title.faults()}")
        }
    }

    /**
     * The first line behind the hearing stands in a branch. Whoever does not go there has left the room all the same, reads
     * the outcome, and his envelope is still shut.
     */
    @Test
    fun aHearingThatClosesInABranchIsOverForEverybody() {
        val shut = sealedReply(AT_WROTE to "'e4 message(floor, 08:50, \"Nobody told you\")'")
        val from = "message(olm, 08:40, \"You wanted\")"
        val until = "message(floor, 08:50, \"Nobody told you\")"
        val degrees = "{ id = \"yes\", words = \"Yes\", when = \"ASKED\" }, { id = \"no\", words = \"No\" }"
        val title = shut.room("e4", from, until, degrees = degrees)
        assertTrue(title.leaks().any { "room" in it }, "${title.faults()}")
    }

    /** A promise without words is for the writer alone and never on the phone. With words it is there from the answer on. */
    @Test
    fun aPromiseIsReadOnlyWhereItIsShown() {
        val own = "\n[[thread]]\nid = \"drawer\"\nmade = \"flag SAID_T\"\nkept = [$AT_WROTE]\n"
        val before = WrittenTitle().change(THREADS, LIST to "$own$LIST")
        assertEquals(emptyList(), before.leaks())
        val shown = WrittenTitle().change(THREADS, LIST to "${own}words = \"The drawer closes on it.\"\n$LIST")
        assertEquals(listOf("case.toml:3 $SAID opens or keeps a promise at once."), shown.leaks())
    }

    /** Each phone of a title that is told on several has signs of its own. */
    @Test
    fun aSignOnOneOfSeveralPhonesMayNotSayIt() {
        val look = PhoneProfile(indicators = listOf(StatusIndicator(AssetId("dot"), "dot", "SAID_T")))
        val phones = PhonesTable(listOf(Device(PhoneId("mine"), ContactId("ash"), profile = look)))
        val found = WrittenTitle().beside(book = written(PhonesTable.TABLE, phones, "book/phones.toml"))
        assertEquals(listOf("case.toml:3 $SAID changes what book/phones.toml says at once."), found)
    }

    /** Whoever makes the next table for an evening has never heard of a seal, and is asked all the same. */
    @Test
    fun aTableOfAnEveningIsAskedLikeOneOfTheBook() {
        val given = assertNotNull(FlagExpr.parse("SAID_T").getOrNull())
        val hold = Hold("key", by = ContactId("olm"), from = StoryInstant(LONG_AGO), given = given)
        val file = "seasons/s1/e3.bind.toml"
        val found = WrittenTitle().beside(evening = written(LedgerBook.TABLE, LedgerBook(held = listOf(hold)), file))
        assertEquals(listOf("case.toml:3 $SAID changes what $file says at once."), found)
    }

    /** The checks of the seals, with one more table beside the title or beside each evening. */
    private fun WrittenTitle.beside(
        book: Map<StoryTable<*>, Written<*>> = emptyMap(),
        evening: Map<StoryTable<*>, Written<*>> = emptyMap(),
    ): List<String> {
        val season = season()
        val books = StoryData(season.books.written + book)
        val episodes = season.episodes.map { it.copy(tables = StoryData(it.tables.written + evening)) }
        return sealProblems(SeasonInput(source, season.tree, episodes, books)).map { it.shown() }
    }

    private fun <T : Any> written(
        table: StoryTable<T>,
        value: T,
        file: String,
    ): Map<StoryTable<*>, Written<*>> =
        mapOf(table to Written(value, file, assertNotNull(TomlSource.parse(file, "").getOrNull())))

    /** By then every envelope of this season lies open, or will never be opened. */
    @Test
    fun aDeviceOfTheNextSeasonIsFair() {
        val device = "[[device]]\nid = \"tablet\"\nname = \"SM-T510\"\ngiven = \"SAID_T\"\nfrom = '$AGAIN'\n"
        val title = twoSeasons("'e4 message(olm, 08:41" to "'s1 e4 message(olm, 08:41")
        assertEquals(emptyList(), title.write("book/watch.toml", device).leaks())
    }

    /**
     * When the time is over the clock answers, and what the clock said is not his answer. So no envelope is ever put away, and
     * evenings later the story takes one out that stays shut and has nothing in it.
     */
    @Test
    fun aQuestionThatRunsOutIsNotSealedInSilence() {
        val clock =
            "[[choice]]\nat = \"Put a name in the drawer.\"\ndeadline = 10\n" +
                "[[choice.option]]\nat = \"Somebody else\"\nonTimeout = true\n"
        val title = WrittenTitle().write("seasons/s1/e2.bind.toml", clock)
        assertTrue(title.leaks().isNotEmpty(), "${title.faults()}")
    }

    /** So many flags hang together that nobody can walk every road. The writer is told so. */
    @Test
    fun whatCannotBeWalkedIsSaid() {
        val title = tangled("? Put a name" to "$TANGLE? Put a name", "08:44 Olm" to "% END\n08:44 Olm")
        val said = "case.toml:3 Not proven, too many roads: 50 facts depend on each other."
        assertEquals(listOf(said), title.leaks())
    }

    /** The same where only the flag of his answer hangs on so many: the reading stays open, and it is not called fair. */
    @Test
    fun aReadingThatCannotBeWalkedIsNotCalledFair() {
        val again = "$TANGLE? Once more\n- [ok] One => So. {SAID_O}\n- [ok] Two => So.\n% END\n"
        val title =
            tangled("? Put a name" to "$again? Put a name")
                .change(SEALS, AT_WROTE to "'e4 message(olm, 08:43, \"And this is\")'")
        assertTrue(title.leaks().isNotEmpty(), "${title.faults()}")
    }

    /** One answer of the first evening sets more flags than the walk over the roads can hold. */
    private fun tangled(vararg changes: Pair<String, String>) =
        drawer(*changes).change(FIRST_STORY, "{QUIET}" to MANY.joinToString(" ", "{QUIET} ") { "{$it}" })

    private fun drawer(vararg changes: Pair<String, String>) = WrittenTitle().change(SECOND_STORY, *changes)

    /** What is said of the envelopes, without the road it is shown on. */
    private fun WrittenTitle.leaks() =
        faults().filter { it.startsWith("case.toml") }.map { it.substringBefore(" For example: ") }

    private fun WrittenTitle.room(
        episode: String,
        from: String,
        until: String,
        moves: String = "",
        degrees: String = "{ id = \"no\", words = \"No\" }",
    ) = write(
        "seasons/s1/$episode.bind.toml",
        """
        |[sittings.room]
        |kind = "hearing"
        |name = "The room"
        |from = '$from'
        |until = '$until'
        |seats = [{ who = "olm", role = "Chair", side = "bench" }]
        |moves = [$moves]
        |degrees = [$degrees]
        |
        """.trimMargin(),
    )

    private companion object {
        const val LONG_AGO = 0L
        const val SO_MANY = 48
        val MANY = List(SO_MANY) { "F$it" }
        val TANGLE = "% IF ${MANY.joinToString("+")} | Everything\n"
        const val SAID = "SAID_T, which only some of the options set,"
        const val DIFFER =
            "are answered differently, and that tells him before it opens. " +
                "Give both the same, or let the difference come behind the opening."
        const val ASKS = "message(olm, 08:40, \"Do you know yet\")"
        const val ONLY_TARN = "{ id = \"yes\", words = \"Yes\", when = \"SAID_T\" }, { id = \"no\", words = \"No\" }"
        const val LIST = "[[thread]]\nid = \"list\""
        const val AGAIN = "s2 e1 message(olm, 08:45, \"You were\")"
    }
}
