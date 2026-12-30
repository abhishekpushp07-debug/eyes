package studio.script.compiler

import studio.script.model.story.SocialTable
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** From what the writer types to what he reads. */
@Suppress("MagicNumber")
internal class SocialRulesTest {
    private fun faults(
        vararg rows: String,
        script: String = EVENING,
    ): List<String> = FeedTitle(Evening(script, rows.joinToString(""))).faults

    private fun post(
        line: String,
        id: String = "a",
        more: String = "",
    ) = "[[post]]\nid = \"$id\"\nat = 'message($line)'\n$more"

    private fun story(watchers: String) =
        "[[story]]\nid = \"bus\"\nat = 'message(page, \"On the night bus\")'\nminutes = 90\nwatchers = [$watchers]\n"

    private fun comment(
        line: String,
        on: String,
    ) = "[[comment]]\nat = 'message(page, \"$line\")'\non = \"$on\"\n"

    @Test
    fun theExampleOfThePageIsRight() {
        val title = FeedTitle(Evening(EVENING, FeedTitle.example("social")))
        assertEquals(emptyList(), title.faults)
        val table =
            assertNotNull(
                SocialTable.TABLE.of(
                    title.season.episodes
                        .single()
                        .pack,
                ),
            )
        assertEquals(
            listOf(3, 12, 13, 7),
            table.rows.map { it.at.pc }.map { pc ->
                title.season.episodes
                    .single()
                    .sources.refs[pc]
                    .line
            },
        )
    }

    @Test
    fun anAnswerNamesAThingThatIsThere() {
        val ask =
            EVENING.trimIndent().trim() +
                "\n@ Bruno\n23:00 Bruno: Which one?\n? Show him.\n- [ok] This => Yes.\n- [x] That => No."

        fun asked(
            answer: String,
            other: String = "thread(bruno)",
        ) = faults(
            post("page, \"Last train\"", "late") +
                "[[comment]]\nid = \"coat\"\nat = 'message(page, \"Nice coat\")'\non = \"late\"\n",
            "[[choice]]\nat = \"Show him\"\npresent = \"tool\"\ntool = \"search\"\n",
            "[[choice.option]]\nat = \"This\"\ntargets = ['$answer']\n",
            "[[choice.option]]\nat = \"That\"\ntargets = ['$other']\n",
            script = ask,
        )
        for (known in listOf("post(late)", "comment(coat)")) assertEquals(emptyList(), asked(known), known)
        val post = "e1.bind.toml:12 No post, story or reel is called"
        assertEquals(listOf("$post 'lite'. Did you mean 'late'?"), asked("post(lite)"))
        assertEquals("$post 'coat'", asked("post(coat)").single().substringBefore(". Did"), "That one is a comment")
        assertEquals(listOf("e1.bind.toml:12 No comment is called 'cot'. Did you mean 'coat'?"), asked("comment(cot)"))
        val second = "e1.bind.toml:15 No post, story or reel is called"
        assertEquals(listOf("$second 'lite'. Did you mean 'late'?"), asked("post(late)", other = "post(lite)"))
        assertContains(asked("comment(late)").single(), "No comment is called 'late'", message = "That one is a post")
        assertEquals(listOf("$post 'lite'. Did you mean 'late'?"), asked("set(1 of post(late), post(lite))"))
    }

    @Test
    fun aRowStandsOnOneMessageOfAPage() {
        assertEquals(
            listOf(
                "e1.bind.toml:3 Line 5 stands in Bruno. Point at a line under @ Noticeboard · Name",
            ),
            faults(post("bruno, \"Hello\"")),
        )
        assertEquals(
            listOf("e1.bind.toml:3 Line 8 is not a message. Point at a line that somebody writes on a page"),
            faults(post("x").replace("message(x)", "event(\"The lamp flickers\")")),
        )
        assertEquals(
            listOf("e1.bind.toml:3 Line 9 becomes 2 messages. Give each picture a line of its own"),
            faults(post("page, \"[photo] [location\"")),
        )
        assertEquals(
            listOf(
                "e1.bind.toml:3 Line 3 has a date but no clock. A feed runs by the minute, so write its clock",
            ),
            faults(
                post("page, \"On the night bus\""),
                script = "@ Noticeboard · Ines\n2 Mar 2031 Ines: On the night bus.",
            ),
        )
    }

    @Test
    fun aLineAndANameAreTakenOnce() {
        val first = post("page, \"Last train\"")
        assertEquals(
            listOf("e1.bind.toml:6 Line 3 has a block already"),
            faults(first, post("page, \"Last train\"", "b")),
        )
        val yesterday = Evening(EVENING, first)
        val today = Evening(MORNING, story("").replace("\"bus\"", "\"a\"").replace("On the night bus", "Hello"))
        assertEquals(
            listOf("e2.bind.toml:2 Two things are called 'a'. Name this one anew"),
            FeedTitle(yesterday, today).faults,
        )
        assertEquals(
            listOf("e1.bind.toml:4 'ines' has a page already"),
            faults("[[account]]\nwho = \"ines\"\n[[account]]\nwho = \"ines\"\n"),
        )
    }

    @Test
    fun aCommentStandsUnderSomethingThatIsThere() {
        val late = post("page, \"On the night bus\"", "late")
        assertEquals(
            listOf("e1.bind.toml:6 The comment comes before 'late', which is on line 12"),
            faults(late, comment("Nice coat", "late")),
        )
        assertEquals(
            listOf("e1.bind.toml:6 No post, story or reel is called 'lite'. Did you mean 'late'?"),
            faults(late, comment("Look who", "lite")),
        )
        val named = post("page, \"Last train\"") + comment("Nice coat", "a") + "id = \"coat\"\n"
        assertEquals(
            listOf("e1.bind.toml:10 No post, story or reel is called 'coat'"),
            faults(named, comment("Look who", "coat")).map { it.substringBefore(". Did") },
        )
    }

    @Test
    fun aCommentCanStandUnderYesterdaysStoryWhileItIsUp() {
        fun faults(minutes: Int) =
            FeedTitle(
                Evening(EVENING, story("").replace("90", "$minutes")),
                Evening(MORNING, comment("Good morning", "bus")),
            ).faults
        assertEquals(emptyList(), faults(minutes = 566))
        val gone = "The story 'bus' is gone at 8 Mar 2031, 07:30, and this comment is from 8 Mar 2031, 07:30"
        assertEquals(
            listOf("e2.bind.toml:3 $gone. Let the story stay longer or the comment come earlier"),
            faults(minutes = 565),
        )
    }

    @Test
    fun nobodyWatchesBeforeAStoryIsUpOrAfterItIsGone() {
        fun watch(clock: String) = faults(story("{ who = \"bruno\", at = \"7 Mar 2031, $clock\" }"))
        assertEquals(emptyList(), watch("22.05") + watch("23.34"))
        val up = "The story is up from 7 Mar 2031, 22:05 until 7 Mar 2031, 23:35"
        assertEquals(listOf("e1.bind.toml:5 'bruno' cannot watch at 7 Mar 2031, 22:04. $up"), watch("22.04"))
        assertEquals(listOf("e1.bind.toml:5 'bruno' cannot watch at 7 Mar 2031, 23:35. $up"), watch("23.35"))
    }

    @Test
    fun numbersRunForwardInTime() {
        fun tally(clock: String) = "{ at = \"7 Mar 2031, $clock\", count = 1 }"

        fun likes(vararg clocks: String) =
            faults(post("page, \"Last train\"", more = "likes = [${clocks.joinToString { tally(it) }}]\n"))
        assertEquals(emptyList(), likes("21.40", "21.41"))
        assertEquals(
            listOf(
                "e1.bind.toml:4 7 Mar 2031, 22:10 does not come after 7 Mar 2031, 22:10. Write the earliest number first",
            ),
            likes("22.10", "22.10"),
        )
        assertEquals(
            listOf("e1.bind.toml:4 7 Mar 2031, 21:39 is before the post, which is from 7 Mar 2031, 21:40"),
            likes("21.39"),
        )
        val back = "followers = [${tally("22.30")}, ${tally("22.10")}]"
        assertEquals(
            listOf(
                "e1.bind.toml:3 7 Mar 2031, 22:10 does not come after 7 Mar 2031, 22:30. Write the earliest number first",
            ),
            faults("[[account]]\nwho = \"ines\"\n$back\n"),
        )
    }

    @Test
    fun aQuestionStandsWhereSomebodyCanAnswer() {
        fun ask(
            heading: String,
            route: String? = null,
        ): List<String> {
            val script = "@ Noticeboard · Ines\n21:40 Ines: Who is there?\n21:41 Orla: Me.\n$heading\n$QUESTION"
            return faults(route?.let { "[[choice]]\nat = \"Reply\"\nroute = \"$it\"\n" }.orEmpty(), script = script)
        }
        val says = "Nobody can answer in Noticeboard. Ask this in a chat or in a scene, or give it a route there"
        val refused = listOf("seasons/s1/e1.story:6 $says")
        assertEquals(refused, ask("* The lamp flickers."))
        assertEquals(emptyList(), ask("@ Bruno"))
        assertEquals(listOf(refused, refused), listOf("app(board)", "thread(page)").map { ask("@ Bruno", it) })
        val back = "@ Bruno\n21:42 Bruno: Hello?\n@ Noticeboard · Ines"
        assertEquals(emptyList(), listOf("scene", "thread(bruno)").flatMap { ask(back, it) })
    }

    private companion object {
        const val QUESTION = "? Reply\n- [ok] Yes => You nod.\n- [ok] No => You wait."
        const val MORNING = "@ Noticeboard · Ines\n07:30 Bruno: Good morning.\n07:31 Ines: Hello."
        const val EVENING = """
            @ Noticeboard · Ines
            21:40 Ines: Last train and nobody on the platform.
            @ Bruno
            21:41 Bruno: Hello?
            @ Noticeboard · Ines
            21:55 Bruno: Nice coat, by the way.
            * The lamp flickers.
            22:00 Ines: [photo] [location pin] Two at once.
            @ Bruno
            @ Noticeboard · Ines
            22:05 Ines: On the night bus.
            22:20 Ines: Look who is here.
        """
    }
}
